package com.back.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 스프링 시큐리티 설정. (97강)
 *
 * <p>의존성만 넣으면(96강) 시큐리티는 기본 설정으로 <b>모든 요청을 막는다</b> — 로그인 폼(/login)·HTTP Basic, 자체 user 계정.
 * 우리 인증(apiKey·JWT·쿠키)은 시큐리티가 모르므로, 우리 로그인 API 조차 401 이 된다.
 *
 * <p>4부의 목표는 인증·인가를 시큐리티에 맡기는 것이지만, 아직 시큐리티가 우리 방식을 이해하지 못한다(99강).
 * 그래서 일단 <b>전부 허용</b>하고, 인증·인가는 지금처럼 컨트롤러({@code rq.getActor()}, {@code isAdmin()})가 한다.
 * 시큐리티가 우리 방식을 이해하게 만드는 일은 커스텀 필터(105강~)부터.
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final CustomAuthenticationFilter customAuthenticationFilter; // 105강

    /**
     * 비밀번호 암호화기. (104강)
     *
     * <p>BCrypt = <b>단방향</b> 해시. 해시값에서 원래 비밀번호를 되돌릴(복호화) 방법이 없다.
     * 로그인 때는 입력값을 같은 방식으로 해시해서 비교한다({@code matches}).
     * 같은 "1234" 라도 매번 다른 솔트(랜덤 값)가 섞여 해시가 달라진다 → 해시 표(레인보우 테이블)로 역추적하기 어렵다.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 시큐리티 필터 체인. 요청은 컨트롤러에 가기 전에 이 체인(필터 여러 개)을 순서대로 지난다. (100강)
     *
     * <p>{@code HttpSecurity} 는 빌더 — 메서드를 이어 붙여 설정한 뒤 {@code build()} 로 체인을 만든다.
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
                .authorizeHttpRequests(
                        auth -> auth
                                // 위에서부터 처음 맞는 규칙이 적용된다. 지금은 "/**" 가 모든 요청을 허용하므로
                                // 아래 anyRequest().authenticated() 까지 가는 요청은 없다 (나중에 "/**" 를 좁히면 의미가 생긴다)
                                .requestMatchers("/favicon.ico").permitAll()
                                .requestMatchers("/h2-console/**").permitAll()
                                .requestMatchers("/**").permitAll()
                                .anyRequest().authenticated()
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
                // 쿠키 인증을 쓰지만 브라우저 기본 SameSite=Lax 라서 다른 사이트의 POST 에는 쿠키가 실리지 않는다 → README 98강 표
                .csrf(AbstractHttpConfigurer::disable)
                // 105강: 우리 필터를 UsernamePasswordAuthenticationFilter "앞" 에.
                // 시큐리티가 인증 여부를 판단하는 필터들보다 먼저 우리 인증 정보(apiKey·JWT)를 처리해 두기 위해 (102강)
                .addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
