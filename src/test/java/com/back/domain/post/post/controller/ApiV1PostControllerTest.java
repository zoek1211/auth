package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1PostControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PostService postService;
    @Autowired
    private MemberService memberService;

    // 테스트용: 샘플 회원의 apiKey 조회 (apiKey 는 실행할 때마다 새로 발급되는 UUID 라 하드코딩할 수 없다)
    private String apiKeyOf(String username) {
        return memberService.findByUsername(username).get().getApiKey();
    }


    @Test
    @DisplayName("글 작성")
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        Post post = postService.findLatest().get();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 작성되었습니다.".formatted(post.getId())))
                .andExpect(jsonPath("$.data.id").value(post.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.authorId").value(post.getAuthor().getId()))
                .andExpect(jsonPath("$.data.authorName").value(post.getAuthor().getName()))
                // user1 의 apiKey 로 요청했으므로 작성자는 "유저1"
                .andExpect(jsonPath("$.data.authorName").value("유저1"))
                .andExpect(jsonPath("$.data.title").value("제목"))
                .andExpect(jsonPath("$.data.content").value("내용"));
    }

    @Test
    @DisplayName("글 작성, without title")
    void t7() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("""
                        title-NotBlank-must not be blank
                        title-Size-size must be between 2 and 100
                        """.stripIndent().trim()));
    }

    @Test
    @DisplayName("글 작성, without content")
    void t8() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": ""
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("""
                        content-NotBlank-must not be blank
                        content-Size-size must be between 2 and 5000
                        """.stripIndent().trim()));
    }

    @Test
    @DisplayName("글 작성, with wrong json syntax")
    void t9() throws Exception {

        String wrongJsonBody = """
                {
                    "title": 제목",
                    content": "내용"
                """;

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(wrongJsonBody)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("요청 본문이 올바르지 않습니다.".stripIndent().trim()));
    }

    // ===== 글 작성 시 apiKey 인증 (15강) → Authorization: Bearer 헤더 (23강) =====

    @Test
    @DisplayName("글 작성, apiKey 의 주인이 작성자가 된다")
    void t10() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKeyOf("user2"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorName").value("유저2"));
    }

    @Test
    @DisplayName("글 작성, Authorization 헤더 없음 → 400-1 (25강)")
    void t11() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // @RequestHeader 는 기본 required = true → 헤더가 없으면 MissingRequestHeaderException.
        // 24강까지는 처리기가 없어 스프링 기본 오류(RsData 아님)였다.
        // 25강: GlobalExceptionHandler 가 받아서 다른 검증 실패와 같은 400-1 RsData 로 바꾼다.
        resultActions
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(result -> assertThat(result.getResolvedException())
                        .isInstanceOf(MissingRequestHeaderException.class))
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                // "헤더이름-NotBlank-예외메시지" (헤더 이름은 @RequestHeader 에 적은 그대로 → 대문자 A)
                .andExpect(jsonPath("$.msg").value(Matchers.startsWith("Authorization-NotBlank-")));
    }

    @Test
    @DisplayName("글 작성, 형식이 맞지 않는 Authorization(너무 짧음) → 400-1")
    void t12() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer short-key")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // DB 를 조회하기 전에 @Size(min = 30, max = 50) 에서 걸러진다.
        // 필드 이름은 컨트롤러 파라미터 이름(authorization)
        resultActions
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("authorization-Size-size must be between 30 and 50"));
    }

    @Test
    @DisplayName("글 작성, 존재하지 않는 apiKey → 401-1")
    void t13() throws Exception {
        // 형식(UUID, 36자)은 맞지만 어떤 회원에게도 발급되지 않은 키
        String unknownApiKey = "00000000-0000-0000-0000-000000000000";

        long postCountBefore = postService.count();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + unknownApiKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // ServiceException("401-1", ...) → GlobalExceptionHandler → HTTP 401 + RsData
        resultActions
                .andExpect(handler().methodName("write"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("존재하지 않는 apiKey 입니다."));

        // 인증에 실패했으므로 글은 만들어지지 않았다.
        assertThat(postService.count()).isEqualTo(postCountBefore);
    }

    @Test
    @DisplayName("글 작성, 더 이상 쿼리스트링 apiKey 로는 인증되지 않는다 (23강)")
    void t14() throws Exception {
        long postCountBefore = postService.count();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .param("apiKey", apiKeyOf("user1")) // 15강 방식: 이제 무시된다.
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // apiKey 파라미터는 무시되고, Authorization 헤더가 없으므로 400-1 (25강부터 RsData)
        resultActions
                .andExpect(status().isBadRequest())
                .andExpect(result -> assertThat(result.getResolvedException())
                        .isInstanceOf(MissingRequestHeaderException.class))
                .andExpect(jsonPath("$.resultCode").value("400-1"));

        assertThat(postService.count()).isEqualTo(postCountBefore);
    }

    @Test
    @DisplayName("글 작성, \"Bearer \" 접두어 없이 apiKey 만 보내도 통과한다 (replace 방식의 한계를 고정)")
    void t15() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", apiKeyOf("user1")) // "Bearer " 없음
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // authorization.replace("Bearer ", "") 는 접두어가 없으면 아무것도 바꾸지 않고 그대로 apiKey 로 쓴다.
        // 강의 계약을 따른 현재 동작. 엄격하게 하려면 startsWith("Bearer ") 확인 후 401 을 주면 된다.
        resultActions
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorName").value("유저1"));
    }

    @Test
    @DisplayName("글 수정")
    void t2() throws Exception {
        int id = 1;
        // 27강: 수정은 작성자 본인만 가능 → 그 글 작성자의 apiKey 로 요청한다.
        Post post = postService.findById(id).get();
        Member actor = post.getAuthor();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/" + id)
                                .header("Authorization", "Bearer " + actorApiKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목 new",
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 수정되었습니다.".formatted(id)));
    }

    // ===== 글 수정 인가 (27강) =====

    @Test
    @DisplayName("글 수정, 작성자가 아니면 403-1 이고 글은 바뀌지 않는다")
    void t16() throws Exception {
        int id = 1; // 1번 글 작성자 = user1 (BaseInitData)

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/" + id)
                                // user2 는 로그인(인증)은 된 회원이지만 1번 글의 작성자가 아니다.
                                .header("Authorization", "Bearer " + apiKeyOf("user2"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목 hacked",
                                            "content": "내용 hacked"
                                        }
                                        """)
                )
                .andDo(print());

        // 인증 성공(401 아님) → 인가 실패 = 403 Forbidden
        resultActions
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("글 수정 권한이 없습니다."));

        // 권한 체크가 수정보다 먼저 → 제목이 그대로다.
        assertThat(postService.findById(id).get().getTitle()).isEqualTo("제목 1");
    }

    @Test
    @DisplayName("글 수정, Authorization 헤더 없음 → 400-1")
    void t17() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목 new",
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        // 수정에도 @RequestHeader 가 붙었으므로 25강 처리기가 똑같이 동작한다.
        resultActions
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"));
    }

    @Test
    @DisplayName("글 삭제")
    void t3() throws Exception {
        int id = 1;
        // 28강: 삭제도 작성자 본인만 → 그 글 작성자의 apiKey 로 요청
        Post post = postService.findById(id).get();
        Member actor = post.getAuthor();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                                .header("Authorization", "Bearer " + actorApiKey)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 삭제되었습니다.".formatted(id)));

        // 실제로 지워졌다.
        assertThat(postService.findById(id)).isEmpty();
    }

    // ===== 글 삭제 인가 (28강) =====

    @Test
    @DisplayName("글 삭제, 작성자가 아니면 403-1 이고 글은 남아 있다")
    void t18() throws Exception {
        int id = 1; // 1번 글 작성자 = user1

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                                .header("Authorization", "Bearer " + apiKeyOf("user2"))
                )
                .andDo(print());

        resultActions
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("글 삭제 권한이 없습니다."));

        assertThat(postService.findById(id)).isPresent();
    }


    @Test
    @DisplayName("글 단건조회")
    void t4() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/" + id)
                )
                .andDo(print());

        Post post = postService.findById(id).get();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(post.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.authorId").value(post.getAuthor().getId()))
                .andExpect(jsonPath("$.authorName").value(post.getAuthor().getName()))
                .andExpect(jsonPath("$.title").value(post.getTitle()))
                .andExpect(jsonPath("$.content").value(post.getContent()));
    }

    @Test
    @DisplayName("글 단건조회, 404")
    void t6() throws Exception {
        int id = Integer.MAX_VALUE;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/" + id)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.resultCode").value("404-1"))
                .andExpect(jsonPath("$.msg").value("해당 데이터가 존재하지 않습니다."));
    }


    @Test
    @DisplayName("글 다건조회")
    void t5() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts")
                )
                .andDo(print());

        List<Post> posts = postService.findAll();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItems"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(posts.size()));

        for (int i = 0; i < posts.size(); i++) {
            Post post = posts.get(i);
            resultActions
                    .andExpect(jsonPath("$[%d].id".formatted(i)).value(post.getId()))
                    .andExpect(jsonPath("$[%d].createDate".formatted(i)).value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].modifyDate".formatted(i)).value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].authorId".formatted(i)).value(post.getAuthor().getId()))
                    .andExpect(jsonPath("$[%d].authorName".formatted(i)).value(post.getAuthor().getName()))
                    .andExpect(jsonPath("$[%d].title".formatted(i)).value(post.getTitle()))
                    .andExpect(jsonPath("$[%d].content".formatted(i)).value(post.getContent()));
        }
    }
}