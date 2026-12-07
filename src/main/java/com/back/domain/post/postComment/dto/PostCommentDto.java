package com.back.domain.post.postComment.dto;

import com.back.domain.post.postComment.entity.PostComment;

import java.time.LocalDateTime;

/**
 * 댓글 응답 DTO.
 *
 * <p>최소공개원칙(8강): 작성자는 {@code authorId}/{@code authorName}, 소속 글은 {@code postId} 만 노출한다.
 * Post 엔티티를 통째로 넣으면 "댓글 → 글 → 글 작성자 → ..." 처럼 응답이 끝없이 커질 수 있다.
 */
public record PostCommentDto(
        int id,
        LocalDateTime createDate,
        LocalDateTime modifyDate,
        int authorId,
        String authorName,
        int postId,
        String content
) {
    public PostCommentDto(PostComment postComment) {
        this(
                postComment.getId(),
                postComment.getCreateDate(),
                postComment.getModifyDate(),
                postComment.getAuthor().getId(),
                postComment.getAuthor().getName(),
                postComment.getPost().getId(),
                postComment.getContent()
        );
    }
}
