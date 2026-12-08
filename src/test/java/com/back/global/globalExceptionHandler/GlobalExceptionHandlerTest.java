package com.back.global.globalExceptionHandler;

import com.back.global.rsData.RsData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.RequestHeader;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GlobalExceptionHandler 를 스프링 없이 직접 호출하는 단위 테스트.
 *
 * <p>33강 이후 컨트롤러는 {@code @RequestHeader} 를 쓰지 않으므로(Rq 가 헤더를 직접 읽음)
 * MockMvc 로는 MissingRequestHeaderException 을 일으킬 엔드포인트가 없다.
 * 그래도 25강 처리기는 "안전망"으로 남아 있으므로, 예외 객체를 직접 만들어 동작을 고정한다.
 */
public class GlobalExceptionHandlerTest {
    /** MissingRequestHeaderException 은 "어느 메서드의 어느 파라미터"인지(MethodParameter)가 필요하다 → 가짜 메서드 */
    static class SampleController {
        @SuppressWarnings("unused")
        void write(@RequestHeader("Authorization") String authorization) {
        }
    }

    @Test
    @DisplayName("MissingRequestHeaderException → 400 + 400-1 \"헤더이름-NotBlank-메시지\" (25강)")
    void t1() throws Exception {
        Method method = SampleController.class.getDeclaredMethod("write", String.class);
        MissingRequestHeaderException ex =
                new MissingRequestHeaderException("Authorization", new MethodParameter(method, 0));

        ResponseEntity<RsData<Void>> response = new GlobalExceptionHandler().handle(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().resultCode()).isEqualTo("400-1");
        assertThat(response.getBody().msg()).startsWith("Authorization-NotBlank-");
    }
}
