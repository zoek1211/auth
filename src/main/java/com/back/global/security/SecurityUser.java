package com.back.global.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * 시큐리티에게 알려 줄 "인증된 회원" 정보. (115강)
 *
 * <p>시큐리티 기본 {@link User} 에는 username·password·권한만 있다. 우리 회원의 <b>id</b> 와 <b>name</b> 을 담을 곳이 없어서
 * 상속해 두 칸을 더한다. 123강부터 {@code Rq.getActor()} 가 이 두 칸과 username 으로 회원을 복원한다.
 *
 * <p>비밀번호 칸은 항상 {@code ""} 다. 시큐리티가 이 객체로 인증(비밀번호 비교)을 하는 게 아니다 —
 * 신원 확인은 {@link CustomAuthenticationFilter} 가 우리 방식(apiKey·JWT)으로 이미 끝냈고,
 * 이 객체는 그 결과를 시큐리티가 이해하는 모양으로 옮겨 적은 것뿐이다. (116강)
 */
@Getter
public class SecurityUser extends User {
    private final int id;
    private final String name;

    /**
     * @param authorities 이 회원이 가진 권한 (관리자면 {@code ROLE_ADMIN}, 118강)
     */
    public SecurityUser(
            int id,
            String username,
            String name,
            Collection<? extends GrantedAuthority> authorities
    ) {
        // REST API + JWT 방식에서는 이 객체의 비밀번호를 쓸 일이 없다 → 빈 값 (부모 생성자는 null 을 허용하지 않는다)
        super(username, "", authorities);
        this.id = id;
        this.name = name;
    }
}
