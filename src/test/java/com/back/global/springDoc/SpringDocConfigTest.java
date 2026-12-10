package com.back.global.springDoc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * OpenAPI 문서에 인증 방식이 들어갔는지. (57강, 강의에는 없는 테스트)
 *
 * <p>Swagger UI 의 Authorize 버튼은 {@code /v3/api-docs/{그룹}} JSON 을 보고 그린다.
 * 화면 대신 그 JSON 을 검사한다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class SpringDocConfigTest {
    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("apiV1 문서: securitySchemes.bearerAuth = HTTP bearer, 글 작성 API 가 bearerAuth 를 요구")
    void t1() throws Exception {
        mvc
                .perform(get("/v3/api-docs/apiV1"))
                .andExpect(status().isOk())
                // @SecurityScheme → components.securitySchemes
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                // @SecurityRequirement(컨트롤러) → 각 API 의 security 목록 (Swagger UI 의 자물쇠 아이콘)
                .andExpect(jsonPath("$.paths['/api/v1/posts'].post.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/members/me'].get.security[0].bearerAuth").isArray());
    }
}
