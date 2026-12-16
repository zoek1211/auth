package com.back.domain.member.member.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Member 엔티티 단위 테스트 — 스프링 없이 순수 자바로. (93강~)
 */
public class MemberTest {
    @Test
    @DisplayName("isAdmin: system·admin 만 true, 토큰으로 만든 회원 객체도 username 으로 판단 (93강)")
    void t1() {
        assertThat(new Member("system", "1234", "시스템").isAdmin()).isTrue();
        assertThat(new Member("admin", "1234", "관리자").isAdmin()).isTrue();
        assertThat(new Member("user1", "1234", "유저1").isAdmin()).isFalse();

        // 84강: DB 를 거치지 않은 회원 객체도 username 은 있으므로 관리자 여부를 알 수 있다
        assertThat(new Member(2, "admin", "관리자").isAdmin()).isTrue();
        assertThat(new Member(3, "user1", "유저1").isAdmin()).isFalse();
    }

    @Test
    @DisplayName("getAuthorities: 관리자면 ROLE_ADMIN 하나, 아니면 빈 목록 — 필터·UserDetailsService 가 함께 쓰는 규칙 (130-2)")
    void t2() {
        assertThat(new Member(2, "admin", "관리자").getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        assertThat(new Member(3, "user1", "유저1").getAuthorities()).isEmpty();
    }
}
