package com.back.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 우리 인증 방식(apiKey·JWT·쿠키)을 시큐리티가 이해하도록 "번역" 할 커스텀 필터. (105강~)
 *
 * <p>시큐리티는 우리 토큰을 모른다(99강). 시큐리티가 "인증됐나?" 를 판단하기 <b>전에</b>
 * 이 필터가 요청의 인증 정보를 읽어 처리해 둬야 한다(102강) → {@link SecurityConfig} 에서
 * {@code UsernamePasswordAuthenticationFilter} 앞에 끼운다.
 *
 * <p>지금(105강)은 요청 URL 을 로그로 남기고 다음 필터로 넘기기만 한다.
 *
 * <p>{@link OncePerRequestFilter}: 한 요청에 <b>딱 한 번</b>만 실행되는 필터의 부모 클래스.
 * {@code @Component} 로 등록한 필터는 스프링 부트가 일반 서블릿 필터로도 자동 등록하는데, 시큐리티 체인에도 넣었으니
 * 같은 요청에 두 번 불릴 수 있다. 부모 클래스가 "이미 실행됨" 표시를 요청에 남겨 두 번째는 건너뛴다.
 */
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    /**
     * 요청마다 한 번 실행된다. {@code filterChain.doFilter} 를 불러야 다음 필터 → ... → 컨트롤러로 요청이 이어진다.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        // 105강: System.out.println 대신 로거. logger 는 부모(GenericFilterBean)가 준비해 둔 것
        // DEBUG 레벨이라 스프링 부트 기본(INFO)에서는 안 보인다 → application.yaml 에서 com.back 을 DEBUG 로 (105-4, 106강)
        logger.debug("Processing request for " + request.getRequestURI());

        // 다음 필터로 넘긴다. 이 줄이 없으면 요청이 여기서 끝나 컨트롤러에 도착하지 못한다 (107강 실험 2)
        filterChain.doFilter(request, response);
    }
}
