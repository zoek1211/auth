package com.back.domain.post.post.entity;

import com.back.domain.member.member.entity.Member;
import com.back.global.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Post} 의 권한 체크 단위 테스트. (36강, 강의에는 없음)
 *
 * <p>권한 체크를 엔티티로 옮기면 좋은 점: 스프링·DB·MockMvc 없이 {@code new} 만으로 규칙을 테스트할 수 있다.
 * (@SpringBootTest 가 아니라 순수 JUnit → 수 ms 만에 끝난다)
 */
public class PostTest {
    /** DB 없이 만든 회원. id 는 원래 JPA 가 채우므로 테스트에서는 리플렉션으로 넣는다. (BaseEntity.id 에 setter 없음) */
    private static Member memberOf(int id, String username) {
        Member member = new Member(username, "1234", username);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    private final Member author = memberOf(1, "user1");
    private final Member other = memberOf(2, "user2");
    private final Post post = new Post(author, "제목", "내용");

    @Test
    @DisplayName("작성자는 수정·삭제할 수 있다 (예외 없음)")
    void t1() {
        assertThatCode(() -> post.checkActorCanModify(author)).doesNotThrowAnyException();
        assertThatCode(() -> post.checkActorCanDelete(author)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("작성자가 아니면 수정 403-1, 삭제 403-2")
    void t2() {
        assertThatThrownBy(() -> post.checkActorCanModify(other))
                .isInstanceOf(ServiceException.class)
                .hasMessageStartingWith("403-1");

        assertThatThrownBy(() -> post.checkActorCanDelete(other))
                .isInstanceOf(ServiceException.class)
                .hasMessageStartingWith("403-2");
    }

    @Test
    @DisplayName("객체가 달라도 id 가 같으면 같은 회원으로 본다 (LAZY 프록시 대비, 27강)")
    void t3() {
        // 같은 회원을 다른 경로로 읽으면 다른 객체(예: Hibernate 프록시)일 수 있다.
        Member sameAuthorAnotherInstance = memberOf(1, "user1");

        assertThatCode(() -> post.checkActorCanModify(sameAuthorAnotherInstance)).doesNotThrowAnyException();
    }
}
