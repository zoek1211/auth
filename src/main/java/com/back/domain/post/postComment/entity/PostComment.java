package com.back.domain.post.postComment.entity;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.post.entity.Post;
import com.back.global.exception.ServiceException;
import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.NoArgsConstructor;

import static jakarta.persistence.FetchType.LAZY;

@Entity
@Getter
@NoArgsConstructor
public class PostComment extends BaseEntity {
    // 댓글 작성자. 글 작성자(Post.author)와 같은 이유로 처음부터 LAZY. (5강)
    @ManyToOne(fetch = LAZY)
    private Member author;
    @ManyToOne(fetch = LAZY)
    private Post post;
    private String content;

    public PostComment(Member author, Post post, String content) {
        this.author = author;
        this.post = post;
        this.content = content;
    }

    public void modify(String content) {
        this.content = content;
    }

    /**
     * actor 가 이 댓글을 수정할 수 있는지 확인한다. 안 되면 403-1. (36강)
     *
     * <p>비교 대상은 "글" 작성자가 아니라 "댓글" 작성자. (내 글에 달린 남의 댓글도 고칠 수 없다)
     *
     * @throws ServiceException 403-1 댓글 작성자가 아님
     */
    public void checkActorCanModify(Member actor) {
        // author 는 LAZY → 프록시일 수 있으므로 id 로 비교 (27강)
        if (author.getId() != actor.getId())
            // 39강: 메시지에 댓글 번호 (글과 같은 규칙, 38강)
            throw new ServiceException("403-1", "%d번 댓글 수정 권한이 없습니다.".formatted(getId()));
    }

    /**
     * actor 가 이 댓글을 삭제할 수 있는지 확인한다. 안 되면 403-2. (36강)
     *
     * @throws ServiceException 403-2 댓글 작성자가 아님
     */
    public void checkActorCanDelete(Member actor) {
        if (author.getId() != actor.getId())
            throw new ServiceException("403-2", "%d번 댓글 삭제 권한이 없습니다.".formatted(getId()));
    }
}
