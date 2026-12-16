package com.back.global.security;

import com.back.global.rsData.RsData;
import com.back.standard.util.Ut;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * 스프링 시큐리티 설정. (97강)
 *
 * <p>의존성만 넣으면(96강) 시큐리티는 기본 설정으로 <b>모든 요청을 막는다</b> — 로그인 폼(/login)·HTTP Basic, 자체 user 계정.
 * 우리 인증(apiKey·JWT·쿠키)은 시큐리티가 모르므로, 우리 로그인 API 조차 401 이 된다.
 *
 * <p>4부의 목표는 인증·인가를 시큐리티에 맡기는 것이다. 처음(97강)에는 시큐리티가 우리 방식을 이해하지 못해(99강) <b>전부 허용</b>했다.
 * 커스텀 필터(105강~)가 인증 결과를 시큐리티에 알리게 되면서(114·118강) 인가를 하나씩 시큐리티로 옮긴다.
 * <ul>
 *   <li>119강: 관리자 경로 {@code /api/*}{@code /adm/**} 는 {@code ROLE_ADMIN} 만</li>
 *   <li>119-3: 시큐리티가 막을 때의 응답도 우리 계약으로 — 인증 없음 401-1, 권한 없음 403-1</li>
 *   <li>120강: 공개 API 만 골라 허용하고, 나머지 API 는 로그인(인증)해야 — 컨트롤러가 "로그인했나?" 를 확인하지 않아도 된다</li>
 *   <li>129강: REST API 에서 안 쓰는 기능(폼 로그인·로그아웃·HTTP Basic·세션 관리)을 명시적으로 끈다</li>
 *   <li>132강: CORS 도 여기서 — preflight 를 인가 규칙보다 먼저 처리</li>
 * </ul>
 *
 * <p>시큐리티가 하는 인가는 <b>URL 접근 권한</b>뿐이다(117강). "이 글의 작성자인가?" 는 여전히 엔티티·컨트롤러가 확인한다.
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final CustomAuthenticationFilter customAuthenticationFilter; // 105강
    // 125-3 에는 ObjectMapper 를 주입받았다. 126강: Ut.json.toString 으로 바꿔 필요 없다
    // PasswordEncoder 빈은 104강에서 여기 두었다가 108-2강에서 AppConfig 로 옮겼다 (순환참조 → AppConfig#passwordEncoder 주석)

    /**
     * 시큐리티 필터 체인. 요청은 컨트롤러에 가기 전에 이 체인(필터 여러 개)을 순서대로 지난다. (100강)
     *
     * <p>{@code HttpSecurity} 는 빌더 — 메서드를 이어 붙여 설정한 뒤 {@code build()} 로 체인을 만든다.
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
                // 132강: CORS 를 시큐리티 체인 맨 앞쪽(CorsFilter)에서 처리한다. 아래 corsConfigurationSource() 빈을 쓴다.
                // 101 까지는 MVC 설정(WebMvcConfig)이 처리했는데, 그건 시큐리티 필터 "뒤" 라서 인증 정보 없는 preflight(OPTIONS)를
                // 시큐리티가 먼저 401-1 로 막았다. CorsFilter 는 preflight 에 직접 응답하고 체인을 끝내므로 인가 규칙까지 가지 않는다
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(
                        auth -> auth
                                // 위에서부터 처음 맞는 규칙 하나만 적용된다 (119강). 그래서 좁은 규칙을 위에 둔다.

                                // 120강: 비로그인도 쓰는 조회 API (GET 만 — 같은 URL 의 POST·PUT·DELETE 는 아래 authenticated 로 간다)
                                // {id:\\d+} = 숫자만. /api/v1/posts/abc 같은 요청은 이 규칙에 안 맞는다
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/*/posts",
                                        "/api/*/posts/{id:\\d+}",
                                        "/api/*/posts/{postId:\\d+}/comments",
                                        "/api/*/posts/{postId:\\d+}/comments/{id:\\d+}"
                                ).permitAll()
                                // 120강: 로그인·로그아웃은 로그인 전에(또는 만료 뒤에) 부르는 API
                                .requestMatchers(
                                        "/api/*/members/login",
                                        "/api/*/members/logout"
                                ).permitAll()
                                // 120강: 회원가입. POST 만 — 같은 경로의 다른 메서드가 생겨도 열리지 않게
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/*/members"
                                ).permitAll()
                                // 119강: 관리자 API 는 ROLE_ADMIN 권한(필터가 isAdmin() 이면 넣어 줌, 118강)이 있어야 한다.
                                // "*" = 경로 한 칸(v1, v2 ...), "**" = 그 아래 몇 칸이든. → /api/v1/adm/members/1 도 해당
                                // 아래 "/api/*/**" 보다 위에 있어야 한다 (아래에 있으면 authenticated 가 먼저 맞아 user1 도 통과)
                                .requestMatchers("/api/*/adm/**").hasRole("ADMIN")
                                // 120강: 그 밖의 API 는 전부 로그인 필요 (글·댓글 작성/수정/삭제, 내 정보 ...)
                                // 새 API 를 만들면 기본이 "잠김" → 공개하려면 위 목록에 일부러 넣어야 한다
                                .requestMatchers("/api/*/**").authenticated()
                                // API 가 아닌 것(Swagger UI, H2 콘솔, favicon, /error 등)은 허용.
                                // 097 의 favicon·h2-console 개별 줄은 이 줄에 포함되므로 지웠다 (강사 코드와 같음)
                                .anyRequest().permitAll()
                )
                .headers(
                        headers -> headers
                                .frameOptions(
                                        // 시큐리티 기본값 X-Frame-Options: DENY → 다른 페이지 안에 iframe 으로 못 띄운다(클릭재킹 방어).
                                        // H2 콘솔은 화면을 iframe 으로 나눠 그리므로 DENY 면 빈 화면. 같은 사이트 안에서는 허용(SAMEORIGIN)
                                        HeadersConfigurer.FrameOptionsConfig::sameOrigin
                                )
                )
                // CSRF 토큰 검사 끔 (98강): 켜 두면 POST/PUT/DELETE 에 시큐리티가 발급한 CSRF 토큰이 없으면 403.
                // 이 API 는 폼 페이지를 서버가 그려 주지 않으므로 토큰을 받을 곳이 없다.
                // 쿠키 인증을 쓰지만 다른 사이트에서 시작된 요청에는 쿠키가 실리지 않는다 → README 98강 표
                // (98강 당시엔 브라우저 기본 SameSite=Lax 에 기댔고, 131강부터 Rq.setCookie 가 SameSite=Strict 를 명시)
                .csrf(AbstractHttpConfigurer::disable)
                // 129강: REST API 에서 쓰지 않는 시큐리티 기능을 명시적으로 끈다. 필수는 아니지만 설정만 읽어도 "무엇을 안 쓰는지" 보인다
                // 폼 로그인(로그인 페이지 + POST /login) — 우리 로그인은 POST /api/v1/members/login (JSON). 이 체인에선 원래 꺼져 있었다
                .formLogin(AbstractHttpConfigurer::disable)
                // 시큐리티 기본 로그아웃 — 켜져 있으면 /logout 을 가로채 302 → /login?logout. 우리 로그아웃은 DELETE /api/v1/members/logout
                .logout(AbstractHttpConfigurer::disable)
                // HTTP Basic(Authorization: Basic base64(아이디:비번)) — 우리는 Bearer apiKey·JWT. 이 체인에선 원래 꺼져 있었다
                .httpBasic(AbstractHttpConfigurer::disable)
                // 세션 관리(세션 고정 공격 방어, 동시 세션 제한 등) — 로그인 상태를 세션이 아니라 요청마다 토큰으로 확인하므로 필요 없다
                .sessionManagement(AbstractHttpConfigurer::disable)
                // 105강: 우리 필터를 UsernamePasswordAuthenticationFilter "앞" 에.
                // 시큐리티가 인증 여부를 판단하는 필터들보다 먼저 우리 인증 정보(apiKey·JWT)를 처리해 두기 위해 (102강)
                .addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // 119-3: 시큐리티가 막았을 때의 응답을 우리 계약(RsData 모양 JSON)으로.
                // 정하지 않으면 시큐리티 기본값 → 인증 없음도 403, 본문은 스프링 부트 기본 오류 JSON (081)
                .exceptionHandling(
                        exceptionHandling -> exceptionHandling
                                // 인증 안 된 요청(익명)이 인증이 필요한 곳에 왔을 때. "로그인하러 가세요" 담당
                                // (폼 로그인이면 로그인 페이지로 리다이렉트하는 자리. REST API 라서 401 JSON)
                                .authenticationEntryPoint(
                                        (request, response, authException) -> {
                                            // charset=UTF-8: 없으면 응답 기본 인코딩(ISO-8859-1)이라 한글 msg 가 깨진다 (073 과 같은 이유)
                                            response.setContentType("application/json;charset=UTF-8");
                                            response.setStatus(401);
                                            // 125-3: 템플릿 대신 RsData 를 직렬화 → 컨트롤러 오류 응답과 같은 모양(data: null 포함). 126강: Ut.json
                                            response.getWriter().write(
                                                    Ut.json.toString(
                                                            new RsData<Void>("401-1", "로그인 후 이용해주세요.")
                                                    )
                                            );
                                        }
                                )
                                // 인증은 됐지만 권한이 모자랄 때 (예: user1 → 관리자 API). "누군지 알지만 안 된다"
                                .accessDeniedHandler(
                                        (request, response, accessDeniedException) -> {
                                            response.setContentType("application/json;charset=UTF-8");
                                            response.setStatus(403);
                                            response.getWriter().write(
                                                    Ut.json.toString(
                                                            new RsData<Void>("403-1", "권한이 없습니다.")
                                                    )
                                            );
                                        }
                                )
                );

        return http.build();
    }

    /**
     * CORS 규칙. (132강, 101 까지 {@code WebMvcConfig.addCorsMappings} 에 있던 것을 시큐리티 쪽으로)
     *
     * <p>CORS = 브라우저가 "다른 출처(스킴·호스트·포트 중 하나라도 다른 곳)의 페이지가 우리 API 를 부르는 것" 을 허락받는 절차.
     * 서버가 응답 헤더 {@code Access-Control-Allow-*} 로 허락하지 않으면 브라우저가 응답을 자바스크립트에 넘겨주지 않는다.
     * (curl·Postman 은 브라우저가 아니라 CORS 와 무관하다)
     */
    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // 허용할 출처: 강의 실습용 코드펜(cdpn.io)과 프런트 개발 서버(localhost:3000)
        configuration.setAllowedOrigins(List.of("https://cdpn.io", "http://localhost:3000"));
        // 132강: OPTIONS 가 추가됐다 (WebMvcConfig 에는 없었다)
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        // 쿠키(apiKey·accessToken)를 실은 요청을 허용. 이때는 출처를 "*" 로 둘 수 없고 위처럼 정확히 적어야 한다 (CORS 규칙)
        configuration.setAllowCredentials(true);
        // 요청 헤더는 모두 허용 (Content-Type: application/json, Authorization 등)
        configuration.setAllowedHeaders(List.of("*"));

        // /api/** 에만 적용 (Swagger·H2 콘솔은 같은 출처에서 쓰므로 필요 없다)
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);

        return source;
    }
}
