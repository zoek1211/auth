package com.back.global.exception;

import com.back.global.rsData.RsData;

/**
 * "클라이언트에게 그대로 보여줘도 되는" 실패를 표현하는 예외. (11강)
 *
 * <p><b>왜 만들었나?</b>
 * IllegalArgumentException 같은 자바 기본 예외는 메시지 하나만 담을 수 있다.
 * 하지만 API 응답에는 resultCode(→ HTTP 상태코드까지 결정)와 msg 가 둘 다 필요하다. (12강)
 * 그래서 둘 다 담을 수 있는 예외를 직접 만든다.
 *
 * <pre>
 * throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
 *   → GlobalExceptionHandler 가 잡아서
 *   → HTTP 401 + { "resultCode": "401-2", "msg": "비밀번호가 일치하지 않습니다.", "data": null }
 * </pre>
 *
 * <p>RuntimeException 을 상속 → 메서드 시그니처에 throws 를 달지 않아도 되고,
 * {@code @Transactional} 안에서 던지면 롤백된다.
 */
public class ServiceException extends RuntimeException {
    private final String resultCode;
    private final String msg;

    public ServiceException(String resultCode, String msg) {
        // 로그/스택트레이스에서도 어떤 실패인지 바로 보이도록 둘 다 메시지에 넣는다.
        super(resultCode + " : " + msg);
        this.resultCode = resultCode;
        this.msg = msg;
    }

    // 예외 → 응답 바디로 변환. 실패 응답이므로 data 는 없음.
    public RsData<Void> getRsData() {
        return new RsData<>(resultCode, msg);
    }
}
