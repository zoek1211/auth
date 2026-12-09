package com.back.domain.post.postComment.entity;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.post.entity.Post;
import com.back.global.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link PostComment} 의 권한 체크 단위 테스트. (36강, 강의에는 없음) — 스프링 없이 실행
 */
public class PostCommentTest {
    /** DB 없이 만든 회원. id 는 JPA 대신 리플렉션으로 넣는다. */
    private static Member memberOf(int id, String username) {
        Member member = new Member(username, "1234", username);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    private final Member postAuthor = memberOf(1, "user1");
    private final Member commentAuthor = memberOf(2, "user2");
    private final Post post = new Post(postAuthor, "제목", "내용");
    private final PostComment comment = post.addComment(commentAuthor, "댓글");

    @Test
    @DisplayName("댓글 작성자는 수정·삭제할 수 있다")
    void t1() {
        assertThatCode(() -> comment.checkActorCanModify(commentAuthor)).doesNotThrowAnyException();
        assertThatCode(() -> comment.checkActorCanDelete(commentAuthor)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("글 작성자라도 남의 댓글은 수정 403-1, 삭제 403-2")
    void t2() {
        assertThatThrownBy(() -> comment.checkActorCanModify(postAuthor))
                .isInstanceOf(ServiceException.class)
                .hasMessageStartingWith("403-1");

        assertThatThrownBy(() -> comment.checkActorCanDelete(postAuthor))
                .isInstanceOf(ServiceException.class)
                .hasMessageStartingWith("403-2");
    }
}
