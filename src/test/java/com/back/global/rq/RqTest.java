package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.security.SecurityUser;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Rq} 의 스코프와 {@code getActor()} 가 회원을 어디서 가져오는지 확인하는 테스트.
 *
 * <p>계약의 변화 — 같은 이름의 테스트가 네 번 바뀌었다.
 * <ul>
 *   <li>V2(025, 31~32강): {@code @RequestScope} 프록시 → 요청마다 다른 실제 Rq</li>
 *   <li>V3(029, 35강): 싱글톤. 프록시는 Rq 가 아니라 Rq 안의 {@code req} 쪽에. getActor() 가 그 순간의 요청 헤더를 읽어 인증</li>
 *   <li>V6(085, 122강): 다시 {@code @RequestScope}. 필터가 인증한 회원을 Rq 의 {@code actor} 필드에 보관</li>
 *   <li><b>V7(091, 123강)</b>: 다시 싱글톤. {@code actor} 필드 대신 {@link SecurityContextHolder} 의 {@link SecurityUser} 로부터 복원.
 *       인증 규칙 테스트(401-2, 토큰 우선 등)는 여전히 {@code CustomAuthenticationFilterTest}.</li>
 * </ul>
 *
 * <p>필터를 거치지 않고 "인증된 상태" 를 만들려고 {@link SecurityContextHolder} 에 인증 정보를 직접 넣는다.
 * (필터도 결국 같은 곳에 같은 모양으로 넣는다 — 114~115강)
 */
@ActiveProfiles("test")
@SpringBootTest
public class RqTest {
    @Autowired
    private Rq rq;
    @Autowired
    private ApplicationContext context;

    @AfterEach
    void clear() {
        // 다음 테스트에 "요청 중"·"인증됨" 상태가 남지 않게 정리 (스레드에 붙어 있는 값들이라 직접 지워야 한다)
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    /** 필터가 인증에 성공했을 때 SecurityContext 에 넣는 것과 같은 모양의 인증 정보를 넣는다 (114·115강) */
    private void authenticateAs(int id, String username, String name) {
        SecurityUser user = new SecurityUser(id, username, name, List.of());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, user.getPassword(), user.getAuthorities())
        );
    }

    @Test
    @DisplayName("rq 는 다시 프록시가 아닌 진짜 Rq 한 개(싱글톤)이고, 요청별 값을 담는 필드가 없다 (123강, 35강과 같은 조건)")
    void t1() {
        // V6(122강)에서는 isTrue 였다 (스코프 프록시)
        assertThat(AopUtils.isAopProxy(rq)).isFalse();
        assertThat(context.getBean(Rq.class)).isSameAs(rq);
        // 122강의 actor(Member) 필드가 사라졌다. 남은 필드는 "현재 요청" 프록시인 req·resp 뿐
        assertThat(Arrays.stream(Rq.class.getDeclaredFields()).map(Field::getName))
                .containsExactlyInAnyOrder("req", "resp");
    }

    @Test
    @DisplayName("getActor() 는 SecurityContext 의 SecurityUser 로부터 회원(id·username·name)을 복원한다 — DB 조회 없음 (123강)")
    void t2() {
        // DB 에 없는 회원 → DB 에서 찾았다면 나올 수 없는 결과
        authenticateAs(999999, "ghost", "유령");

        Member actor = rq.getActor();

        assertThat(actor.getId()).isEqualTo(999999);
        assertThat(actor.getUsername()).isEqualTo("ghost");
        assertThat(actor.getName()).isEqualTo("유령");
        // 신분증 사본: SecurityUser 에 없는 값은 비어 있다
        assertThat(actor.getApiKey()).isNull();
        assertThat(actor.getCreateDate()).isNull();
    }

    @Test
    @DisplayName("비로그인 요청의 익명 인증(principal = \"anonymousUser\")이면 null — SecurityUser 인지 확인하는 이유 (123강)")
    void t3() {
        // 시큐리티의 AnonymousAuthenticationFilter 가 비로그인 요청에 넣는 것과 같은 인증
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")))
        );

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull(); // 인증 객체는 있다
        assertThat(rq.getActor()).isNull(); // 하지만 우리 회원은 아니다
    }

    @Test
    @DisplayName("인증 정보가 아예 없으면 null. 요청 밖에서 불러도 예외가 아니다 — 이제 요청 스코프에 기대지 않는다 (123강)")
    void t4() {
        // @SpringBootTest 가 미리 넣어 준 가짜 요청을 지워 "요청 밖" 을 만든다
        RequestContextHolder.resetRequestAttributes();

        // V6(122강)에서는 ScopeNotActiveException 이었다 (요청 스코프 Rq 를 만들 수 없음)
        assertThat(rq.getActor()).isNull();
    }

    @Test
    @DisplayName("SecurityContext 는 스레드(= 요청)마다 따로 — 이 스레드의 회원이 다른 스레드에서 보이지 않는다 (124강)")
    void t5() throws Exception {
        authenticateAs(1, "user1", "유저1");

        // 서버는 요청마다 다른 스레드가 처리한다. 다른 스레드 = 다른 요청이라고 보고 같은 싱글톤 rq 로 물어본다
        Member seenInOtherThread = CompletableFuture.supplyAsync(rq::getActor).get();

        assertThat(seenInOtherThread).isNull();
        assertThat(rq.getActor().getUsername()).isEqualTo("user1"); // 이 스레드에서는 그대로
    }

    // ===== 52강: getHeader / getCookieValue (필터가 인증 정보를 읽을 때 쓴다) =====

    @Test
    @DisplayName("쿠키가 하나도 없는 요청 (getCookies() == null) → NPE 없이 기본값 (52강)")
    void t6() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        // 쿠키를 하나도 안 넣은 요청: 서블릿 API 는 빈 배열이 아니라 null 을 준다. 이걸 못 다루면 NPE → 500
        assertThat(request.getCookies()).isNull();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(rq.getCookieValue("apiKey", "")).isEmpty();
        assertThat(rq.getHeader("Authorization", "")).isEmpty();
    }

    @Test
    @DisplayName("다른 이름의 쿠키만 있거나 빈 값이면 기본값, 같은 이름이 여러 개면 첫 번째 (52강)")
    void t7() {
        MockHttpServletRequest onlyOther = new MockHttpServletRequest();
        onlyOther.setCookies(new Cookie("JSESSIONID", "abc"), new Cookie("apiKey", " "));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(onlyOther));
        assertThat(rq.getCookieValue("apiKey", "없음")).isEqualTo("없음");

        MockHttpServletRequest duplicated = new MockHttpServletRequest();
        duplicated.setCookies(new Cookie("apiKey", "first"), new Cookie("apiKey", "second"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(duplicated));
        assertThat(rq.getCookieValue("apiKey", "")).isEqualTo("first");
    }

    // ===== 59강: setCookie 의 빈 값 = 삭제, 131강: 쿠키 속성 =====
    @Test
    @DisplayName("setCookie(값) 은 1년짜리 쿠키, setCookie(null/\"\") 와 deleteCookie 는 지금 만료 — 모두 Path=/, Domain=localhost, Secure, HttpOnly, SameSite=Strict (59·131강)")
    void t8() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        // Rq 의 resp 프록시는 RequestContextHolder 의 ServletRequestAttributes 에서 응답 객체를 꺼낸다 → 요청과 응답을 함께 넣는다
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest(), response));

        rq.setCookie("a", "value");
        rq.setCookie("b", null);
        rq.setCookie("c", "");
        rq.deleteCookie("d");

        Cookie a = response.getCookie("a");
        assertThat(a.getValue()).isEqualTo("value");
        // 131강: 1년(초). 100 까지는 -1 = Max-Age 를 안 줌 = 세션 쿠키 (브라우저를 닫으면 사라짐)
        assertThat(a.getMaxAge()).isEqualTo(60 * 60 * 24 * 365);

        for (String name : new String[]{"a", "b", "c", "d"}) {
            Cookie cookie = response.getCookie(name);
            assertThat(cookie.getPath()).isEqualTo("/");
            assertThat(cookie.getDomain()).isEqualTo("localhost");        // 131강
            assertThat(cookie.getSecure()).isTrue();                        // 131강
            assertThat(cookie.isHttpOnly()).isTrue();
            assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict"); // 131강
        }

        for (String name : new String[]{"b", "c", "d"}) {
            Cookie deleted = response.getCookie(name);
            assertThat(deleted.getValue()).isEmpty();
            assertThat(deleted.getMaxAge()).isEqualTo(0);
            // 삭제 쿠키도 생성 쿠키와 이름·Path·Domain 이 같아야 브라우저가 "같은 쿠키"로 보고 지운다
        }
    }

    @Test
    @DisplayName("Rq 는 더 이상 MemberService 에 의존하지 않는다 — 인증은 필터의 일 (122강)")
    void t9() {
        assertThat(Arrays.stream(Rq.class.getDeclaredFields()).map(java.lang.reflect.Field::getType))
                .doesNotContain(MemberService.class);
    }
}
