package com.back.domain.post.post.controller;

import com.back.domain.post.post.service.PostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 관리자용 글 API 테스트. (94강~)
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1AdmPostControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PostService postService;

    @Test
    @DisplayName("글 수, 관리자 → 200 {all} (94강)")
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/posts/count")
                                // test 프로필의 샘플 회원 apiKey = username (53강)
                                .header("Authorization", "Bearer admin")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1AdmPostController.class))
                .andExpect(handler().methodName("count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.all").value(postService.count()));
    }

    @Test
    @DisplayName("글 수, 일반 회원·인증 없음 → 둘 다 시큐리티가 403(본문 없음), 컨트롤러에 가지 않는다 (119강 시점, 강사 094-3 에는 없는 테스트)")
    void t2() throws Exception {
        // 081(119강): hasRole("ADMIN") 만 넣은 상태. 실패 응답 모양은 082 에서 우리 계약(403-1·401-1)으로
        mvc
                .perform(
                        get("/api/v1/adm/posts/count")
                                .header("Authorization", "Bearer user1")
                )
                .andDo(print())
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));

        mvc
                .perform(
                        get("/api/v1/adm/posts/count")
                )
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden()); // 인증 없음도 403 — 기본 Http403ForbiddenEntryPoint
    }
}
