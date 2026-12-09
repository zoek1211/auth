package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Rq = Request 의 줄임말. 컨트롤러들이 공통으로 쓰는 "현재 요청" 관련 기능을 모아둔 곳. (31강)
 *
 * <p>27~30강(이 저장소 021~024)에서 글·댓글 컨트롤러 6곳에 "헤더 → apiKey → 회원" 코드가 복붙됐다.
 * 33강에서 그 코드를 {@link #getActor()} 하나로 모았다. 컨트롤러는 이제 {@code rq.getActor()} 한 줄이면 된다.
 *
 * <p>34강: Rq 는 비즈니스 로직(서비스)이 아니라 <b>컨트롤러 수준의 중복</b>(요청에서 무언가 꺼내기)을 모으는 역할이다.
 * 그래서 서비스가 아니라 global/rq 에 두고, 컨트롤러에서만 쓴다.
 *
 * <h3>왜 싱글톤이어도 되나? (35강)</h3>
 * 31~34강(이 저장소 025~026)에서는 {@code @RequestScope} 로 요청마다 Rq 를 새로 만들었다.
 * 하지만 Rq 는 요청별 값을 <b>필드에 저장하지 않는다.</b> 필드는 {@code memberService}(원래 싱글톤)와 {@code req}, {@code resp}(48강, 둘 다 프록시) 뿐이다.
 * <ul>
 *   <li>싱글톤 빈에 주입되는 {@link HttpServletRequest} 는 실제 요청 객체가 아니라 스프링이 만든 <b>프록시</b>다.</li>
 *   <li>프록시의 메서드({@code req.getHeader(...)})를 부르면, 그 순간 이 스레드가 처리 중인 <b>현재 요청</b>으로 호출을 넘긴다.</li>
 *   <li>→ Rq 가 1개여도 요청 A 처리 중에는 A 의 헤더, 요청 B 처리 중에는 B 의 헤더를 읽는다. (강의의 "마법의 카드키")</li>
 * </ul>
 * 오히려 요청마다 Rq 객체를 만들고 버리는 비용이 없어진다.
 *
 * <p><b>주의</b>: Rq 에 요청별 값(예: {@code private Member actor;} 캐시)을 필드로 두는 순간 요청끼리 섞인다.
 * 그런 필드가 필요해지면 그때는 다시 {@code @RequestScope} 를 붙여야 한다.
 *
 * <p>이 동작은 {@code RqTest} 가 증명한다.
 */
@Component // 기본 스코프 = 싱글톤 (35강에서 @RequestScope 제거)
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    // 싱글톤에 주입되는 것은 "현재 요청으로 연결해 주는" 프록시. (WebApplicationContextUtils 가 등록해 둔 규칙)
    // 그래서 Rq 가 앱 전체에 1개여도 req.getHeader(...) 는 호출 시점의 요청을 읽는다. (35강)
    private final HttpServletRequest req;
    // 48강: 요청마다 HttpServletRequest(받은 편지)와 HttpServletResponse(보낼 편지)가 한 쌍으로 생긴다.
    // 응답도 req 와 같은 원리로 "현재 요청의 응답"으로 연결되는 프록시가 주입된다. (그래서 Rq 는 여전히 싱글톤이어도 된다)
    private final HttpServletResponse resp;

    /**
     * 현재 요청을 보낸 회원(actor)을 돌려준다. (33강)
     *
     * <p>{@code Authorization: Bearer <apiKey>} 헤더를 읽어 apiKey 의 주인을 찾는다.
     * 실패하면 {@link ServiceException} → GlobalExceptionHandler 가 RsData + 401 로 응답.
     *
     * <ul>
     *   <li>401-1 인증 정보(헤더) 없음/빈 값 — "로그인 후 이용해주세요." (37강)</li>
     *   <li>401-2 "Bearer " 로 시작하지 않음</li>
     *   <li>401-3 그런 apiKey 를 가진 회원이 없음</li>
     * </ul>
     *
     * @return 인증된 회원 (절대 null 아님)
     */
    public Member getActor() {
        // @RequestHeader 대신 요청 객체에서 직접 꺼낸다.
        // → 헤더가 없으면 MissingRequestHeaderException(400) 이 아니라 null → 우리가 정한 401-1 로 응답할 수 있다.
        //   (헤더가 없다 = "누군지 모른다" 이므로 400 보다 401 이 의미상 맞다)
        String headerAuthorization = req.getHeader("Authorization");

        // 37강: 33강의 "Authorization 헤더가 존재하지 않습니다." → 사용자 관점 메시지로.
        // 클라이언트(사용자)에게 필요한 건 "헤더" 라는 구현 용어가 아니라 "로그인하라" 는 안내다.
        // (51강에서 쿠키로도 인증하게 되면 "헤더가 없다"는 말은 더더욱 맞지 않는다)
        if (headerAuthorization == null || headerAuthorization.isBlank())
            throw new ServiceException("401-1", "로그인 후 이용해주세요.");

        // 016~024 의 replace("Bearer ", "") 는 접두어가 없어도 통과시켰다. 이제 형식을 확인한다.
        if (!headerAuthorization.startsWith("Bearer "))
            throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

        // "Bearer " 뒤만 잘라낸다. (replace 는 문자열 중간의 "Bearer " 까지 지워버릴 수 있다)
        String apiKey = headerAuthorization.substring("Bearer ".length()).trim();

        return memberService
                .findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }

    /**
     * 응답에 쿠키를 추가한다. → 응답 헤더 {@code Set-Cookie: name=value} (48강)
     *
     * <p>브라우저는 Set-Cookie 를 받으면 쿠키를 저장해 두고, 이후 같은 서버로 가는 요청에 {@code Cookie} 헤더로 <b>자동으로</b> 실어 보낸다. (44강)
     * 로컬 스토리지와 달리 <b>서버가</b> 클라이언트 저장소에 값을 넣을 수 있는 유일한 방법.
     *
     * <p>48강은 컨트롤러에서 {@code new Cookie(...)} + {@code resp.addCookie(...)} 를 직접 쓴 뒤 Rq 로 옮긴다.
     * (쿠키 만들기 = 컨트롤러 수준의 보일러플레이트 → Rq 의 역할, 34강) 이 저장소는 처음부터 Rq 에 둔다.
     *
     * <p>49강: {@code Path=/}, {@code HttpOnly} 를 붙인다. → {@code Set-Cookie: name=value; Path=/; HttpOnly}
     */
    public void setCookie(String name, String value) {
        Cookie cookie = new Cookie(name, value);
        // Path 를 안 주면 브라우저는 응답한 URL 의 디렉터리(/api/v1/members/)를 경로로 삼는다.
        // → /api/v1/posts 같은 다른 API 로는 쿠키가 안 간다. "/" = 이 사이트의 모든 요청에 동행 (50강)
        cookie.setPath("/");
        // HttpOnly: 자바스크립트(document.cookie)로 읽을 수 없다. 브라우저는 여전히 자동으로 보낸다.
        // → XSS 스크립트가 심겨도 apiKey 를 꺼내 갈 수 없다. (46강)
        cookie.setHttpOnly(true);

        resp.addCookie(cookie);
    }
}
