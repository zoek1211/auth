package com.back.global.rsData;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 모든 API 응답의 공통 포장지 (Result Data).
 *
 * <pre>
 * { "resultCode": "201-1", "msg": "1번 글이 작성되었습니다.", "data": { ... } }
 * </pre>
 *
 * <p><b>resultCode 규칙</b>: {@code "<HTTP 상태코드>-<세부번호>"}.
 * 앞자리는 HTTP 상태코드와 같고, 뒷자리는 같은 상태코드 안에서 상황을 구분한다.
 * 예) 401-1 = 존재하지 않는 apiKey, 401-2 = 비밀번호 불일치 ...
 *
 * <p>이 규칙 덕분에 "응답코드를 따로 들고 다닐 필요 없이" resultCode 하나만 정하면
 * HTTP 상태코드까지 결정된다. (→ {@link com.back.global.aspect.ResponseAspect},
 * 그리고 이후 단계의 ServiceException 처리에서 활용)
 */
public record RsData<T>(
        String resultCode,
        // statusCode 는 서버 내부에서 HTTP 응답코드를 정할 때만 쓴다.
        // 응답 JSON 에는 resultCode 에 이미 들어있으므로 @JsonIgnore 로 중복 노출을 막는다.
        @JsonIgnore int statusCode,
        String msg,
        T data
) {
    // data 가 없는 응답(삭제/수정 성공, 오류 응답 등)용 편의 생성자
    public RsData(String resultCode, String msg) {
        this(resultCode, msg, null);
    }

    // "201-1" → split("-", 2) → ["201", "1"] → 201 을 statusCode 로 사용
    public RsData(String resultCode, String msg, T data) {
        this(resultCode, Integer.parseInt(resultCode.split("-", 2)[0]), msg, data);
    }
}
