package com.back.global.security;

import com.back.global.rq.Rq;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 우리 인증 방식(apiKey·JWT·쿠키)을 시큐리티가 이해하도록 "번역" 할 커스텀 필터. (105강~)
 *
 * <p>시큐리티는 우리 토큰을 모른다(99강). 시큐리티가 "인증됐나?" 를 판단하기 <b>전에</b>
 * 이 필터가 요청의 인증 정보를 읽어 처리해 둬야 한다(102강) → {@link SecurityConfig} 에서
 * {@code UsernamePasswordAuthenticationFilter} 앞에 끼운다.
 *
 * <p>지금(108~110강)은 요청에서 apiKey·accessToken 을 <b>꺼내 로그로 남기기만</b> 한다. 인증은 여전히 {@link Rq#getActor()}.
 * 인증 정보가 없는 요청(비로그인)은 막지 않고 통과시킨다(110강).
 *
 * <p>{@link OncePerRequestFilter}: 한 요청에 <b>딱 한 번</b>만 실행되는 필터의 부모 클래스.
 * {@code @Component} 로 등록한 필터는 스프링 부트가 일반 서블릿 필터로도 자동 등록하는데, 시큐리티 체인에도 넣었으니
 * 같은 요청에 두 번 불릴 수 있다. 부모 클래스가 "이미 실행됨" 표시를 요청에 남겨 두 번째는 건너뛴다.
 */
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    /**
     * 인증·인가 없이 열려 있어야 하는 API. (108강)
     * 예: 로그인 요청에 만료된 accessToken 쿠키가 남아 있어도 로그인은 되어야 한다.
     *
     * <p>강사 코드는 가입을 {@code /api/v1/members/join} 으로 적었지만, 실제 가입 URL 은 {@code POST /api/v1/members} 다
     * (V2 부터 그대로). 그래서 이 저장소는 실제 URL 을 적었다.
     */
    private static final List<String> PERMIT_ALL_URIS = List.of(
            "/api/v1/members/login",
            "/api/v1/members/logout",
            "/api/v1/members"
    );

    // 108강: 요청 헤더·쿠키를 읽는 방법은 Rq 에 이미 있다 → 같은 코드를 또 쓰지 않고 빌려 쓴다.
    // Rq 는 싱글톤이지만 안에 든 HttpServletRequest 는 프록시라, 호출할 때마다 "지금 처리 중인 요청" 으로 연결된다 (35강).
    // 주의: 이 주입 때문에 필터 → Rq → MemberService → PasswordEncoder 로 의존이 이어진다 → PasswordEncoder 는 AppConfig 에 (108-2)
    private final Rq rq;

    /**
     * 요청마다 한 번 실행된다. {@code filterChain.doFilter} 를 불러야 다음 필터 → ... → 컨트롤러로 요청이 이어진다.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        // 105강: System.out.println 대신 로거. logger 는 부모(GenericFilterBean)가 준비해 둔 것
        // DEBUG 레벨이라 스프링 부트 기본(INFO)에서는 안 보인다 → application.yaml 에서 com.back 을 DEBUG 로 (105-4, 106강)
        logger.debug("Processing request for " + request.getRequestURI());

        // 108강: API 가 아니면(Swagger·H2 콘솔·favicon 등) 우리 인증과 무관 → 바로 통과
        if (!request.getRequestURI().startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return; // doFilter 뒤에도 메서드는 계속 실행되므로 return 으로 끝내야 아래 코드가 돌지 않는다
        }

        // 108강: 인증이 필요 없는 API → 바로 통과
        if (PERMIT_ALL_URIS.contains(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKey = "";
        String accessToken = "";

        // 108강: Rq.getActor() 와 같은 규칙 — 헤더가 있으면 헤더만, 없으면 쿠키
        String headerAuthorization = rq.getHeader("Authorization", "");

        if (!headerAuthorization.isBlank()) {
            if (headerAuthorization.startsWith("Bearer ")) {
                // "Bearer {apiKey} {accessToken}" → 최대 3조각 (75강)
                String[] headerAuthorizationBits = headerAuthorization.split(" ", 3);

                apiKey = headerAuthorizationBits[1];
                accessToken = headerAuthorizationBits.length == 3 ? headerAuthorizationBits[2] : "";
            } else {
                // 강사 코드는 여기서 401-2 를 던진다. 하지만 112강 전까지는 필터의 예외를 JSON 으로 바꿔 줄 곳이 없어서
                // (GlobalExceptionHandler 는 컨트롤러 예외만 잡는다) 응답이 500 이 된다.
                // → 지금은 기록만 하고 통과시켜 Rq.getActor() 가 지금처럼 401-2 를 응답하게 둔다. 던지는 것은 112강(073)에서.
                logger.debug("Authorization 헤더가 Bearer 형식이 아님 → Rq 에서 401-2");
            }
        } else {
            apiKey = rq.getCookieValue("apiKey", "");
            accessToken = rq.getCookieValue("accessToken", "");
        }

        // 108강: 제대로 꺼냈는지 눈으로 확인하는 용도. 비밀값이므로 운영(INFO)에서는 찍히지 않는 DEBUG 로만.
        logger.debug("apiKey : " + apiKey);
        logger.debug("accessToken : " + accessToken);

        boolean isApiKeyExists = !apiKey.isBlank();
        boolean isAccessTokenExists = !accessToken.isBlank();

        // 110강: 인증 정보가 하나도 없다 = 로그인 안 한 요청. 막지 않고 그냥 통과시킨다.
        // 글 목록·단건 조회처럼 비로그인도 쓰는 API 가 있다. "누구인지 확인" 은 이 필터, "들어가도 되는지" 판단은 다른 곳의 일
        // (지금은 컨트롤러의 rq.getActor(), 나중에는 시큐리티 인가 설정). 신분증 확인 담당과 입장 결정 담당을 나눈다.
        if (!isApiKeyExists && !isAccessTokenExists) {
            logger.debug("인증 정보 없음 → 그냥 통과 (110강)");
            filterChain.doFilter(request, response);
            return;
        }

        // 다음 필터로 넘긴다. 이 줄이 없으면 요청이 여기서 끝나 컨트롤러에 도착하지 못한다 (107강 실험 2)
        filterChain.doFilter(request, response);
    }
}
