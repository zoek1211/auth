package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.global.security.SecurityUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;

/**
 * Rq = Request 의 줄임말. 컨트롤러들이 공통으로 쓰는 "현재 요청" 관련 기능을 모아둔 곳. (31강)
 *
 * <p>27~30강(이 저장소 021~024)에서 글·댓글 컨트롤러 6곳에 "헤더 → apiKey → 회원" 코드가 복붙됐다.
 * 33강에서 그 코드를 {@code getActor()} 하나로 모았다. 컨트롤러는 이제 {@code rq.getActor()} 한 줄이면 된다.
 *
 * <p>34강: Rq 는 비즈니스 로직(서비스)이 아니라 <b>컨트롤러 수준의 중복</b>(요청에서 무언가 꺼내기)을 모으는 역할이다.
 * 그래서 서비스가 아니라 global/rq 에 두고, 컨트롤러(와 108강부터 인증 필터)에서만 쓴다.
 *
 * <h3>스코프의 역사: 요청 → 싱글톤 → 요청 → 다시 싱글톤 (31·35·122·123강)</h3>
 * <ul>
 *   <li>31~34강(025~026): {@code @RequestScope} — 요청마다 Rq 를 새로 만들었다.</li>
 *   <li>35강(029): Rq 가 요청별 값을 <b>필드에 저장하지 않으므로</b> 싱글톤이어도 됐다.
 *       주입된 {@link HttpServletRequest} 가 "현재 요청으로 연결해 주는" 프록시라, Rq 가 1개여도 요청끼리 섞이지 않았다.
 *       그때 남긴 주의: "요청별 값(예: actor)을 필드로 두는 순간 요청끼리 섞인다 → 그때는 다시 {@code @RequestScope}".</li>
 *   <li>122강(085): 바로 그 순간이 왔다. 필터가 인증한 회원을 Rq 의 {@code actor} <b>필드</b>에 넣었다 → {@code @RequestScope}.</li>
 *   <li><b>123강(091)</b>: 그런데 필터는 같은 회원을 시큐리티({@code SecurityContextHolder})에도 적는다 — 같은 정보가 두 곳에.
 *       {@link SecurityUser} 에 id·username·name 이 있으니 거기서 {@link Member} 를 <b>복원</b>하면 된다.
 *       {@code actor} 필드가 사라지면 요청별 값이 없으므로 35강의 조건 그대로 다시 싱글톤.</li>
 * </ul>
 *
 * <p>요청별 값은 Rq 가 아니라 {@code req}(요청 프록시)와 {@code SecurityContextHolder}(요청 스레드별 메모장, 124강)가 들고 있다.
 * 이 동작은 {@code RqTest} 가 증명한다.
 */
@Component // 123강: 다시 싱글톤 (@RequestScope 제거)
@RequiredArgsConstructor
public class Rq {
    // 122강: 인증(apiKey·JWT 확인)은 이제 CustomAuthenticationFilter 의 일 → Rq 에는 MemberService 가 필요 없다.
    // (덤: 108강의 순환참조 고리 "필터 → Rq → MemberService" 중 Rq 쪽 고리가 사라졌다. 필터는 여전히 MemberService 를 쓴다)

    // HttpServletRequest 는 프록시가 주입된다 — "호출 시점의 현재 요청" 으로 연결 (35강). 싱글톤 Rq 가 요청별로 동작하는 이유
    private final HttpServletRequest req;
    // 48강: 요청마다 HttpServletRequest(받은 편지)와 HttpServletResponse(보낼 편지)가 한 쌍으로 생긴다.
    // 응답도 req 와 같은 원리로 "현재 요청의 응답"으로 연결되는 프록시가 주입된다.
    private final HttpServletResponse resp;

    /**
     * 현재 요청을 보낸 회원(actor). 시큐리티에 적힌 인증 정보({@link SecurityUser})로부터 복원한다. (123강)
     *
     * <p>33강~112강까지는 이 메서드가 헤더·쿠키를 읽고 apiKey·accessToken 으로 직접 인증했다.
     * 122강에서 인증을 필터로 넘기고 필터가 넣어 준 {@code actor} 필드를 돌려줬다.
     * 123강: 필터는 이미 같은 회원을 {@code SecurityContextHolder} 에 적어 두었다(114~115강) → 거기서 읽으면 Rq 에 저장할 것이 없다.
     *
     * <p>로그인이 필요한 API 는 시큐리티 인가(120강, {@code /api/*}{@code /**} authenticated)가 컨트롤러 앞에서 막으므로,
     * 그런 컨트롤러에서 부르면 <b>null 이 아니다</b>. 공개 API(글 목록 등)에서 비로그인이면 null.
     *
     * <p>돌려주는 객체는 DB 에서 읽은 것이 아니라 id·username·name 만 채운 "신분증 사본" 이다 (84·86강과 같은 생성자).
     * apiKey 로 인증한 경우에도 마찬가지 — 필터가 DB 에서 읽은 회원이 아니라 사본이 나온다.
     * 가입일 등 최신 정보가 필요하면 id 로 다시 조회한다 (87강, 내 정보).
     *
     * @return 인증된 회원, 인증 정보 없는 요청이면 null
     */
    public Member getActor() {
        return Optional
                // 124강: SecurityContext 는 요청(스레드)마다 따로 — 싱글톤 Rq 가 읽어도 "지금 요청" 의 인증 정보다
                .ofNullable(SecurityContextHolder.getContext().getAuthentication()) // 요청 밖 등 아무도 안 적었으면 null
                .map(Authentication::getPrincipal)
                // 함정: 비로그인 요청도 null 이 아니다. 우리 필터 뒤의 AnonymousAuthenticationFilter 가
                // principal 이 문자열 "anonymousUser" 인 익명 인증을 넣어 둔다 → 타입을 확인해야 공개 API 에서 ClassCastException 이 안 난다
                .filter(principal -> principal instanceof SecurityUser)
                .map(principal -> (SecurityUser) principal)
                .map(securityUser -> new Member(securityUser.getId(), securityUser.getUsername(), securityUser.getName()))
                .orElse(null);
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
     * <p>131강: {@code Domain=localhost}, {@code Secure}, {@code SameSite=Strict}, 수명 1년({@code Max-Age=31536000}).
     * → {@code Set-Cookie: name=value; Path=/; Domain=localhost; Max-Age=31536000; Expires=...; Secure; HttpOnly; SameSite=Strict}
     * (100 까지는 Max-Age 가 없는 세션 쿠키였다: 브라우저를 완전히 닫으면 사라졌다)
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
        // 131강: 이 쿠키가 따라갈 도메인. localhost(포트 무관)로 가는 요청에만 붙는다.
        // 강사 코드대로 고정값 — 다른 주소(127.0.0.1, 운영 도메인)로 접속하면 브라우저가 이 쿠키를 저장하지 않는다 (README 101 남은 문제)
        cookie.setDomain("localhost");
        // 131강: HTTPS 로만 보낸다(도청 방지). 예외로 브라우저·curl 은 http://localhost 를 "안전한 출처" 로 쳐서 개발 중에도 동작한다
        cookie.setSecure(true);
        // 131강: 다른 사이트에서 시작된 요청에는 이 쿠키를 아예 싣지 않는다 (CSRF 방어, 98강 표). 브라우저 기본값은 Lax
        cookie.setAttribute("SameSite", "Strict");

        // 값이 없다 = 이 쿠키를 지워라. 수명 0초 → 브라우저가 받자마자 삭제 (55강, 59강에서 여기로)
        if (value.isBlank()) cookie.setMaxAge(0);
        // 131강: 값이 있으면 1년. 100 까지는 Max-Age 가 없는 세션 쿠키라 브라우저를 닫으면 로그인이 풀렸다.
        // accessToken 쿠키도 1년 살지만 토큰 자체는 20분이면 만료 → 그때는 apiKey 쿠키로 재발급 (88강). 쿠키 수명 ≠ 토큰 수명
        else cookie.setMaxAge(60 * 60 * 24 * 365);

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
