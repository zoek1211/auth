package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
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

    // 66강: t2·t3 가 같은 값을 쓰도록 필드로 (73강에서 설정 파일로 옮긴다)
    private final int expireSeconds = 60 * 60 * 24 * 365;
    private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890";

    @Test
    @DisplayName("authTokenService 서비스가 존재한다.")
    void t1() {
        assertThat(authTokenService).isNotNull();
    }

    @Test
    @DisplayName("jjwt 최신 방식으로 JWT 생성, {name=\"Paul\", age=23}")
    void t2() {
        // JWT 생성에 필요한 것 (64강): 서명키, 서명 알고리즘, 클레임(담을 데이터), 생성시간(iat), 만료시간(exp)

        // 토큰 만료기간: 1년
        long expireMillis = 1000L * expireSeconds;

        // HMAC-SHA 서명키. 키 길이로 알고리즘이 정해진다: 72바이트(576비트) ≥ 512비트 → HS512
        // (256비트보다 짧으면 Keys.hmacShaKeyFor 가 WeakKeyException 을 던진다)
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        SecretKey secretKey = Keys.hmacShaKeyFor(keyBytes);

        // 발행 시간과 만료 시간 설정
        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + expireMillis);

        String jwt = Jwts.builder()
                .claims(Map.of("name", "Paul", "age", 23)) // 내용 (payload)
                .issuedAt(issuedAt)                         // 생성날짜 → "iat"
                .expiration(expiration)                     // 만료날짜 → "exp"
                .signWith(secretKey)                        // 키로 서명 (알고리즘은 키 길이로 자동 선택)
                .compact();                                 // "헤더.페이로드.서명" 문자열로

        assertThat(jwt).isNotBlank();
        // JWT 는 점(.)으로 나뉜 3조각: Base64URL(헤더) . Base64URL(페이로드) . 서명
        assertThat(jwt.split("\\.")).hasSize(3);

        System.out.println("jwt = " + jwt);
    }

    @Test
    @DisplayName("Ut.jwt.toString 를 통해서 JWT 생성, {name=\"Paul\", age=23}")
    void t3() {
        // 066: t2 의 빌더 코드 10여 줄이 한 줄로
        String jwt = Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("name", "Paul", "age", 23)
        );

        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);

        System.out.println("jwt = " + jwt);
    }

    @Test
    @DisplayName("authTokenService.genAccessToken(member);")
    void t4() {
        Member memberUser1 = memberService.findByUsername("user1").get();

        String accessToken = authTokenService.genAccessToken(memberUser1);

        assertThat(accessToken).isNotBlank();

        System.out.println("accessToken = " + accessToken);
    }
}
