package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CustomUserDetailsService} 테스트. (130-2, 강의에 없는 테스트)
 *
 * <p>{@code @WithUserDetails} 가 기대는 바로 그 빈이다. 필터가 만드는 {@link SecurityUser} 와 같은 모양인지 확인한다.
 */
@ActiveProfiles("test")
@SpringBootTest
public class CustomUserDetailsServiceTest {
    // 타입(UserDetailsService)으로 주입받는다: 시큐리티 테스트도 이름을 지정하지 않으면 타입으로 찾는다
    @Autowired
    private UserDetailsService userDetailsService;
    @Autowired
    private MemberService memberService;

    @Test
    @DisplayName("UserDetailsService 빈은 우리 것 하나 — 스프링 부트의 InMemoryUserDetailsManager 는 물러난다 (130-2)")
    void t1() {
        // 097 까지는 부트가 만든 InMemoryUserDetailsManager(회원 "user" 하나)였다 → @WithUserDetails("admin") 이 "user not found"
        assertThat(userDetailsService).isInstanceOf(CustomUserDetailsService.class);
    }

    @Test
    @DisplayName("username 으로 SecurityUser(id·username·name·권한) — 필터가 SecurityContext 에 넣는 것과 같은 모양 (130-2)")
    void t2() {
        Member admin = memberService.findByUsername("admin").get();

        SecurityUser user = (SecurityUser) userDetailsService.loadUserByUsername("admin");

        assertThat(user.getId()).isEqualTo(admin.getId());
        assertThat(user.getUsername()).isEqualTo("admin");
        assertThat(user.getName()).isEqualTo(admin.getName());
        assertThat(user.getPassword()).isEmpty(); // 비밀번호 비교용이 아니다 (116강)
        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");

        assertThat(userDetailsService.loadUserByUsername("user1").getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("없는 회원이면 UsernameNotFoundException — null 을 돌려주지 않는다 (UserDetailsService 의 약속)")
    void t3() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nobody"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("사용자를 찾을 수 없습니다.");
    }
}
