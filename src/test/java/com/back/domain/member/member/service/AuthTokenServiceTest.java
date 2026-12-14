package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JWT(액세스 토큰) 학습 · 검증 테스트. (64강~)
 *
 * <p>강의 순서대로 쌓는다: jjwt 를 직접 써 보고(065) → 유틸로 감싸고(066) → 서비스로 올린다(068~).
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class AuthTokenServiceTest {
    @Autowired
    private MemberService memberService;

    @Autowired
    private AuthTokenService authTokenService;

    // 66강: t2·t3 가 같은 값을 쓰도록 필드로. 73강: 서비스와 같은 설정 값을 읽는다
    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    @Value("${custom.jwt.secretKey}")
    private String secret;

    @Test
    @DisplayName("authTokenService 서비스가 존재한다.")
    void t1() {
        assertThat(authTokenService).isNotNull();
    }

    @Test
    @DisplayName("jjwt 최신 방식으로 JWT 생성, {name=\"Paul\", age=23}, 그리고 payload 추출")
    void t2() {
        // JWT 생성에 필요한 것 (64강): 서명키, 서명 알고리즘, 클레임(담을 데이터), 생성시간(iat), 만료시간(exp)

        // 토큰 만료기간 (73강부터 설정 값 = 20분)
        long expireMillis = 1000L * expireSeconds;

        // HMAC-SHA 서명키. 키 길이로 알고리즘이 정해진다: 72바이트(576비트) ≥ 512비트 → HS512
        // (256비트보다 짧으면 Keys.hmacShaKeyFor 가 WeakKeyException 을 던진다)
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        SecretKey secretKey = Keys.hmacShaKeyFor(keyBytes);

        // 발행 시간과 만료 시간 설정
        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + expireMillis);

        Map<String, Object> payload = Map.of(
                "name", "Paul",
                "age", 23
        );

        String jwt = Jwts.builder()
                .claims(payload)                            // 내용 (payload)
                .issuedAt(issuedAt)                         // 생성날짜 → "iat"
                .expiration(expiration)                     // 만료날짜 → "exp"
                .signWith(secretKey)                        // 키로 서명 (알고리즘은 키 길이로 자동 선택)
                .compact();                                 // "헤더.페이로드.서명" 문자열로

        assertThat(jwt).isNotBlank();
        // JWT 는 점(.)으로 나뉜 3조각: Base64URL(헤더) . Base64URL(페이로드) . 서명
        assertThat(jwt.split("\\.")).hasSize(3);

        System.out.println("jwt = " + jwt);

        // 69강: 같은 키로 서명을 확인하면서 payload 를 꺼낸다. 서명이 틀리거나 만료면 여기서 예외
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();

        Map<String, Object> parsedPayload = new LinkedHashMap<>(claims);

        // iat·exp 가 더 들어 있으므로 isEqualTo 가 아니라 "넣은 것은 다 들어 있다"
        assertThat(parsedPayload)
                .containsAllEntriesOf(payload);
    }

    @Test
    @DisplayName("Ut.jwt.toString 를 통해서 JWT 생성, {name=\"Paul\", age=23}, 그리고 jwt 유효성 체크, 그리고 payload 추출")
    void t3() {
        Map<String, Object> payload = Map.of("name", "Paul", "age", 23);

        // 066: t2 의 빌더 코드 10여 줄이 한 줄로
        String jwt = Ut.jwt.toString(
                secret,
                expireSeconds,
                payload
        );

        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);

        // 070
        assertThat(
                Ut.jwt.isValid(secret, jwt)
        )
                .isTrue();

        // 071
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, jwt);

        assertThat(parsedPayload).containsAllEntriesOf(payload);
    }

    @Test
    @DisplayName("authTokenService.genAccessToken(member); authTokenService.payload(accessToken);")
    void t4() {
        Member memberUser1 = memberService.findByUsername("user1").get();

        String accessToken = authTokenService.genAccessToken(memberUser1);

        assertThat(accessToken).isNotBlank();

        System.out.println("accessToken = " + accessToken);

        // 72강: 토큰만으로(DB 없이) "user1(3번)" 을 알아낸다
        Map<String, Object> parsedPayload = authTokenService.payload(accessToken);

        assertThat(parsedPayload)
                .containsAllEntriesOf(
                        Map.of(
                                "id", memberUser1.getId(),
                                "username", memberUser1.getUsername(),
                                "name", memberUser1.getName() // 86강
                        )
                );
        // Ut.jwt.payload 와 달리 회원 정보만 (iat·exp 없음)
        assertThat(parsedPayload).containsOnlyKeys("id", "username", "name");

        // 무효 토큰이면 null (049 의 Ut.jwt.payload 규칙 그대로)
        assertThat(authTokenService.payload(accessToken + "x")).isNull();
    }

    @Test
    @DisplayName("name 이 없는 토큰(86강 이전에 발급된 형식)은 서명이 맞아도 payload null → apiKey 로 인증하게 (강의에 없음)")
    void t7() {
        // 서명·만료는 정상이지만 claims 가 {id, username} 뿐인 토큰
        String oldFormat = Ut.jwt.toString(secret, expireSeconds, Map.of("id", 3, "username", "user1"));

        assertThat(Ut.jwt.isValid(secret, oldFormat)).isTrue();
        // Map.of(..., "name", null) 은 NPE(→ 500) 이므로, 필요한 claim 이 빠진 토큰은 "무효" 로 본다
        assertThat(authTokenService.payload(oldFormat)).isNull();
    }

    @Test
    @DisplayName("유효하지 않은 JWT: 다른 키로 서명 / payload 조작 / 만료 / 형식 오류 / null → isValid false, payload null (강의에 없음)")
    void t5() {
        String jwt = Ut.jwt.toString(secret, expireSeconds, Map.of("id", 3, "username", "user1"));

        // 1) 다른 시크릿으로 만든 토큰 = 위조 (공격자가 자기 키로 서명)
        String otherSecret = "zyxwvutsrqponmlkjihgfedcba0987654321zyxwvutsrqponmlkjihgfedcba0987654321";
        String forged = Ut.jwt.toString(otherSecret, expireSeconds, Map.of("id", 3, "username", "user1"));

        // 2) 우리 토큰의 payload 만 바꿔치기 (id 3 → 1, 관리자 사칭). 서명은 원래 것 그대로
        String[] parts = jwt.split("\\.");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"id\":1,\"username\":\"admin\"}".getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

        // 3) 만료: 만료시간을 과거(-1초)로 → sleep 없이 "이미 만료된" 토큰
        String expired = Ut.jwt.toString(secret, -1, Map.of("id", 3, "username", "user1"));

        assertThat(Ut.jwt.isValid(secret, jwt)).isTrue(); // 기준: 원래 토큰은 유효

        for (String invalid : new String[]{forged, tampered, expired, "abc.def.ghi", "", null}) {
            assertThat(Ut.jwt.isValid(secret, invalid)).isFalse();
            assertThat(Ut.jwt.payload(secret, invalid)).isNull();
        }

        // 위조 토큰도 그 공격자의 키로는 유효하다 → 시크릿 키가 유출되면 끝이라는 뜻 (63강)
        assertThat(Ut.jwt.isValid(otherSecret, forged)).isTrue();
    }

    @Test
    @DisplayName("설정 파일의 값: 만료 20분(SpEL #{60*20}), 시크릿 64바이트 이상 → 액세스 토큰 exp - iat = 1200초 (73강, 강의에 없음)")
    void t6() {
        assertThat(expireSeconds).isEqualTo(60 * 20); // 문자열 "#{60*20}" 이 아니라 계산된 숫자
        assertThat(secret.getBytes(StandardCharsets.UTF_8).length).isGreaterThanOrEqualTo(64); // HS512 에 충분한 길이

        Member memberUser1 = memberService.findByUsername("user1").get();
        String accessToken = authTokenService.genAccessToken(memberUser1);

        // 서비스가 설정 파일의 시크릿으로 서명했다 → 테스트가 읽은 같은 시크릿으로 검증된다
        Map<String, Object> claims = Ut.jwt.payload(secret, accessToken);

        assertThat(claims).isNotNull();
        // 함정: iat·exp 는 Integer 가 아니라 Long 으로 온다 (jjwt 가 등록된 날짜 클레임으로 따로 처리). id 처럼 (int) 로 캐스팅했다가 ClassCastException 으로 실패했다
        // → Number 로 받아 longValue(). 숫자 클레임의 정확한 타입에 기대지 않는 안전한 방법
        long iat = ((Number) claims.get("iat")).longValue();
        long exp = ((Number) claims.get("exp")).longValue();
        assertThat(exp - iat).isEqualTo(expireSeconds);
    }
}
