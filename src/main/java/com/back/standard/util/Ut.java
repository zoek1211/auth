package com.back.standard.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ClaimsBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 프로젝트 어디서든 쓰는 범용 유틸리티 모음. (66강)
 *
 * <p>{@code standard} 패키지 = 이 앱의 도메인(회원, 글)을 모르는 코드. 다른 프로젝트에 그대로 가져가도 동작해야 한다.
 * 그래서 회원·설정 값을 직접 읽지 않고 필요한 것(시크릿, 만료시간, 내용)을 전부 파라미터로 받는다.
 *
 * <p>사용 모양 {@code Ut.jwt.toString(...)}: 기능별로 static 중첩 클래스를 두어 이름공간처럼 쓴다.
 * (Java 관례상 클래스 이름은 대문자로 시작하지만, 강사 코드와 같이 {@code Ut.jwt} 로 읽히도록 소문자를 쓴다)
 */
public class Ut {
    /**
     * JWT 생성·검증. 이 클래스만 jjwt 라이브러리를 직접 안다. (65강 설계: MemberService → AuthTokenService → Ut.jwt → jjwt)
     */
    public static class jwt {
        /**
         * JWT 문자열을 만든다. (66강)
         *
         * @param secret        서명 시크릿. HMAC-SHA 는 256비트(32바이트) 이상이어야 한다. 짧으면 {@code WeakKeyException}
         * @param expireSeconds 지금부터 몇 초 뒤에 만료할지 (음수면 이미 만료된 토큰 — 테스트용)
         * @param body          payload 에 담을 내용 (예: {@code {id: 3, username: "user1"}}). 누구나 읽을 수 있으니 비밀번호 등은 넣지 않는다 (65강)
         * @return {@code 헤더.페이로드.서명}
         */
        public static String toString(String secret, int expireSeconds, Map<String, Object> body) {
            // body 를 클레임으로 옮긴다. (Jwts.builder().claims(body) 로 바로 넣어도 되지만 강사 코드처럼 ClaimsBuilder 를 거친다)
            ClaimsBuilder claimsBuilder = Jwts.claims();

            for (Map.Entry<String, Object> entry : body.entrySet()) {
                claimsBuilder.add(entry.getKey(), entry.getValue());
            }

            Claims claims = claimsBuilder.build();

            Date issuedAt = new Date();
            // 1000L: int 끼리 곱하면 약 24일(2^31 ms)을 넘을 때 오버플로 → long 으로 계산
            Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);

            // 강사 코드는 secret.getBytes() — 플랫폼 기본 문자셋에 따라 바이트가 달라질 수 있어 UTF-8 을 명시
            SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

            return Jwts.builder()
                    .claims(claims)
                    .issuedAt(issuedAt)
                    .expiration(expiration)
                    .signWith(secretKey)
                    .compact();
        }
    

        /**
         * JWT 가 유효한지: 이 시크릿으로 서명됐고, 만료되지 않았고, 형식이 맞는지. (70강)
         *
         * <p>온라인 디코더의 "Valid secret" 과 같은 판단. 내용을 한 글자라도 바꾸면 서명이 맞지 않아 false.
         */
        public static boolean isValid(String secret, String jwtStr) {
            return payload(secret, jwtStr) != null;
        }

        /**
         * 유효한 JWT 의 payload(클레임)를 Map 으로 꺼낸다. 유효하지 않으면 null. (71강)
         *
         * <p>결과에는 우리가 넣은 값과 함께 {@code iat}, {@code exp} 도 들어 있다.
         * JSON 숫자는 크기에 맞는 타입으로 돌아온다(작으면 Integer). → 넣을 때 int 로 넣은 이유 (048)
         *
         * <p>강사 코드는 {@code catch (Exception e)} 로 모든 예외를 삼킨다. 여기서는 jjwt 의 검증 실패({@link JwtException}:
         * 서명 불일치·만료·형식 오류)와 null·빈 문자열({@link IllegalArgumentException})만 "무효"로 본다.
         * 그 밖의 예외(예: 코드 버그로 인한 NPE)는 숨기지 않고 그대로 터지게 둔다.
         */
        public static Map<String, Object> payload(String secret, String jwtStr) {
            SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

            try {
                Claims claims = Jwts.parser()
                        .verifyWith(secretKey)   // 이 키로 서명을 다시 계산해 비교 → 다르면 SignatureException
                        .build()
                        .parseSignedClaims(jwtStr) // 만료면 ExpiredJwtException, 형식 오류면 MalformedJwtException
                        .getPayload();

                // Claims 도 Map 이지만 jjwt 타입이다. 밖으로는 평범한 Map 으로 (호출하는 쪽이 jjwt 를 몰라도 되게)
                return new LinkedHashMap<>(claims);
            } catch (JwtException | IllegalArgumentException e) {
                return null;
            }
        }
    }

    /**
     * 객체 → JSON 문자열. 어디서든 {@code ObjectMapper} 를 주입받지 않고 한 줄로. (126강)
     *
     * <p>125강에서 필터·시큐리티 핸들러가 각각 {@code ObjectMapper} 를 주입받았다. JSON 으로 바꾸고 싶을 때마다
     * 필드를 하나씩 늘리는 대신, jwt 처럼 {@code Ut.json.toString(obj)} 로 부른다.
     */
    public static class json {
        /**
         * 직렬화에 쓸 ObjectMapper. <b>밖에서 넣어 준다</b> (127-2).
         *
         * <p>126강: {@code new ObjectMapper()} — spring.jackson.* 설정을 모르는 "날것".
         * 127강: {@code AppConfig.getObjectMapper()} — 스프링의 것을 쓰지만 Ut 가 앱 설정 클래스를 알게 됐다.
         * 127-2: Ut 는 "누가 넣어 주는지" 모른다. 이 앱에서는 {@code AppConfig} 가 스프링 부트의 ObjectMapper 를 넣고,
         * 다른 프로젝트로 가져가면 그 프로젝트가 원하는 ObjectMapper 를 넣으면 된다.
         * (스프링 없이 쓴다면 {@code Ut.json.objectMapper = new ObjectMapper();} 한 줄)
         */
        public static ObjectMapper objectMapper;

        /** 객체를 JSON 문자열로. 직렬화할 수 없으면 null */
        public static String toString(Object object) {
            return toString(object, null);
        }

        /**
         * 객체를 JSON 문자열로. 직렬화할 수 없으면 {@code defaultValue}.
         *
         * <p>강사 코드는 {@code catch (Exception e)} 로 모든 예외를 기본값으로 바꾼다. 여기서는 jwt.payload 와 같은 원칙으로
         * Jackson 의 직렬화 실패({@link JacksonException})만 기본값으로 바꾼다. 그 밖의 예외(코드 버그)는 숨기지 않는다.
         * (Jackson 3 의 JacksonException 은 언체크 예외라 catch 하지 않아도 컴파일은 된다 — 일부러 잡는 것)
         */
        public static String toString(Object object, String defaultValue) {
            try {
                // 아무도 안 넣었으면 NPE — 기본값으로 숨기지 않는다 (JacksonException 만 잡는 이유, 094)
                return objectMapper.writeValueAsString(object);
            } catch (JacksonException e) {
                return defaultValue;
            }
        }
    }
}
