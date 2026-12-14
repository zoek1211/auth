package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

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
     * 현재 요청을 보낸 회원(actor)을 돌려준다. (33강, 51강에서 쿠키 추가, 75강에서 액세스 토큰 추가)
     *
     * <p>인증 정보를 찾는 곳 (51강, 75강):
     * <ol>
     *   <li>{@code Authorization} 헤더가 있으면 <b>헤더만</b> 본다 → {@code Bearer {apiKey} {accessToken}} (accessToken 은 생략 가능). (앱 클라이언트)</li>
     *   <li>헤더가 없으면 {@code apiKey}·{@code accessToken} 쿠키를 본다. (브라우저 — 로그인 응답의 HttpOnly 쿠키가 자동으로 실려 온다)</li>
     * </ol>
     *
     * <p>회원을 정하는 순서 (75강 "accessToken 우선, apiKey 필수"):
     * <ol>
     *   <li>accessToken 이 있고 <b>유효</b>하면(우리 키로 서명, 만료 전) → payload 의 id·username·name 으로 회원 객체를 <b>직접</b> 만든다 (84·86강, DB 조회 없음)</li>
     *   <li>아니면(없음, 만료, 위조) → apiKey 로 회원 (V3 까지와 같음). apiKey 는 만료된 액세스 토큰을 대신하는 리프레시 토큰 역할 (60강)</li>
     * </ol>
     * <p><b>재발급</b> (88강): accessToken 이 <b>있었는데 무효</b>(만료·위조)여서 apiKey 로 인증했다면, 그 회원의 새 액세스 토큰을
     * 응답 헤더 {@code Authorization} 과 {@code accessToken} 쿠키로 내려 준다. → 다음 요청부터 다시 토큰만으로(SQL 0회) 인증된다.
     * (accessToken 을 아예 안 보낸 클라이언트에게는 주지 않는다 — 토큰을 쓰지 않는 클라이언트일 수 있다)
     *
     * 실패하면 {@link ServiceException} → GlobalExceptionHandler 가 RsData + 401 로 응답.
     *
     * <ul>
     *   <li>401-1 apiKey 가 없음/빈 값 — "로그인 후 이용해주세요." accessToken 만 있어도 401-1 (apiKey 는 필수)</li>
     *   <li>401-2 헤더가 "Bearer " 로 시작하지 않음 (쿠키가 맞아도 헤더가 우선이므로 401-2)</li>
     *   <li>401-3 accessToken 으로 정하지 못했고, 그런 apiKey 를 가진 회원도 없음</li>
     * </ul>
     *
     * <p>111~112강: 같은 인증을 {@code CustomAuthenticationFilter} 가 <b>먼저</b> 한다. 틀린 인증 정보는 필터에서 401 로 끝나므로
     * 여기까지 오는 요청은 대부분 이미 확인된 것 — 지금은 중복이고, 다음 구간에서 필터 결과를 시큐리티에 넘기며 정리한다.
     *
     * @return 인증된 회원 (절대 null 아님)
     */
    public Member getActor() {
        String apiKey;
        String accessToken;

        // 52강: null·빈 값 처리는 getHeader 가 맡는다. 여기서는 "있다/없다"만 본다.
        String headerAuthorization = getHeader("Authorization", "");

        if (!headerAuthorization.isBlank()) {
            // ① 헤더가 있으면 헤더만. 형식이 틀리면 쿠키로 넘어가지 않고 401-2.
            //    (클라이언트가 헤더를 보냈다면 그게 의도한 인증 정보다. 몰래 쿠키로 바꿔 인증하면 오류를 숨기게 된다)
            if (!headerAuthorization.startsWith("Bearer "))
                throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

            // 75강: "Bearer {apiKey} {accessToken}" → 공백으로 최대 3조각. limit 3 이라 3번째 조각은 공백이 있어도 통째로.
            // "Bearer user1"  → [Bearer, user1]          → accessToken 없음
            // "Bearer "       → [Bearer, ""]             → apiKey 빈 값 → 401-1 (limit 을 주면 끝의 빈 조각도 남는다)
            String[] headerAuthorizationBits = headerAuthorization.split(" ", 3);

            apiKey = headerAuthorizationBits[1];
            accessToken = headerAuthorizationBits.length == 3 ? headerAuthorizationBits[2] : "";
        } else {
            // ② 헤더가 없으면 쿠키 (51강, 75강에서 accessToken 쿠키 추가 — 052 의 로그인이 심어 둔 것)
            apiKey = getCookieValue("apiKey", "");
            accessToken = getCookieValue("accessToken", "");
        }

        // 75강: apiKey 는 필수. accessToken 만 있으면 401-1 (강사 코드와 같음)
        // → 토큰이 만료됐을 때 대신 쓸 apiKey 가 항상 함께 와야 한다는 약속
        if (apiKey.isBlank())
            throw new ServiceException("401-1", "로그인 후 이용해주세요.");

        Member member = null;
        // 88강: "토큰을 보냈는가" 와 "그 토큰이 유효했는가" 를 따로 기억해 둔다 → 아래에서 재발급할지 정한다
        boolean isAccessTokenExists = !accessToken.isBlank();
        boolean isAccessTokenValid = false;

        // ③ accessToken 우선: 유효하면 apiKey 는 DB 에서 확인하지 않는다
        if (isAccessTokenExists) {
            Map<String, Object> payload = memberService.payload(accessToken); // 위조·만료·형식 오류 → null

            if (payload != null) {
                int id = (int) payload.get("id");
                String username = (String) payload.get("username");
                String name = (String) payload.get("name"); // 86강

                // 84강: findById 없이 payload 로 바로 회원 객체를 만든다 → 유효한 토큰이면 인증에 SQL 0회.
                // (75강의 findById 는 apiKey SELECT 를 id SELECT 로 바꿨을 뿐이었다)
                // 이 객체에는 id·username·name 만 있다 — 가입일 등 최신 정보가 필요한 곳은 DB 에서 (87강)
                member = new Member(id, username, name);

                isAccessTokenValid = true;
            }
        }

        // ④ accessToken 이 없거나 무효(만료 포함)면 apiKey 로 — V3 까지의 인증 그대로
        if (member == null) {
            member = memberService
                    .findByApiKey(apiKey)
                    .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
        }

        // ⑤ 88강: 토큰을 보냈는데 무효였다 = 만료됐을 가능성이 크다 → apiKey(리프레시 토큰)로 확인한 회원의 새 토큰을 내려 준다
        //    프론트가 "401 → 재발급 API → 원래 요청 재시도" 를 구현할 필요가 없다. 이 요청은 성공하고, 새 토큰도 함께 받는다.
        //    - 쿠키 방식(브라우저): Set-Cookie 로 accessToken 쿠키가 자동으로 바뀐다 → 프론트는 할 일이 없다
        //    - 헤더 방식(앱 등): 응답 헤더 Authorization 의 값으로 저장해 둔 토큰을 바꾼다
        if (isAccessTokenExists && !isAccessTokenValid) {
            String actorAccessToken = memberService.genAccessToken(member);

            setCookie("accessToken", actorAccessToken);
            setHeader("Authorization", actorAccessToken);
        }

        return member;
    }

    /**
     * 요청 헤더 값. 없거나 빈 값이면 {@code defaultValue}. (52강)
     *
     * <p>{@code req.getHeader} 는 헤더가 없으면 null 을 돌려준다. 호출하는 쪽이 매번 null 체크를 하지 않도록
     * "없음"을 기본값 하나로 통일한다. (getActor 에서 {@code != null && !isBlank()} 두 조건이 {@code !isBlank()} 하나로)
     *
     * <p>108강: {@code CustomAuthenticationFilter} 도 같은 방식으로 헤더를 읽어야 해서 public 으로.
     */
    public String getHeader(String name, String defaultValue) {
        return Optional
                .ofNullable(req.getHeader(name))          // null 일 수 있는 값을 감싼다
                .filter(headerValue -> !headerValue.isBlank()) // 빈 값("  ")도 없는 것으로
                .orElse(defaultValue);
    }

    /**
     * 응답 헤더를 설정한다. (88강, 재발급한 액세스 토큰을 {@code Authorization} 헤더로 내려 줄 때)
     *
     * <p>{@code addHeader} 가 아니라 {@code setHeader}: 같은 이름이 이미 있으면 <b>덮어쓴다</b>. 한 요청에서 두 번 불려도 헤더는 하나.
     * null 은 빈 값으로 통일한다 (setCookie 와 같은 규칙).
     *
     * <p>111강: {@code CustomAuthenticationFilter} 도 재발급한 토큰을 내려 줘야 해서 public 으로.
     */
    public void setHeader(String name, String value) {
        if (value == null) value = "";

        resp.setHeader(name, value);
    }

    /**
     * 요청 쿠키 값. 그런 이름의 쿠키가 없거나 빈 값이면 {@code defaultValue}. (52강)
     *
     * <p>함정: {@code req.getCookies()} 는 쿠키가 하나도 없으면 <b>빈 배열이 아니라 null</b> 이다. (서블릿 API 의 오래된 약속)
     * → {@code Optional.ofNullable(...).orElse(new Cookie[0])} 로 "없음"을 빈 배열로 바꿔 스트림이 그대로 흐르게 한다.
     *
     * <p>108강: {@code CustomAuthenticationFilter} 도 쓰므로 public 으로.
     */
    public String getCookieValue(String name, String defaultValue) {
        return Arrays
                .stream(Optional.ofNullable(req.getCookies()).orElse(new Cookie[0]))
                .filter(cookie -> name.equals(cookie.getName())) // name 을 앞에: 쿠키 이름이 null 이어도 NPE 없음
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()                                      // 같은 이름 쿠키가 여러 개면 첫 번째
                .orElse(defaultValue);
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
     *
     * <p>59강: {@code value} 가 null 이거나 비어 있으면 <b>삭제</b>(지금 만료)로 본다. → {@link #deleteCookie(String)} 가 이것을 쓴다.
     * 쿠키 규칙(Path, HttpOnly)이 이 메서드 한 곳에만 있게 된다. (043 에서는 두 메서드가 각각 Path·HttpOnly 를 설정했다)
     *
     * <p>{@code Max-Age} 를 안 주므로 만든 쿠키는 <b>세션 쿠키</b>다: 브라우저를 완전히 닫으면 사라진다. (59강, 영구 쿠키는 범위 밖)
     */
    public void setCookie(String name, String value) {
        // new Cookie(name, null) 도 만들어지긴 하지만 "값 없음"을 한 가지("")로 통일해 아래 조건을 단순하게
        if (value == null) value = "";

        Cookie cookie = new Cookie(name, value);
        // Path 를 안 주면 브라우저는 응답한 URL 의 디렉터리(/api/v1/members/)를 경로로 삼는다.
        // → /api/v1/posts 같은 다른 API 로는 쿠키가 안 간다. "/" = 이 사이트의 모든 요청에 동행 (50강)
        cookie.setPath("/");
        // HttpOnly: 자바스크립트(document.cookie)로 읽을 수 없다. 브라우저는 여전히 자동으로 보낸다.
        // → XSS 스크립트가 심겨도 apiKey 를 꺼내 갈 수 없다. (46강)
        cookie.setHttpOnly(true);

        // 값이 없다 = 이 쿠키를 지워라. 수명 0초 → 브라우저가 받자마자 삭제 (55강, 59강에서 여기로)
        if (value.isBlank()) {
            cookie.setMaxAge(0);
        }

        resp.addCookie(cookie);
    }

    /**
     * 응답으로 쿠키를 삭제한다. → {@code Set-Cookie: name=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/; HttpOnly} (55강)
     *
     * <p>서버가 브라우저의 쿠키를 직접 지울 방법은 없다. 대신 "같은 쿠키를 지금 만료시켜라"를 보낸다.
     * <ul>
     *   <li>{@code setMaxAge(0)}: 수명 0초 → 브라우저가 받자마자 삭제.
     *       강의 화면에는 {@code Max-Age=0} 으로 보이지만, 이 저장소의 Tomcat 은 같은 뜻을 <b>과거 날짜의 Expires</b> 로 쓴다.</li>
     *   <li><b>이름·Path 가 만들 때와 같아야</b> 같은 쿠키로 본다. Path 가 다르면 별개의 쿠키가 하나 더 생길 뿐 원래 쿠키는 남는다.
     *       → setCookie 와 똑같이 {@code Path=/} (HttpOnly 도 맞춰 둔다)</li>
     * </ul>
     *
     * <p>59강: 043 에서는 setCookie 와 거의 같은 코드를 따로 갖고 있었다. 이제 "빈 값으로 setCookie" 한 줄.
     * → Path 를 바꾸게 되더라도 setCookie 만 고치면 생성·삭제가 함께 바뀐다. (둘이 어긋나면 삭제가 조용히 실패한다)
     */
    public void deleteCookie(String name) {
        setCookie(name, null);
    }
}
