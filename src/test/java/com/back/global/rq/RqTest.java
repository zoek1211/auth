package com.back.global.rq;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.scope.ScopedObject;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Rq} 의 @RequestScope 동작을 확인하는 테스트. (31~32강)
 *
 * <p>강사는 컨트롤러에서 {@code System.out.println(rq)} 로 확인했지만,
 * 여기서는 "프록시 → 현재 요청의 실제 객체" 연결을 테스트로 고정한다.
 *
 * <p>MockMvc 없이 "요청 중인 상태"를 만들려고 {@link RequestContextHolder} 에 가짜 요청을 직접 넣는다/뺀다.
 * (스프링 MVC 도 실제 요청을 처리하는 동안 같은 곳에 현재 요청을 넣어 둔다.
 * request 스코프는 거기서 현재 요청을 찾고, 실제 Rq 를 그 요청의 attribute 로 보관한다.)
 */
@ActiveProfiles("test")
@SpringBootTest
public class RqTest {
    // 테스트 클래스도 싱글톤 컨트롤러와 같은 입장: 요청이 없을 때 주입받는다 → 프록시가 들어온다.
    @Autowired
    private Rq rq;

    @AfterEach
    void clearRequest() {
        // 다음 테스트에 "요청 중" 상태가 남지 않게 정리
        RequestContextHolder.resetRequestAttributes();
    }

    /** 가짜 HTTP 요청 하나를 "현재 요청"으로 설정한다. */
    private void startRequest() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    /** 프록시가 지금 연결해 주는 실제 Rq 객체. (ScopedObject = 스코프 프록시가 구현하는 인터페이스) */
    private Object currentTarget() {
        return ((ScopedObject) rq).getTargetObject();
    }

    @Test
    @DisplayName("주입된 rq 는 실제 Rq 가 아니라 Rq 를 상속한 CGLIB 프록시다")
    void t1() {
        assertThat(AopUtils.isCglibProxy(rq)).isTrue();
        assertThat(rq).isInstanceOf(Rq.class);           // 상속했으므로 Rq 타입으로 쓸 수 있다
        assertThat(rq.getClass()).isNotEqualTo(Rq.class); // 하지만 클래스는 Rq$$SpringCGLIB$$0 같은 것
    }

    @Test
    @DisplayName("같은 요청 안에서는 rq 를 여러 번 써도 같은 실제 객체 (32강)")
    void t2() {
        startRequest();

        Object first = currentTarget();
        Object second = currentTarget();

        assertThat(first).isSameAs(second);
        assertThat(first.getClass()).isEqualTo(Rq.class); // 이쪽이 진짜 Rq
    }

    @Test
    @DisplayName("요청이 다르면 실제 객체도 다르다 (F5 두 번 = 요청 2개)")
    void t3() {
        startRequest();
        Object inRequest1 = currentTarget();

        startRequest(); // 새 요청
        Object inRequest2 = currentTarget();

        assertThat(inRequest1).isNotSameAs(inRequest2);
    }

    @Test
    @DisplayName("요청 밖에서 rq 를 쓰면 예외 (초기 데이터, 스케줄러 등에서는 Rq 를 쓸 수 없다)")
    void t4() {
        // 주의: @SpringBootTest(웹 환경 MOCK)는 테스트 메서드마다 가짜 요청을 미리 넣어 준다.
        // (ServletTestExecutionListener) → 그대로 두면 "요청 중"이라 예외가 안 난다. 직접 지워서 요청 밖을 만든다.
        RequestContextHolder.resetRequestAttributes();

        assertThatThrownBy(this::currentTarget)
                .isInstanceOf(ScopeNotActiveException.class);
    }
}
