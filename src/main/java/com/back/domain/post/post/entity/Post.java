package com.back.domain.post.post.entity;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.postComment.entity.PostComment;
import com.back.global.exception.ServiceException;
import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static jakarta.persistence.CascadeType.PERSIST;
import static jakarta.persistence.CascadeType.REMOVE;
import static jakarta.persistence.FetchType.LAZY;

@Entity
@Getter
@NoArgsConstructor
public class Post extends BaseEntity {
    /**
     * 글 작성자. (5강)
     * <ul>
     *   <li>{@code @ManyToOne}: 한 회원(One)이 여러 글(Many)을 쓴다 → post 테이블에 author_id FK 컬럼이 생긴다.</li>
     *   <li>{@code fetch = LAZY}: 글을 조회할 때 작성자는 바로 SELECT 하지 않고, 실제로 author 를 쓸 때 조회한다.
     *       기본값(EAGER)이면 글 목록만 보고 싶어도 회원 조회가 줄줄이 따라와서, 처음부터 LAZY 로 선언한다.</li>
     * </ul>
     */
    @ManyToOne(fetch = LAZY)
    private Member author;
    private String title;
    private String content;

    @OneToMany(mappedBy = "post", cascade = {PERSIST, REMOVE}, orphanRemoval = true)
    private final List<PostComment> comments = new ArrayList<>();

    // 작성자 없는 글은 만들 수 없도록 생성자에서 author 를 필수로 받는다.
    public Post(Member author, String title, String content) {
        this.author = author;
        this.title = title;
        this.content = content;
    }

    public void modify(String title, String content) {
        this.title = title;
        this.content = content;
    }

    // 댓글 작성자는 글 작성자와 다를 수 있으므로 따로 받는다.
    public PostComment addComment(Member author, String content) {
        PostComment postComment = new PostComment(author, this, content);
        comments.add(postComment);

        return postComment;
    }

    public Optional<PostComment> findCommentById(int id) {
        return comments
                .stream()
                .filter(comment -> comment.getId() == id)
                .findFirst();
    }

    public boolean deleteComment(PostComment postComment) {
        if (postComment == null) return false;

        return comments.remove(postComment);
    }

    /**
     * actor 가 이 글을 수정할 수 있는지 확인한다. 안 되면 403-1. (36강)
     *
     * <p>27~33강에서는 컨트롤러가 직접 비교했다. "누가 이 글을 고칠 수 있나"는 글의 규칙이므로 글이 답한다.
     * 컨트롤러는 {@code post.checkActorCanModify(actor)} 한 줄로 "누가 무엇을 하려 한다"만 말한다.
     * (비즈니스 로직을 담을 수 있는 곳 = 서비스, 엔티티 — 36강)
     *
     * @throws ServiceException 403-1 작성자가 아님
     */
    public void checkActorCanModify(Member actor) {
        // author 는 LAZY → Hibernate 프록시일 수 있어 객체 비교 대신 id 비교. (27강)
        // 프록시도 getId() 는 DB 조회 없이 돌려준다. int 끼리라 != 로 비교.
        if (author.getId() != actor.getId())
            // 38강: 메시지에 글 번호 → 여러 글을 다루는 화면/로그에서 어느 글이 거부됐는지 바로 보인다.
            throw new ServiceException("403-1", "%d번 글 수정 권한이 없습니다.".formatted(getId()));
    }

    /**
     * actor 가 이 글을 삭제할 수 있는지 확인한다. 안 되면 403-2. (36강)
     *
     * <p>지금 규칙은 수정과 같지만(작성자 본인만) 메서드를 나눠 둔다.
     * 나중에 "관리자는 삭제만 가능" 같은 규칙이 생기면 여기만 바꾸면 된다.
     * resultCode 뒷자리로 수정(1)과 삭제(2)를 구분한다.
     *
     * @throws ServiceException 403-2 작성자가 아님
     */
    public void checkActorCanDelete(Member actor) {
        if (author.getId() != actor.getId())
            throw new ServiceException("403-2", "%d번 글 삭제 권한이 없습니다.".formatted(getId()));
    }
}