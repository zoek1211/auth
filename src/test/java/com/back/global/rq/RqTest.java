package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Rq} 가 요청마다 따로 존재하는지(요청 스코프) 확인하는 테스트.
 *
 * <p>계약의 변화 — 같은 이름의 테스트가 세 번 바뀌었다.
 * <ul>
 *   <li>V2(025, 31~32강): {@code @RequestScope} 프록시 → 요청마다 다른 실제 Rq</li>
 *   <li>V3(029, 35강): 싱글톤. 프록시는 Rq 가 아니라 Rq 안의 {@code req} 쪽에. getActor() 가 그 순간의 요청 헤더를 읽어 인증</li>
 *   <li><b>V6(085, 122강)</b>: 다시 {@code @RequestScope}. 인증은 필터가 하고 Rq 는 결과({@code actor})를 <b>필드</b>에 보관 →
 *       요청마다 다른 Rq 여야 회원이 섞이지 않는다. 인증 규칙 테스트(401-1, 토큰 우선 등)는 {@code CustomAuthenticationFilterTest} 로.</li>
 * </ul>
 *
 * <p>MockMvc 없이 "요청 중인 상태"를 만들려고 {@link RequestContextHolder} 에 가짜 요청을 직접 넣는다/뺀다.
 * (스프링도 실제 요청을 처리하는 동안 같은 곳에 현재 요청을 넣어 두고, 스코프 프록시는 거기서 현재 요청을 찾는다.)
 */
@ActiveProfiles("test")
@SpringBootTest
public class RqTest {
    @Autowired
    private Rq rq;
    @Autowired
    private ApplicationContext context;
    @Autowired
    private MemberService memberService;

    @AfterEach
    void clearRequest() {
        // 다음 테스트에 "요청 중" 상태가 남지 않게 정리
        RequestContextHolder.resetRequestAttributes();
    }

    /** 새 가짜 요청(요청 객체 + 응답 객체). 아직 현재 요청으로 설정하지 않음 */
    private RequestAttributes newRequest() {
        return new ServletRequestAttributes(new MockHttpServletRequest(), new MockHttpServletResponse());
    }

    /** 현재 요청에 딸린 <b>실제</b> Rq. 스코프 프록시 뒤의 진짜 객체는 "scopedTarget.{빈 이름}" 으로 등록된다 */
    private Rq currentTarget() {
        return (Rq) context.getBean("scopedTarget.rq");
    }

    @Test
    @DisplayName("주입된 rq 는 스코프 프록시다 — 실제 Rq 는 요청마다 따로 (122강, 35강의 반대)")
    void t1() {
        // V3(35강)에서는 isFalse 였다 (진짜 Rq 하나)
        assertThat(AopUtils.isAopProxy(rq)).isTrue();
        // 클래스를 상속해 만든 프록시(CGLIB) — Rq 는 인터페이스가 아니므로 → 이름에 $$SpringCGLIB$$
        assertThat(rq.getClass()).isNotEqualTo(Rq.class);
        assertThat(rq).isInstanceOf(Rq.class);
    }

    @Test
    @DisplayName("요청이 다르면 실제 Rq 도 다르고, 같은 요청 안에서는 같다 (122강)")
    void t2() {
        RequestAttributes request1 = newRequest();
        RequestAttributes request2 = newRequest();

        RequestContextHolder.setRequestAttributes(request1);
        Rq inRequest1 = currentTarget();
        assertThat(currentTarget()).isSameAs(inRequest1); // 같은 요청 → 같은 Rq (필터가 넣고 컨트롤러가 꺼내는 그 Rq)

        RequestContextHolder.setRequestAttributes(request2);
        Rq inRequest2 = currentTarget();

        // V3(35강)에서는 isSameAs 였다 (싱글톤)
        assertThat(inRequest1).isNotSameAs(inRequest2);
    }

    @Test
    @DisplayName("요청 A 에 넣은 actor 는 요청 B 에서 보이지 않는다 → 요청끼리 회원이 섞이지 않는다 (122강)")
    void t3() {
        Member user1 = memberService.findByUsername("user1").get();
        RequestAttributes requestA = newRequest();
        RequestAttributes requestB = newRequest();

        // 서버 스레드가 요청 A, B, A 를 번갈아 맡는 상황. 같은 rq(프록시)로 접근한다
        RequestContextHolder.setRequestAttributes(requestA);
        rq.setActor(user1); // 필터가 A 를 인증

        RequestContextHolder.setRequestAttributes(requestB);
        assertThat(rq.getActor()).isNull(); // B 는 비로그인 요청 — 싱글톤이었다면 user1 이 보였을 것

        RequestContextHolder.setRequestAttributes(requestA);
        assertThat(rq.getActor()).isSameAs(user1);
    }

    @Test
    @DisplayName("요청 밖에서 rq 를 쓰면 예외 (초기 데이터, 스케줄러 등에서는 Rq 를 쓸 수 없다)")
    void t4() {
        // 주의: @SpringBootTest(웹 환경 MOCK)는 테스트 메서드마다 가짜 요청을 미리 넣어 준다.
        // (ServletTestExecutionListener) → 그대로 두면 "요청 중"이라 예외가 안 난다. 직접 지워서 요청 밖을 만든다.
        RequestContextHolder.resetRequestAttributes();

        // V3 에서는 req 프록시가 IllegalStateException("No thread-bound request found").
        // 이제는 Rq 프록시가 연결할 "요청 스코프" 자체가 없다 → ScopeNotActiveException (V2 와 같음)
        assertThatThrownBy(rq::getActor)
                .isInstanceOf(ScopeNotActiveException.class);
    }

    @Test
    @DisplayName("필터가 setActor 를 부르지 않은 요청(비로그인)이면 getActor() 는 null — 401-1 은 이제 Rq 가 아니라 시큐리티가 (120·122강)")
    void t5() {
        RequestContextHolder.setRequestAttributes(newRequest());

        // 33~121강: 인증 정보가 없으면 getActor() 가 ServiceException 401-1 을 던졌다
        assertThat(rq.getActor()).isNull();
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

    // ===== 59강: setCookie 의 빈 값 = 삭제 =====
    @Test
    @DisplayName("setCookie(값) 은 세션 쿠키, setCookie(null/\"\") 와 deleteCookie 는 지금 만료 — 모두 Path=/, HttpOnly (59강)")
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
        assertThat(a.getMaxAge()).isEqualTo(-1); // -1 = Max-Age 를 안 줌 = 세션 쿠키 (브라우저를 닫으면 사라짐)

        for (String name : new String[]{"b", "c", "d"}) {
            Cookie deleted = response.getCookie(name);
            assertThat(deleted.getValue()).isEmpty();
            assertThat(deleted.getMaxAge()).isEqualTo(0);
            // 삭제 쿠키도 생성 쿠키와 같은 Path 여야 브라우저가 "같은 쿠키"로 보고 지운다
            assertThat(deleted.getPath()).isEqualTo(a.getPath()).isEqualTo("/");
            assertThat(deleted.isHttpOnly()).isTrue();
        }
    }

    @Test
    @DisplayName("Rq 는 더 이상 MemberService 에 의존하지 않는다 — 인증은 필터의 일 (122강)")
    void t9() {
        assertThat(Arrays.stream(Rq.class.getDeclaredFields()).map(java.lang.reflect.Field::getType))
                .doesNotContain(MemberService.class);
    }
}
