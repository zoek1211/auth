package com.back.global.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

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
public class SecurityConfigTest {
    @Autowired
    private MockMvc mvc;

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
}
