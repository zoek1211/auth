package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 인증 토큰(액세스 토큰, JWT) 담당 서비스. (64강~)
 *
 * <p><b>왜 필요한가</b> (60~63강): 지금은 인증이 필요한 요청마다 {@code SELECT ... WHERE api_key = ?} 를 실행한다.
 * apiKey 는 "일련번호로 은행 DB 를 조회해야 진짜인지 아는 지폐"다.
 * JWT 액세스 토큰은 "전문가가 지폐 자체만 보고 위조를 가려내는" 방식 — 우리 <b>시크릿 키</b>로 서명했는지만 확인하면 되므로 DB 가 필요 없다.
 *
 * <p>설계 (65강): 이 서비스는 오직 {@link MemberService} 만 사용한다. 컨트롤러·Rq 는 MemberService 를 통해서 토큰을 다룬다.
 * jjwt 는 직접 쓰지 않고 {@link Ut.jwt} 를 거친다.
 */
@Service
public class AuthTokenService {
    // 72강: genAccessToken 과 payload 가 같은 값을 써야 한다(만든 키 = 검증할 키) → 필드 하나로.
    // 73강: 값은 application.yaml 의 custom.* 에서. (@Value 는 스프링이 빈을 만든 뒤 필드에 넣으므로 final 일 수 없다)
    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    @Value("${custom.jwt.secretKey}")
    private String secret;

    /**
     * 회원의 액세스 토큰(JWT)을 만든다. (68강)
     *
     * <p>67강: 액세스 토큰 안에는 <b>회원 정보</b>가 들어 있어야 한다. 그래야 서버가 토큰만 보고(DB 없이) "누구의 요청인지" 안다.
     * payload = {@code {id, username}} — 회원을 특정할 최소 정보. 비밀번호·apiKey 는 넣지 않는다(누구나 디코딩해서 읽을 수 있다, 65강).
     *
     * <p>86강: {@code name} 추가 → {@code {id, username, name}}. 글·댓글 응답의 작성자 이름처럼 <b>자주 쓰는</b> 정보라서,
     * 매번 {@code findById} 하는 것(85강)보다 토큰에 넣는 것이 가성비가 좋다. 그 이상(가입일 등)은 넣지 않는다 —
     * 쿠키는 모든 요청에 실리므로 토큰이 커지면 모든 요청이 무거워진다 (85강).
     *
     * <p>74강: public 을 뗐다(package-private). 같은 패키지의 {@link MemberService} 만 부를 수 있다 → 65강 설계를 컴파일러가 지킨다.
     */
    String genAccessToken(Member member) {
        // 강사 코드는 long id = member.getId(). 엔티티 id 가 int 라서 int 그대로 넣는다.
        // (JSON 숫자는 꺼낼 때 Integer 로 돌아온다 → 넣을 때도 int 여야 072 에서 비교·캐스팅이 자연스럽다)
        int id = member.getId();
        String username = member.getUsername();
        String name = member.getName(); // 86강

        return Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("id", id, "username", username, "name", name)
        );
    }

    /**
     * 액세스 토큰에서 회원 정보 {@code {id, username, name}} 만 꺼낸다. 유효하지 않으면(위조·만료·형식 오류) null. (72강, 86강에서 name)
     *
     * <p>{@link Ut.jwt#payload} 는 범용이라 {@code iat}, {@code exp} 등 모든 클레임을 준다.
     * 회원 인증에 필요한 것만 골라 타입을 맞춰 돌려준다. → 호출하는 쪽(075 의 Rq)은 JWT 클레임 구조를 몰라도 된다.
     */
    Map<String, Object> payload(String accessToken) { // 74강: package-private (MemberService 만)
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

        if (parsedPayload == null) return null;

        // JSON 숫자 → Integer. genAccessToken 에서 int 로 넣었으므로 (int) 캐스팅이 안전하다 (048)
        int id = (int) parsedPayload.get("id");
        String username = (String) parsedPayload.get("username");
        String name = (String) parsedPayload.get("name"); // 86강

        // 86강 이전 형식({id, username})의 토큰은 name 이 없다. Map.of 는 null 값을 받지 않으므로(NPE → 500)
        // "필요한 정보가 없는 토큰" = 무효로 본다 → Rq 는 apiKey 로 인증한다 (강사 코드는 이 처리가 없음)
        if (username == null || name == null) return null;

        return Map.of("id", id, "username", username, "name", name);
    }
}
