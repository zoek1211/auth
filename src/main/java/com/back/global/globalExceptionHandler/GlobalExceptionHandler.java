package com.back.global.globalExceptionHandler;

import com.back.global.exception.ServiceException;
import com.back.global.rsData.RsData;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.NoSuchElementException;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * 컨트롤러에서 던져진 예외를 한 곳에서 받아 RsData 형식의 오류 응답으로 바꿔주는 전역 예외 처리기.
 *
 * <p>덕분에 컨트롤러는 "정상 흐름"만 신경 쓰고, 실패는 예외를 던지기만 하면 된다.
 * 응답 양식(resultCode/msg)이 예외 종류와 상관없이 통일된다.
 */
// @RestControllerAdvice = @ControllerAdvice + @ResponseBody
// ServiceException 처리기처럼 ResponseEntity 가 아닌 RsData 를 그대로 반환해도 JSON 으로 응답되게 한다.
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {
    // Optional.get() 이 비어있을 때 → 404 (예: 존재하지 않는 글 번호 조회)
    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<RsData<Void>> handle(NoSuchElementException ex) {
        return new ResponseEntity<>(
                new RsData<>(
                        "404-1",
                        "해당 데이터가 존재하지 않습니다."
                ),
                NOT_FOUND
        );
    }

    // @RequestBody @Valid 검증 실패 → 400
    // msg 예: "title-NotBlank-공백일 수 없습니다" (필드-제약조건-메시지, 여러 개면 정렬 후 줄바꿈으로 연결)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RsData<Void>> handle(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult()
                .getAllErrors()
                .stream()
                .filter(error -> error instanceof FieldError)
                .map(error -> (FieldError) error)
                .map(error -> error.getField() + "-" + error.getCode() + "-" + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("\n"));

        return new ResponseEntity<>(
                new RsData<>(
                        "400-1",
                        msg
                ),
                BAD_REQUEST
        );
    }

    /**
     * 컨트롤러 메서드 "파라미터" 검증 실패 → 400 (9강)
     * 예) {@code write(..., @NotBlank String username)} 에 username 없이 요청
     *
     * <p>msg 형식은 위의 @RequestBody 검증 실패와 똑같이 "필드-제약조건-메시지" 로 맞춘다.
     * 클라이언트 입장에서는 body 검증이든 파라미터 검증이든 같은 모양의 오류를 받는 게 편하다.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<RsData<Void>> handle(ConstraintViolationException ex) {
        String msg = ex.getConstraintViolations()
                .stream()
                .map(violation -> {
                    // propertyPath 예: "write.username" → 마지막 노드 이름 "username" 만 사용
                    String field = null;
                    for (Path.Node node : violation.getPropertyPath()) field = node.getName();

                    // 어떤 제약조건이 깨졌는지: @NotBlank → "NotBlank"
                    String code = violation.getConstraintDescriptor()
                            .getAnnotation()
                            .annotationType()
                            .getSimpleName();

                    return field + "-" + code + "-" + violation.getMessage();
                })
                .sorted()
                .collect(Collectors.joining("\n"));

        return new ResponseEntity<>(
                new RsData<>(
                        "400-1",
                        msg
                ),
                BAD_REQUEST
        );
    }

    /**
     * 필수 요청 헤더가 아예 없을 때 → 400 (25강)
     * 예) {@code @RequestHeader("Authorization") String authorization} 인데 요청에 Authorization 헤더가 없음
     *
     * <p><b>왜 따로 처리해야 하나?</b>
     * 헤더가 "있는데 형식이 틀린" 경우는 @NotBlank/@Size 검증 → ConstraintViolationException 으로 위에서 처리된다.
     * 하지만 헤더가 "아예 없으면" 검증까지 가지도 못한다. 스프링이 파라미터 값을 만드는 단계(컨트롤러 호출 전)에서
     * MissingRequestHeaderException 을 던지기 때문이다. 처리기가 없으면 스프링 기본 오류 JSON(RsData 아님,
     * dev 에서는 스택트레이스까지)이 나갔다. (24강까지의 남은 문제)
     *
     * <p>msg 는 다른 400-1 과 같은 "필드-제약조건-메시지" 모양으로 맞춘다.
     * 헤더가 없다는 건 사실상 "비어 있다"는 뜻이므로 제약조건 자리에 NotBlank 를 쓴다.
     * 예) "Authorization-NotBlank-Required request header 'Authorization' for method parameter type String is not present"
     */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<RsData<Void>> handle(MissingRequestHeaderException ex) {
        return new ResponseEntity<>(
                new RsData<>(
                        "400-1",
                        "%s-%s-%s".formatted(
                                ex.getHeaderName(),     // 어노테이션에 적은 헤더 이름 그대로 ("Authorization")
                                "NotBlank",
                                ex.getLocalizedMessage()
                        )
                ),
                BAD_REQUEST
        );
    }

    /**
     * 서비스 로직에서 의도적으로 던진 실패 → ServiceException 에 담긴 resultCode/msg 그대로 응답 (11강)
     *
     * <p><b>HTTP 상태코드를 직접 세팅하는 이유</b>:
     * 컨트롤러가 RsData 를 "반환"하면 ResponseAspect 가 상태코드를 맞춰주지만,
     * 여기는 컨트롤러가 아니라 예외 처리기라서 Aspect 가 동작하지 않는다.
     * 그래서 HttpServletResponse 를 주입받아 resultCode 앞자리(401-2 → 401)로 직접 설정한다.
     * (ResponseEntity 로 감싸도 되지만, 반환 타입을 다른 성공 응답처럼 RsData 로 유지하려고 이 방식을 쓴다.)
     */
    @ExceptionHandler(ServiceException.class)
    public RsData<Void> handle(ServiceException ex, HttpServletResponse response) {
        RsData<Void> rsData = ex.getRsData();

        response.setStatus(rsData.statusCode());

        return rsData;
    }

    // 요청 본문이 JSON 형식이 아니거나 비어있을 때 → 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<RsData<Void>> handle(HttpMessageNotReadableException ex) {
        return new ResponseEntity<>(
                new RsData<>(
                        "400-1",
                        "요청 본문이 올바르지 않습니다."
                ),
                BAD_REQUEST
        );
    }
}