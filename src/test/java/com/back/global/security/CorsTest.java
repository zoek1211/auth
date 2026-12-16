package com.back.global.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CORS 테스트. (132강, 강의에 없는 테스트)
 *
 * <p>브라우저는 다른 출처(예: 프런트 개발 서버 {@code http://localhost:3000})에서 우리 API 로 PUT·DELETE·JSON POST 를 보내기 전에
 * 먼저 "보내도 되나?" 를 묻는 <b>preflight</b> 요청({@code OPTIONS} + {@code Origin} + {@code Access-Control-Request-Method})을 보낸다.
 * preflight 에는 쿠키·Authorization 이 실리지 않는다 → 인증이 필요한 URL 이라도 시큐리티가 막으면 안 된다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class CorsTest {
    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("허용된 출처의 preflight → 200 + Access-Control-Allow-* — 로그인이 필요한 URL(PUT /posts/1)이어도 (132강)")
    void t1() throws Exception {
        // 101 까지: MVC 의 CORS(WebMvcConfig)는 시큐리티 필터 "뒤" 에 있어, 인증 정보 없는 OPTIONS 를 시큐리티가 먼저 401-1 로 막았다
        for (String origin : List.of("http://localhost:3000", "https://cdpn.io")) {
            mvc.perform(
                            options("/api/v1/posts/1")
                                    .header("Origin", origin)
                                    .header("Access-Control-Request-Method", "PUT")
                                    .header("Access-Control-Request-Headers", "Content-Type, Authorization")
                    )
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origin))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true")) // 쿠키를 실어 보내도 된다
                    .andExpect(header().string("Access-Control-Allow-Methods", "GET,POST,PUT,PATCH,DELETE,OPTIONS"))
                    .andExpect(header().string("Access-Control-Allow-Headers", "Content-Type, Authorization"));
        }
    }

    @Test
    @DisplayName("허용되지 않은 출처의 preflight → 403, Access-Control-Allow-Origin 없음 (132강)")
    void t2() throws Exception {
        var result = mvc.perform(
                        options("/api/v1/posts/1")
                                .header("Origin", "https://evil.example")
                                .header("Access-Control-Request-Method", "PUT")
                )
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andReturn();

        // 스프링의 CORS 처리기가 직접 거절한다 (우리 401·403 JSON 이 아니다)
        assertThat(result.getResponse().getContentAsString()).isEqualTo("Invalid CORS request");
    }

    @Test
    @DisplayName("실제 요청(공개 GET)에도 허용 출처면 Access-Control-Allow-Origin — 브라우저가 응답을 자바스크립트에 넘겨준다 (132강)")
    void t3() throws Exception {
        mvc.perform(get("/api/v1/posts").header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
}
