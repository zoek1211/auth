package com.back.domain.post.post.entity;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.postComment.entity.PostComment;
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
}