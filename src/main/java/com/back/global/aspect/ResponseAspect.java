package com.back.global.aspect;

import com.back.global.rsData.RsData;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 컨트롤러가 RsData 를 반환하면, 그 resultCode 앞자리로 HTTP 상태코드를 자동 설정하는 AOP.
 *
 * <p>예) 컨트롤러가 {@code new RsData<>("201-1", ...)} 을 반환 → HTTP 201 Created 로 응답.
 * 컨트롤러마다 {@code ResponseEntity.status(...)} 를 쓰지 않아도 되게 해준다.
 *
 * <p><b>주의(인증 단계에서 중요)</b>: 이 Aspect 는 "컨트롤러 메서드가 정상적으로 RsData 를 반환할 때"만 동작한다.
 * 컨트롤러 안에서 예외가 터지면 반환값이 없으므로 여기까지 오지 않는다.
 * 그래서 예외로 만든 RsData(→ 이후 단계의 ServiceException)는
 * {@link com.back.global.globalExceptionHandler.GlobalExceptionHandler} 에서 상태코드를 직접 세팅해야 한다.
 */
@Aspect
@Component
public class ResponseAspect {
    // 싱글톤 빈에 HttpServletResponse 를 주입하면 실제로는 "현재 요청의 response 로 위임하는 프록시"가 들어온다.
    // 그래서 여러 요청이 동시에 와도 각자 자기 response 에 상태코드를 쓴다.
    private final HttpServletResponse response;

    public ResponseAspect(HttpServletResponse response) {
        this.response = response;
    }

    @Around("""
                execution(public com.back.global.rsData.RsData *(..)) &&
                (
                    within(@org.springframework.stereotype.Controller *) ||
                    within(@org.springframework.web.bind.annotation.RestController *)
                ) &&
                (
                    @annotation(org.springframework.web.bind.annotation.GetMapping) ||
                    @annotation(org.springframework.web.bind.annotation.PostMapping) ||
                    @annotation(org.springframework.web.bind.annotation.PutMapping) ||
                    @annotation(org.springframework.web.bind.annotation.DeleteMapping) ||
                    @annotation(org.springframework.web.bind.annotation.RequestMapping)
                )
            """)
    public Object handleResponse(ProceedingJoinPoint joinPoint) throws Throwable {
        // 실제 컨트롤러 메서드 실행. 여기서 예외가 나면 아래 줄은 실행되지 않는다.
        Object proceed = joinPoint.proceed();

        RsData<?> rsData = (RsData<?>) proceed;
        response.setStatus(rsData.statusCode());

        return proceed;
    }
}