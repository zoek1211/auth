package com.back.global.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.Filter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * {@link SecurityConfig} 가 시큐리티 기본 동작을 어떻게 바꿨는지 확인한다. (97강, 강의에 없는 테스트)
 *
 * <p>{@code @AutoConfigureMockMvc} 는 시큐리티 필터 체인도 MockMvc 에 끼워 넣는다 → 실제 요청과 같은 필터를 지난다.
 * (그래서 의존성만 넣었을 때 기존 테스트 76개가 401·302 로 실패했다)
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(OutputCaptureExtension.class) // 105강: 콘솔 출력(로그)을 테스트에서 읽기 위해
public class SecurityConfigTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private FilterChainProxy filterChainProxy; // 시큐리티 필터 체인들을 담은 진짜 서블릿 필터

    @Test
    @DisplayName("인증 정보 없이 공개 API → 200 (시큐리티 기본값이면 401) — permitAll")
    void t1() throws Exception {
        mvc
                .perform(get("/api/v1/posts"))
                .andDo(print())
                .andExpect(status().isOk())
                // 기본 설정이라면 붙었을 HTTP Basic 요구 헤더가 없다
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    @Test
    @DisplayName("CSRF 토큰 없이 POST(로그인) → 200 (CSRF 를 켜 두면 403) — csrf disable, 98강")
    void t2() throws Exception {
        mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("응답 헤더 X-Frame-Options: SAMEORIGIN (기본값 DENY 면 H2 콘솔 iframe 이 안 그려진다)")
    void t3() throws Exception {
        mvc
                .perform(get("/api/v1/posts"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"));
    }

    // ===== 105강: CustomAuthenticationFilter =====

    @Test
    @DisplayName("시큐리티 필터 체인에 CustomAuthenticationFilter 가 있고, 보안 컨텍스트 준비 뒤·인가 판단 앞에 있다 (105강)")
    void t4() {
        // SecurityConfig 의 filterChain 빈 하나 → 체인 하나. 그 안의 필터 순서를 꺼낸다
        List<Filter> filters = filterChainProxy.getFilterChains().getFirst().getFilters();
        List<Class<?>> types = filters.stream().<Class<?>>map(Object::getClass).toList();

        int custom = types.indexOf(CustomAuthenticationFilter.class);
        assertThat(custom).isNotNegative();
        // addFilterBefore(…, UsernamePasswordAuthenticationFilter.class) 의 결과:
        // 이 체인에는 폼 로그인이 없어 UsernamePasswordAuthenticationFilter 자체는 없지만, 그 "자리" 에 들어간다
        assertThat(custom).isGreaterThan(types.indexOf(SecurityContextHolderFilter.class)); // 보안 컨텍스트 준비 뒤
        assertThat(custom).isLessThan(types.indexOf(AuthorizationFilter.class));           // "들어갈 수 있나" 판단 앞
    }

    @Test
    @DisplayName("요청마다 DEBUG 로그 \"Processing request for {URI}\" 가 딱 한 번 (105~106강, OncePerRequestFilter)")
    void t5(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/posts/1"));

        // com.back: DEBUG 설정이 없으면(부트 기본 INFO) 출력되지 않는다
        String log = "Processing request for /api/v1/posts/1";
        assertThat(output.getOut()).contains(log);
        // @Component 라서 일반 서블릿 필터로도 등록되지만, OncePerRequestFilter 가 두 번째 실행을 건너뛴다
        assertThat(output.getOut().split(log, -1).length - 1).isEqualTo(1);
    }
}
