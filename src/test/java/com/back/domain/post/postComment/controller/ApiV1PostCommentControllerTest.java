package com.back.domain.post.postComment.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.domain.post.postComment.entity.PostComment;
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
public class ApiV1PostCommentControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PostService postService;
    @Autowired
    private MemberService memberService;

    // 테스트용: 샘플 회원의 apiKey (실행할 때마다 새 UUID 라 하드코딩할 수 없다)
    private String apiKeyOf(String username) {
        return memberService.findByUsername(username).get().getApiKey();
    }

    @Test
    @DisplayName("댓글 단건조회")
    void t1() throws Exception {
        int postId = 1;
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                )
                .andDo(print());

        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostCommentController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(postComment.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(postComment.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(postComment.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.authorId").value(postComment.getAuthor().getId()))
                .andExpect(jsonPath("$.authorName").value(postComment.getAuthor().getName()))
                .andExpect(jsonPath("$.postId").value(postComment.getPost().getId()))
                .andExpect(jsonPath("$.content").value(postComment.getContent()));
    }

    @Test
    @DisplayName("댓글 다건조회")
    void t2() throws Exception {
        int postId = 1;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/%d/comments".formatted(postId))
                )
                .andDo(print());

        Post post = postService.findById(postId).get();
        List<PostComment> comments = post.getComments();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostCommentController.class))
                .andExpect(handler().methodName("getItems"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(comments.size()));

        for (int i = 0; i < comments.size(); i++) {
            PostComment postComment = comments.get(i);

            resultActions
                    .andExpect(jsonPath("$[%d].id".formatted(i)).value(postComment.getId()))
                    .andExpect(jsonPath("$[%d].createDate".formatted(i)).value(Matchers.startsWith(postComment.getCreateDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].modifyDate".formatted(i)).value(Matchers.startsWith(postComment.getModifyDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].authorId".formatted(i)).value(postComment.getAuthor().getId()))
                    .andExpect(jsonPath("$[%d].authorName".formatted(i)).value(postComment.getAuthor().getName()))
                    .andExpect(jsonPath("$[%d].postId".formatted(i)).value(postComment.getPost().getId()))
                    .andExpect(jsonPath("$[%d].content".formatted(i)).value(postComment.getContent()));
        }
    }

    @Test
    @DisplayName("댓글 삭제")
    void t3() throws Exception {
        int postId = 1;
        int id = 1;
        // 30강: 삭제는 댓글 작성자 본인만 → 그 댓글 작성자의 apiKey 로 요청
        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();
        Member actor = postComment.getAuthor();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .header("Authorization", "Bearer " + actorApiKey)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostCommentController.class))
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 댓글이 삭제되었습니다.".formatted(id)));
    }

    @Test
    @DisplayName("댓글 수정")
    void t4() throws Exception {
        int postId = 1;
        int id = 1;
        // 30강: 수정도 댓글 작성자 본인만
        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();
        Member actor = postComment.getAuthor();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .header("Authorization", "Bearer " + actorApiKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostCommentController.class))
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 댓글이 수정되었습니다.".formatted(id)));
    }

    @Test
    @DisplayName("댓글 작성")
    void t5() throws Exception {
        int postId = 1;
        // 29강: 헤더 apiKey 의 주인이 작성자가 된다.
        Member actor = memberService.findByUsername("user1").get();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts/%d/comments".formatted(postId))
                                .header("Authorization", "Bearer " + actorApiKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        Post post = postService.findById(postId).get();
        PostComment postComment = post.getComments().getLast();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostCommentController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%d번 댓글이 작성되었습니다.".formatted(postComment.getId())))
                .andExpect(jsonPath("$.data.id").value(postComment.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(postComment.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(postComment.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.authorId").value(postComment.getAuthor().getId()))
                .andExpect(jsonPath("$.data.authorName").value(postComment.getAuthor().getName()))
                .andExpect(jsonPath("$.data.postId").value(postComment.getPost().getId()))
                .andExpect(jsonPath("$.data.content").value("내용"));
    }

    // ===== 댓글 작성 인증 (29강) =====

    @Test
    @DisplayName("댓글 작성, 작성자 = apiKey 의 주인 (더 이상 user1 고정 아님)")
    void t6() throws Exception {
        int postId = 1;

        // user1 이 아닌 회원으로 보내야 "고정값이 아니라 요청자"임을 확인할 수 있다.
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts/%d/comments".formatted(postId))
                                .header("Authorization", "Bearer " + apiKeyOf("user3"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "유저3의 댓글"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorName").value("유저3"));
    }

    @Test
    @DisplayName("댓글 작성, 존재하지 않는 apiKey → 401-3, 댓글은 생기지 않는다")
    void t7() throws Exception {
        int postId = 1;
        int commentCountBefore = postService.findById(postId).get().getComments().size();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts/%d/comments".formatted(postId))
                                .header("Authorization", "Bearer 00000000-0000-0000-0000-000000000000")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                // 112강: 필터가 먼저 401-3 으로 응답한다 → 컨트롤러(write)까지 가지 않아 처리한 핸들러가 없다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                // 29~30강: 401-1 "존재하지 않는 apiKey 입니다." → 33강: Rq 의 401-3 → 112강: 필터의 401-3
                .andExpect(jsonPath("$.resultCode").value("401-3"));

        assertThat(postService.findById(postId).get().getComments()).hasSize(commentCountBefore);
    }

    @Test
    @DisplayName("댓글 작성, \"Bearer \" 가 아닌 Authorization → 401-2 (33강, 29~30강에는 @Size 로 400-1)")
    void t8() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts/1/comments")
                                .header("Authorization", "Basic dXNlcjE6MTIzNA==") // Bearer 가 아닌 다른 인증 방식
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // 29~30강(023~024): @Validated + @Size 로 형식 오류 400-1 이었다.
        // 33강: 헤더 파라미터가 사라지고 Rq 가 "Bearer " 접두어를 확인 → 401-2
        resultActions
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"));
    }

    // ===== 댓글 수정·삭제 인가 (30강) =====

    @Test
    @DisplayName("댓글 수정, without permission → 403-1 {id}번 댓글 수정 권한이 없습니다. 내용은 그대로 (39강)")
    void t9() throws Exception {
        int postId = 1;
        int id = 3; // 댓글 1-3 의 작성자 = user2 (BaseInitData)

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                // user1 은 1번 "글"의 작성자지만, 3번 "댓글"의 작성자는 아니다.
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용 hacked"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("%d번 댓글 수정 권한이 없습니다.".formatted(id))); // 39강: 댓글 번호

        PostComment postComment = postService.findById(postId).get().findCommentById(id).get();
        assertThat(postComment.getContent()).isEqualTo("댓글 1-3");
    }

    @Test
    @DisplayName("댓글 삭제, without permission → 403-2 {id}번 댓글 삭제 권한이 없습니다. 글 작성자여도 (36·39강)")
    void t10() throws Exception {
        int postId = 1;
        int id = 3; // 작성자 user2

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .header("Authorization", "Bearer " + apiKeyOf("user1")) // 글 작성자
                )
                .andDo(print());

        resultActions
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-2")) // 36강
                .andExpect(jsonPath("$.msg").value("%d번 댓글 삭제 권한이 없습니다.".formatted(id))); // 39강

        assertThat(postService.findById(postId).get().findCommentById(id)).isPresent();
    }

    // ===== 인증·인가 테스트 보강 (37·39강) =====
    //
    //            | 401-1 인증 없음 | 401-2 형식 | 401-3 없는 키 | 403 남의 댓글
    //  댓글 작성  | t11            | t8         | t7           | -
    //  댓글 수정  | t12            | (Rq 공통)   | t14          | t9
    //  댓글 삭제  | t13            | (Rq 공통)   | t15          | t10

    @Test
    @DisplayName("댓글 작성, 인증 정보 없음 → 401-1, 댓글은 생기지 않는다")
    void t11() throws Exception {
        int postId = 1;
        int commentCountBefore = postService.findById(postId).get().getComments().size();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts/%d/comments".formatted(postId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));

        assertThat(postService.findById(postId).get().getComments()).hasSize(commentCountBefore);
    }

    @Test
    @DisplayName("댓글 수정, 인증 정보 없음 → 401-1, 내용은 그대로")
    void t12() throws Exception {
        int postId = 1;
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));

        PostComment postComment = postService.findById(postId).get().findCommentById(id).get();
        assertThat(postComment.getContent()).isEqualTo("댓글 1-1");
    }

    @Test
    @DisplayName("댓글 삭제, 인증 정보 없음 → 401-1, 댓글은 남아 있다")
    void t13() throws Exception {
        int postId = 1;
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                )
                .andDo(print());

        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));

        assertThat(postService.findById(postId).get().findCommentById(id)).isPresent();
    }

    @Test
    @DisplayName("댓글 수정, 존재하지 않는 apiKey → 401-3, 내용은 그대로")
    void t14() throws Exception {
        int postId = 1;
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .header("Authorization", "Bearer wrong-api-key")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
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

        PostComment postComment = postService.findById(postId).get().findCommentById(id).get();
        assertThat(postComment.getContent()).isEqualTo("댓글 1-1");
    }

    @Test
    @DisplayName("댓글 삭제, 존재하지 않는 apiKey → 401-3, 댓글은 남아 있다")
    void t15() throws Exception {
        int postId = 1;
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/%d/comments/%d".formatted(postId, id))
                                .header("Authorization", "Bearer wrong-api-key")
                )
                .andDo(print());

        resultActions
                // 112강: 필터가 먼저 401-3 으로 응답한다 → 컨트롤러(delete)까지 가지 않아 처리한 핸들러가 없다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));

        assertThat(postService.findById(postId).get().findCommentById(id)).isPresent();
    }
}
