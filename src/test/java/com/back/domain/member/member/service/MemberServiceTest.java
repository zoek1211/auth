package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.global.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 강의에는 없는 테스트.
 * 이후 모든 단계가 "샘플 회원(user1 등)이 있다"는 전제 위에 서 있으므로, 그 전제를 먼저 고정해 둔다.
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional // 테스트 끝나면 롤백 → 테스트끼리 데이터가 섞이지 않음
public class MemberServiceTest {
    @Autowired
    private MemberService memberService;

    @Test
    @DisplayName("샘플 회원 5명이 생성되어 있다")
    void t1() {
        assertThat(memberService.count()).isEqualTo(5);
    }

    @Test
    @DisplayName("username 으로 회원을 찾을 수 있다")
    void t2() {
        Member member = memberService.findByUsername("user1").get();

        assertThat(member.getNickname()).isEqualTo("유저1");
        assertThat(member.getName()).isEqualTo("유저1"); // 화면 표시용 이름 = nickname
    }

    @Test
    @DisplayName("존재하지 않는 username 이면 빈 Optional")
    void t3() {
        assertThat(memberService.findByUsername("no-such-user")).isEmpty();
    }

    @Test
    @DisplayName("회원 생성 시 UUID 형식의 apiKey 가 발급된다")
    void t4() {
        Member member = memberService.join("newUser", "1234", "새유저");

        assertThat(member.getApiKey())
                .hasSize(36) // UUID 문자열 길이 → 컨트롤러의 @Size(min = 30, max = 50) 범위 안
                .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    @Test
    @DisplayName("회원마다 apiKey 가 다르다")
    void t5() {
        String user1ApiKey = memberService.findByUsername("user1").get().getApiKey();
        String user2ApiKey = memberService.findByUsername("user2").get().getApiKey();

        assertThat(user1ApiKey).isNotEqualTo(user2ApiKey);
    }

    @Test
    @DisplayName("apiKey 로 회원을 찾을 수 있다")
    void t6() {
        Member user1 = memberService.findByUsername("user1").get();

        Member found = memberService.findByApiKey(user1.getApiKey()).get();

        assertThat(found).isEqualTo(user1); // BaseEntity.equals: id 가 같으면 같은 회원
    }

    @Test
    @DisplayName("이미 있는 username 으로 join 하면 ServiceException(409-1), 회원은 늘지 않는다 (19강)")
    void t7() {
        long before = memberService.count();

        // 컨트롤러를 거치지 않고 서비스를 직접 호출해도 규칙이 지켜지는지 = 규칙이 서비스에 있는지
        assertThatThrownBy(() -> memberService.join("user1", "1234", "가짜유저1"))
                .isInstanceOf(ServiceException.class)
                .hasMessage("409-1 : 이미 존재하는 아이디입니다."); // ServiceException 은 "resultCode : msg" 를 메시지로 쓴다

        assertThat(memberService.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("샘플 회원 5명의 apiKey 는 username 과 같다 (53강)")
    void t8() {
        for (String username : List.of("system", "admin", "user1", "user2", "user3")) {
            Member member = memberService.findByUsername(username).get();

            assertThat(member.getApiKey()).isEqualTo(username);
        }

        // apiKey 로 찾아도 같은 회원 → "Bearer user1" 이 user1 로 인증된다는 뜻
        assertThat(memberService.findByApiKey("user1").get().getUsername()).isEqualTo("user1");
    }

    // ===== 104강: 비밀번호 암호화 =====

    @Test
    @DisplayName("비밀번호는 BCrypt 해시로 저장된다 — 평문이 아니고, 같은 비밀번호도 회원마다 해시가 다르다 (104강)")
    void t9() {
        Member user1 = memberService.findByUsername("user1").get();
        Member user2 = memberService.findByUsername("user2").get();

        // 둘 다 "1234" 로 가입했지만
        assertThat(user1.getPassword()).isNotEqualTo("1234");
        assertThat(user1.getPassword()).startsWith("$2a$"); // BCrypt 형식: $2a$<cost>$<솔트+해시>
        // 솔트가 달라서 해시도 다르다 → 해시 하나를 알아내도 같은 비밀번호를 쓰는 다른 회원을 찾을 수 없다
        assertThat(user1.getPassword()).isNotEqualTo(user2.getPassword());
    }

    @Test
    @DisplayName("checkPassword: 맞으면 통과, 틀리면 ServiceException 401-1 (104강)")
    void t10() {
        Member user1 = memberService.findByUsername("user1").get();

        assertThatCode(() -> memberService.checkPassword(user1, "1234")).doesNotThrowAnyException();

        assertThatThrownBy(() -> memberService.checkPassword(user1, "wrong"))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("401-1");
    }
}
