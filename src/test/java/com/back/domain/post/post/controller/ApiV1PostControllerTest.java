package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import org.hamcrest.Matchers;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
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
    @Autowired
    private EntityManager em; // 057: 영속성 컨텍스트를 비우고 DB 에서 다시 읽어 보려고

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
    @DisplayName("글 작성, 인증 정보 없음 → 401-1 로그인 후 이용해주세요. (37강, 33강에는 \"Authorization 헤더가 존재하지 않습니다.\")")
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

        // 계약의 변화
        // - 23~24강: @RequestHeader 필수 헤더 누락 → MissingRequestHeaderException → 스프링 기본 400 (RsData 아님)
        // - 25~30강: GlobalExceptionHandler 가 400-1 "Authorization-NotBlank-..." 로 변환
        // - 33강~ : @RequestHeader 를 쓰지 않고 Rq 가 직접 헤더를 읽는다 → 없으면 401-1
        //           (헤더가 없다 = 누군지 모른다 → 400 보다 401 이 의미에 맞다)
        // - 37강~ : 메시지를 사용자 관점으로. 51강부터는 헤더뿐 아니라 쿠키로도 인증하므로 "헤더"를 말하지 않는다.
        // - 120강~: 같은 401-1 을 이제 시큐리티의 AuthenticationEntryPoint 가 컨트롤러 앞에서 낸다 (응답 모양은 그대로)
        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));
    }

    @Test
    @DisplayName("글 작성, 짧은 apiKey → 401-3 (33강, 30강까지는 @Size 로 400-1)")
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

        // 33강: 헤더 파라미터와 함께 @Size 검증도 사라졌다. "short-key" 는 그냥 "없는 apiKey" 로 취급된다.
        resultActions
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));
    }

    @Test
    @DisplayName("글 작성, 존재하지 않는 apiKey → 401-3 (33강)")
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

        // 33~111강: Rq.getActor() 의 ServiceException("401-3", ...) → GlobalExceptionHandler → HTTP 401 + RsData
        // 112강~: 같은 판단을 CustomAuthenticationFilter 가 먼저 하고 직접 401 JSON 을 쓴다 (resultCode·msg 는 그대로)
        // (30강까지는 401-1 "존재하지 않는 apiKey 입니다.")
        resultActions
                // 112강: 필터가 먼저 401-3 으로 응답한다 → 컨트롤러(write)까지 가지 않아 처리한 핸들러가 없다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));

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

        // apiKey 파라미터는 무시되고, Authorization 헤더가 없으므로 401-1 (33강, 25~30강에는 400-1)
        resultActions
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요.")); // 37강

        assertThat(postService.count()).isEqualTo(postCountBefore);
    }

    @Test
    @DisplayName("글 작성, \"Bearer \" 접두어 없이 apiKey 만 보내면 401-2 (33강에서 replace 의 한계 해결)")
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

        // 23~30강: authorization.replace("Bearer ", "") 는 접두어가 없으면 그대로 apiKey 로 써서 201 이었다.
        // 33강: Rq 가 startsWith("Bearer ") 로 형식을 확인한다 → 401-2
        resultActions
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(jsonPath("$.msg").value("Authorization 헤더가 Bearer 형식이 아닙니다."));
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
    @DisplayName("글 수정, without permission → 403-1 {id}번 글 수정 권한이 없습니다. 글은 바뀌지 않는다 (38강)")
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
                .andExpect(jsonPath("$.msg").value("%d번 글 수정 권한이 없습니다.".formatted(id))); // 38강: 글 번호 포함

        // 권한 체크가 수정보다 먼저 → 제목이 그대로다.
        assertThat(postService.findById(id).get().getTitle()).isEqualTo("제목 1");
    }

    @Test
    @DisplayName("글 수정, 인증 정보 없음 → 401-1 (33강)")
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

        // 27~30강: @RequestHeader 누락 → 400-1 / 33강: 수정도 rq.getActor() → 401-1 (6곳이 같은 규칙)
        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요.")); // 37강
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
    @DisplayName("글 삭제, without permission → 403-2 {id}번 글 삭제 권한이 없습니다. 글은 남아 있다 (36·38강)")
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
                // 36강: 수정(403-1)과 삭제(403-2)를 resultCode 뒷자리로 구분
                .andExpect(jsonPath("$.resultCode").value("403-2"))
                .andExpect(jsonPath("$.msg").value("%d번 글 삭제 권한이 없습니다.".formatted(id))); // 38강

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

    // ===== 인증·인가 테스트 보강 (37~38강: 권한 체크는 사람이 짜므로 꼼꼼하게) =====
    //
    //          | 401-1 인증 없음 | 401-2 형식 | 401-3 없는 키 | 403 남의 글
    //  글 작성  | t11            | t15        | t12, t13     | -
    //  글 수정  | t17            | (Rq 공통)   | t20          | t16
    //  글 삭제  | t19            | (Rq 공통)   | t21          | t18
    //
    // 401-2 는 Rq.getActor() 한 곳에서 판단하므로 작성에서 한 번 확인하면 충분하다.
    // 반대로 "컨트롤러가 rq.getActor() 를 부르는가"는 요청마다 다르므로 401-1/401-3 은 요청마다 확인한다.

    @Test
    @DisplayName("글 삭제, 인증 정보 없음 → 401-1, 글은 남아 있다")
    void t19() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                )
                .andDo(print());

        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));

        assertThat(postService.findById(id)).isPresent();
    }

    @Test
    @DisplayName("글 수정, 존재하지 않는 apiKey → 401-3, 글은 바뀌지 않는다")
    void t20() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/" + id)
                                .header("Authorization", "Bearer wrong-api-key") // 강사 038 의 값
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
                // 112강: 필터가 먼저 401-3 으로 응답한다 → 컨트롤러(modify)까지 가지 않아 처리한 핸들러가 없다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));

        assertThat(postService.findById(id).get().getTitle()).isEqualTo("제목 1");
    }

    @Test
    @DisplayName("글 삭제, 존재하지 않는 apiKey → 401-3, 글은 남아 있다")
    void t21() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                                .header("Authorization", "Bearer wrong-api-key")
                )
                .andDo(print());

        resultActions
                // 112강: 필터가 먼저 401-3 으로 응답한다 → 컨트롤러(delete)까지 가지 않아 처리한 핸들러가 없다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));

        assertThat(postService.findById(id)).isPresent();
    }

    // ===== 쿠키 인증 (51강) =====

    @Test
    @DisplayName("글 작성, 헤더 없이 apiKey 쿠키만으로 → 201-1, 작성자 = 쿠키의 주인 (51강)")
    void t22() throws Exception {
        Member actor = memberService.findByUsername("user2").get();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .cookie(new Cookie("apiKey", actor.getApiKey()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // 컨트롤러는 그대로 rq.getActor() 한 줄. 인증 수단이 늘어도 Rq 만 바뀌었다. (33강의 약속)
        resultActions
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.data.authorId").value(actor.getId()))
                .andExpect(jsonPath("$.data.authorName").value(actor.getName()));
    }

    // ===== 81강: accessToken 이 유효하면 apiKey 가 틀려도 요청은 성공한다 =====

    @Test
    @DisplayName("글 작성, 헤더 Bearer {틀린 apiKey} {유효한 accessToken} → 201-1, 작성자 = 토큰의 주인 (81강)")
    void t23() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        // 로그인 응답과 똑같은 방법으로 만든 진짜 토큰 (74강)
        String actorAccessToken = memberService.genAccessToken(actor);

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                // apiKey 자리는 아무 값. 토큰이 "우리가 발급한 user1" 을 이미 증명하므로 apiKey 는 DB 로 확인하지 않는다
                                .header("Authorization", "Bearer wrong-api-key " + actorAccessToken)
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
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.data.authorId").value(actor.getId()))
                // 057: 토큰으로 만든 회원에 이름이 없어 null → 058(85강): findById 로 채움
                // → 059(86강): 토큰에 name 이 있어 rq.getActor() 만으로 채워진다 (SQL 없이)
                .andExpect(jsonPath("$.data.authorName").value(actor.getName()));

        // DB 에 반영(flush)하고 1차 캐시를 비운(clear) 뒤 다시 읽어도 author_id 로 같은 작성자
        em.flush();
        em.clear();
        assertThat(postService.findLatest().get().getAuthor().getName()).isEqualTo(actor.getName());
    }

    @Test
    @DisplayName("글 작성, 쿠키 apiKey=틀림 + accessToken=유효 → 201-1 (81강, 브라우저 흐름)")
    void t24() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorAccessToken = memberService.genAccessToken(actor);

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .cookie(
                                        new Cookie("apiKey", "wrong-api-key"),
                                        new Cookie("accessToken", actorAccessToken)
                                )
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
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorId").value(actor.getId()))
                .andExpect(jsonPath("$.data.authorName").value(actor.getName())); // 086강: 토큰의 name (t23 참고)
    }
}
