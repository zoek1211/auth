package com.back.global.globalExceptionHandler;

import com.back.global.rsData.RsData;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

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
@ControllerAdvice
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