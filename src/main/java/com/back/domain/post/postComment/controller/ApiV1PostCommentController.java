package com.back.domain.post.postComment.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.domain.post.postComment.dto.PostCommentDto;
import com.back.domain.post.postComment.entity.PostComment;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 댓글 API. 댓글은 항상 어떤 글에 속하므로 URL 에 글 번호({postId})가 들어간다.
 *
 * <p>29강부터 댓글 작성에 인증(작성자 = 요청자)이, 30강부터 수정·삭제에 인가(댓글 작성자 본인만)가 붙는다.
 * 33강부터 인증은 {@link Rq#getActor()} 가 담당한다.
 * 122강부터는 인증을 {@code CustomAuthenticationFilter} 가 하고, {@code rq.getActor()} 는 그 결과를 꺼내기만 한다.
 * 로그인하지 않은 요청은 시큐리티(120강)가 막으므로 작성·수정·삭제에서 actor 는 null 이 아니다.
 */
@RestController
// 파라미터에 직접 붙인 @NotBlank/@Size 를 동작시키려면 필요하다. (글 컨트롤러와 같은 이유, 9강)
// 29~30강(023~024)에는 헤더 파라미터 검증용이었다. 33강에서 헤더 파라미터가 사라져 지금은 대상이 없다.
@Validated
@RequestMapping("/api/v1/posts/{postId}/comments")
@RequiredArgsConstructor
@Tag(name = "ApiV1PostCommentController", description = "API 댓글 컨트롤러")
// 57강: SpringDocConfig 의 bearerAuth 방식을 이 컨트롤러의 모든 API 에 적용 → Swagger UI 의 Authorize 값이 헤더로 나간다
@SecurityRequirement(name = "bearerAuth")
public class ApiV1PostCommentController {
    private final PostService postService;
    // 요청 스코프 빈 → 실제로는 프록시가 주입된다. (31~32강)
    private final Rq rq;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "다건 조회")
    public List<PostCommentDto> getItems(
            @PathVariable int postId
    ) {
        Post post = postService.findById(postId).get();

        return post.getComments()
                .stream()
                .map(PostCommentDto::new)
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "단건 조회")
    public PostCommentDto getItem(
            @PathVariable int postId,
            @PathVariable int id
    ) {
        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        return new PostCommentDto(postComment);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "삭제")
    public RsData<Void> delete(
            @PathVariable int postId,
            @PathVariable int id
    ) {
        // ① 인증 → 401 (30강, 33강에서 Rq 로 모음)
        Member actor = rq.getActor();

        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        // ② 인가 → 403-2. 비교 대상은 "글" 작성자가 아니라 "댓글" 작성자 → 댓글 엔티티가 판단 (36강)
        // (내 글에 달린 남의 댓글이라도 지울 수 없다 — 이 강의의 규칙)
        postComment.checkActorCanDelete(actor);

        postService.deleteComment(post, postComment);

        return new RsData<>(
                "200-1",
                "%d번 댓글이 삭제되었습니다.".formatted(postComment.getId())
        );
    }


    public record PostCommentModifyReqBody(
            @NotBlank
            @Size(min = 2, max = 100)
            String content
    ) {
    }

    @PutMapping("/{id}")
    @Transactional
    @Operation(summary = "수정")
    public RsData<Void> modify(
            @PathVariable int postId,
            @PathVariable int id,
            @RequestBody @Valid PostCommentModifyReqBody reqBody
    ) {
        // ① 인증 → 401 (30강, 33강에서 Rq 로 모음)
        Member actor = rq.getActor();

        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        // ② 인가 → 403-1. 댓글 작성자 본인만 수정 가능 (30강, 36강에서 엔티티로 이동)
        postComment.checkActorCanModify(actor);

        postService.modifyComment(postComment, reqBody.content);

        return new RsData<>(
                "200-1",
                "%d번 댓글이 수정되었습니다.".formatted(postComment.getId())
        );
    }


    public record PostCommentWriteReqBody(
            @NotBlank
            @Size(min = 2, max = 100)
            String content
    ) {
    }

    @PostMapping
    @Transactional
    @Operation(summary = "작성")
    public RsData<PostCommentDto> write(
            @PathVariable int postId,
            @Valid @RequestBody PostCommentWriteReqBody reqBody
    ) {
        // 댓글 작성자 = 요청자 (29강). 5강부터의 "user1 고정" 임시 코드는 이 저장소 023(29강)에서 없어졌다.
        // 헤더 해석·회원 조회·401 은 Rq 가 담당 (33강)
        Member actor = rq.getActor();

        Post post = postService.findById(postId).get();

        PostComment postComment = postService.writeComment(actor, post, reqBody.content);

        postService.flush();

        return new RsData<>(
                "201-1",
                "%d번 댓글이 작성되었습니다.".formatted(postComment.getId()),
                new PostCommentDto(postComment)
        );
    }
}