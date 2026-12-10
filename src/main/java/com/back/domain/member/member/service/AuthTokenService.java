package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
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
    /**
     * 회원의 액세스 토큰(JWT)을 만든다. (68강)
     *
     * <p>67강: 액세스 토큰 안에는 <b>회원 정보</b>가 들어 있어야 한다. 그래야 서버가 토큰만 보고(DB 없이) "누구의 요청인지" 안다.
     * payload = {@code {id, username}} — 회원을 특정할 최소 정보. 비밀번호·apiKey 는 넣지 않는다(누구나 디코딩해서 읽을 수 있다, 65강).
     */
    public String genAccessToken(Member member) {
        // 강사 코드는 long id = member.getId(). 엔티티 id 가 int 라서 int 그대로 넣는다.
        // (JSON 숫자는 꺼낼 때 Integer 로 돌아온다 → 넣을 때도 int 여야 072 에서 비교·캐스팅이 자연스럽다)
        int id = member.getId();
        String username = member.getUsername();

        return Ut.jwt.toString(
                "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890", // 임시: 073 에서 설정 파일로
                60 * 60 * 24 * 365,                                                          // 임시: 1년 → 073 에서 20분
                Map.of("id", id, "username", username)
        );
    }
}
