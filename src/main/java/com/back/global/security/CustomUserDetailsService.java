package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * username 으로 우리 회원을 찾아 시큐리티의 {@link UserDetails}({@link SecurityUser})로 돌려준다. (130-2)
 *
 * <p><b>REST API 의 요청 인증에는 쓰이지 않는다.</b> 실제 요청의 신원 확인은 {@link CustomAuthenticationFilter} 가 apiKey·JWT 로 한다.
 * 이 빈이 필요한 곳은 테스트의 {@code @WithUserDetails("user1")} 이다 — 시큐리티 테스트가 "user1 로 인증된 상태" 를 만들 때
 * {@code UserDetailsService} 빈에게 "user1 을 달라" 고 묻는다.
 *
 * <p>원래 역할(폼 로그인, 타임리프 등): 로그인 폼의 아이디로 회원을 찾아 주면, 시큐리티가 돌려받은 객체의 비밀번호와 입력값을 비교한다.
 * 우리 {@link SecurityUser} 의 비밀번호는 {@code ""} 라 그런 용도로는 쓸 수 없다(폼 로그인도 꺼져 있다, 129강).
 *
 * <p>덤: 이 빈이 생기면 스프링 부트가 기본으로 만들던 {@code InMemoryUserDetailsManager}(회원 "user" 하나, 랜덤 비밀번호)가 물러난다.
 * 앱 시작 로그의 "Using generated security password" 경고도 사라진다.
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final MemberService memberService;

    /**
     * @throws UsernameNotFoundException 그런 회원이 없을 때 (시큐리티가 정한 약속 — null 을 돌려주면 안 된다)
     */
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Member member = memberService.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다."));

        // 필터가 만드는 것(CustomAuthenticationFilter.setAuthentication)과 같은 모양 → @WithUserDetails 테스트에서도 rq.getActor() 가 같은 회원을 복원 (123강)
        return new SecurityUser(
                member.getId(),
                member.getUsername(),
                member.getName(),      // 강사 코드는 getNickname() — 이 저장소는 이름 규칙을 getName() 한 곳에 (86강)
                member.getAuthorities()
        );
    }
}
