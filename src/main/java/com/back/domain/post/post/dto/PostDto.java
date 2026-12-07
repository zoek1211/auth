package com.back.domain.post.post.dto;

import com.back.domain.post.post.entity.Post;

import java.time.LocalDateTime;

/**
 * 글 응답 DTO.
 *
 * <p><b>최소공개원칙</b> (8강): 작성자 정보는 Member 엔티티를 통째로 넣지 않고 {@code authorId}, {@code authorName} 만 담는다.
 * 엔티티를 그대로 내보내면 password·apiKey 같은 민감정보나 불필요한 연관 데이터까지 새어나갈 수 있고,
 * 엔티티가 바뀔 때마다 API 응답 스펙도 덩달아 바뀐다.
 */
public record PostDto(
        int id,
        LocalDateTime createDate,
        LocalDateTime modifyDate,
        int authorId,
        String authorName,
        String title,
        String content
) {
    public PostDto(Post post) {
        this(
                post.getId(),
                post.getCreateDate(),
                post.getModifyDate(),
                post.getAuthor().getId(),   // LAZY 프록시도 id(FK 값)는 이미 알고 있다
                post.getAuthor().getName(), // 이름은 실제 회원 데이터가 필요 → 이 시점에 회원 SELECT (트랜잭션 안이어야 함)
                post.getTitle(),
                post.getContent()
        );
    }
}
