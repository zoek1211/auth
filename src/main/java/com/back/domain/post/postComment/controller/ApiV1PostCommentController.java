package com.back.domain.post.postComment.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.domain.post.postComment.dto.PostCommentDto;
import com.back.domain.post.postComment.entity.PostComment;
import com.back.global.exception.ServiceException;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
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
 */
@RestController
// 헤더 파라미터에 붙인 @NotBlank/@Size 를 실제로 동작시키려면 필요하다. (글 컨트롤러와 같은 이유, 9강)
// 강사 코드(029)에는 없어서 그쪽에서는 헤더 형식 검증이 동작하지 않는다.
@Validated
@RequestMapping("/api/v1/posts/{postId}/comments")
@RequiredArgsConstructor
@Tag(name = "ApiV1PostCommentController", description = "API 댓글 컨트롤러")
public class ApiV1PostCommentController {
    private final PostService postService;
    private final MemberService memberService;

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
            @PathVariable int id,
            // 글 수정·삭제(27·28강)와 같은 패턴: 인증 → 인가 (30강)
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // ① 인증 → 401 (다섯 번째 복붙)
        String apiKey = authorization.replace("Bearer ", "");
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        // ② 인가 → 403. 비교 대상은 "글" 작성자가 아니라 "댓글" 작성자다.
        // (내 글에 달린 남의 댓글이라도 지울 수 없다 — 이 강의의 규칙)
        // PostComment.author 도 LAZY → 프록시일 수 있으므로 id 로 비교 (27강)
        if (actor.getId() != postComment.getAuthor().getId())
            throw new ServiceException("403-1", "댓글 삭제 권한이 없습니다.");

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
            @RequestBody @Valid PostCommentModifyReqBody reqBody,
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // ① 인증 → 401 (여섯 번째 복붙 — 이제 글·댓글의 작성/수정/삭제 6곳 모두 같은 코드)
        String apiKey = authorization.replace("Bearer ", "");
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

        Post post = postService.findById(postId).get();
        PostComment postComment = post.findCommentById(id).get();

        // ② 인가 → 403. 댓글 작성자 본인만 수정 가능 (30강)
        if (actor.getId() != postComment.getAuthor().getId())
            throw new ServiceException("403-1", "댓글 수정 권한이 없습니다.");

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
            @Valid @RequestBody PostCommentWriteReqBody reqBody,
            // 글 작성(23강)과 같은 방식 (29강)
            @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
    ) {
        // 5강부터 이어진 임시 코드("작성자는 무조건 user1")를 드디어 없앤다. (29강)
        // 이제 헤더의 apiKey 주인이 댓글 작성자다. 인증 실패 → 401-1
        // (네 번째 복붙 → 33강에서 Rq 로 모은다)
        String apiKey = authorization.replace("Bearer ", "");
        Member actor = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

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