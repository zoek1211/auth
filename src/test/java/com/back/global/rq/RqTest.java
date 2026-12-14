package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.back.standard.util.Ut;

import java.lang.reflect.Proxy;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Rq} 가 싱글톤이어도 요청별로 올바르게 동작하는지 확인하는 테스트. (35강)
 *
 * <p>V2(025)에서는 같은 4개 테스트가 "@RequestScope 프록시 → 요청마다 다른 실제 Rq" 를 증명했다. (31~32강)
 * 35강에서 @RequestScope 를 뺐으므로 그 시점 계약에 맞게 고쳤다:
 * 이제 프록시는 Rq 가 아니라 Rq 안의 {@code req}(HttpServletRequest) 쪽에 있다.
 *
 * <p>MockMvc 없이 "요청 중인 상태"를 만들려고 {@link RequestContextHolder} 에 가짜 요청을 직접 넣는다/뺀다.
 * (스프링 MVC 도 실제 요청을 처리하는 동안 같은 곳에 현재 요청을 넣어 두고,
 * HttpServletRequest 프록시는 거기서 현재 요청을 찾는다.)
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
    @Value("${custom.jwt.secretKey}")
    private String jwtSecretKey;

    @AfterEach
    void clearRequest() {
        // 다음 테스트에 "요청 중" 상태가 남지 않게 정리
        RequestContextHolder.resetRequestAttributes();
    }

    /** {@code Authorization: Bearer <username 의 apiKey>} 헤더를 가진 가짜 요청을 만든다. (아직 현재 요청으로 설정하지 않음) */
    private RequestAttributes requestOf(String username) {
        Member member = memberService.findByUsername(username).get();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + member.getApiKey());

        return new ServletRequestAttributes(request);
    }

    @Test
    @DisplayName("주입된 rq 는 프록시가 아닌 실제 Rq, 대신 rq 안의 req 가 프록시다 (35강)")
    void t1() {
        // V2: Rq$$SpringCGLIB$$0 (스코프 프록시) → 이제 진짜 Rq
        assertThat(AopUtils.isAopProxy(rq)).isFalse();
        assertThat(rq.getClass()).isEqualTo(Rq.class);

        // HttpServletRequest 는 인터페이스라 JDK 동적 프록시가 주입된다. 이게 "마법의 카드키".
        Object req = ReflectionTestUtils.getField(rq, "req");
        assertThat(Proxy.isProxyClass(req.getClass())).isTrue();
    }

    @Test
    @DisplayName("요청이 달라도 Rq 객체는 하나 (싱글톤)")
    void t2() {
        RequestContextHolder.setRequestAttributes(requestOf("user1"));
        Rq inRequest1 = context.getBean(Rq.class);

        RequestContextHolder.setRequestAttributes(requestOf("user2")); // 새 요청
        Rq inRequest2 = context.getBean(Rq.class);

        // V2 에서는 isNotSameAs 였다. (요청마다 실제 Rq 가 새로 생김)
        assertThat(inRequest1).isSameAs(inRequest2).isSameAs(rq);
    }

    @Test
    @DisplayName("Rq 는 하나여도 getActor() 는 그 순간의 요청 헤더를 읽는다 → 요청끼리 섞이지 않는다")
    void t3() {
        RequestAttributes request1 = requestOf("user1");
        RequestAttributes request2 = requestOf("user2");

        // 같은 rq 로 요청을 번갈아 처리 (서버 스레드가 요청 1, 2, 1 을 차례로 맡는 상황)
        RequestContextHolder.setRequestAttributes(request1);
        assertThat(rq.getActor().getUsername()).isEqualTo("user1");

        RequestContextHolder.setRequestAttributes(request2);
        assertThat(rq.getActor().getUsername()).isEqualTo("user2");

        RequestContextHolder.setRequestAttributes(request1);
        assertThat(rq.getActor().getUsername()).isEqualTo("user1");
    }

    @Test
    @DisplayName("요청 밖에서 rq.getActor() 를 쓰면 예외 (초기 데이터, 스케줄러 등에서는 Rq 를 쓸 수 없다)")
    void t4() {
        // 주의: @SpringBootTest(웹 환경 MOCK)는 테스트 메서드마다 가짜 요청을 미리 넣어 준다.
        // (ServletTestExecutionListener) → 그대로 두면 "요청 중"이라 예외가 안 난다. 직접 지워서 요청 밖을 만든다.
        RequestContextHolder.resetRequestAttributes();

        // V2 는 Rq 프록시가 ScopeNotActiveException 을 냈다.
        // 이제 Rq 는 있지만, req 프록시가 연결할 현재 요청이 없다 → IllegalStateException("No thread-bound request found")
        assertThatThrownBy(rq::getActor)
                .isInstanceOf(IllegalStateException.class);
    }

    // ===== 52강 리팩토링 안전망: getHeader / getCookieValue 로 옮기기 전후에 같은 결과 =====

    @Test
    @DisplayName("헤더도 쿠키도 없는 요청 (getCookies() == null) → NPE 가 아니라 401-1")
    void t5() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        // 쿠키를 하나도 안 넣은 요청: 서블릿 API 는 빈 배열이 아니라 null 을 준다. 이걸 못 다루면 NPE → 500
        assertThat(request.getCookies()).isNull();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThatThrownBy(rq::getActor)
                .isInstanceOf(ServiceException.class)
                .hasMessageStartingWith("401-1");
    }

    @Test
    @DisplayName("다른 이름의 쿠키만 있거나 apiKey 쿠키가 빈 값이면 401-1, 같은 이름이 여러 개면 첫 번째")
    void t6() {
        Member user1 = memberService.findByUsername("user1").get();

        MockHttpServletRequest onlyOther = new MockHttpServletRequest();
        onlyOther.setCookies(new Cookie("JSESSIONID", "abc"), new Cookie("apiKey", " "));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(onlyOther));
        assertThatThrownBy(rq::getActor).hasMessageStartingWith("401-1");

        MockHttpServletRequest duplicated = new MockHttpServletRequest();
        duplicated.setCookies(new Cookie("apiKey", user1.getApiKey()), new Cookie("apiKey", "wrong-api-key"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(duplicated));
        assertThat(rq.getActor().getUsername()).isEqualTo("user1");
    }

    // ===== 59강: setCookie 의 빈 값 = 삭제 =====
    @Test
    @DisplayName("setCookie(값) 은 세션 쿠키, setCookie(null/\"\") 와 deleteCookie 는 지금 만료 — 모두 Path=/, HttpOnly (59강)")
    void t7() {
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

    // ===== 84강: 유효한 액세스 토큰이면 DB 를 보지 않는다 =====
    @Test
    @DisplayName("유효한 accessToken 이면 DB 에 없는 회원이라도 getActor 가 돌려준다 = DB 를 조회하지 않았다는 증거 (84강)")
    void t8() {
        // 우리 시크릿으로 서명했지만 DB 에는 없는 회원(id 999999)의 토큰. 서명이 맞으니 "믿을 수 있는" payload 다 (76강)
        String ghostAccessToken = Ut.jwt.toString(jwtSecretKey, 60, Map.of("id", 999999, "username", "ghost", "name", "유령"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        // apiKey 자리도 아무 값 — 토큰이 유효하면 apiKey 는 DB 로 확인하지 않는다 (81강)
        request.addHeader("Authorization", "Bearer wrong-api-key " + ghostAccessToken);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        Member actor = rq.getActor();

        assertThat(actor.getId()).isEqualTo(999999);
        assertThat(actor.getUsername()).isEqualTo("ghost");
        assertThat(actor.getName()).isEqualTo("유령"); // 86강: name 도 토큰에서
        // DB 에서 왔다면 채워져 있을 값들이 비어 있다 → payload 만으로 만든 "신분증 사본"
        assertThat(actor.getCreateDate()).isNull();
        assertThat(actor.getApiKey()).isNull();
        assertThat(memberService.findById(999999)).isEmpty();
    }
}
