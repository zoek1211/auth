package com.back.domain.member.member.entity;

import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 엔티티.
 *
 * <p><b>왜 회원부터 만드나?</b> (4강)
 * <ul>
 *   <li>로그인 = 신분증을 발급받는 행위 (신분증에는 신원정보와 권한이 담긴다)</li>
 *   <li>인증(Authentication) = 요청에 신분증이 있는지, 유효한지 확인하고 "누가 보낸 요청인지" 알아내는 것</li>
 *   <li>인가(Authorization) = 그 사람이 이 일을 할 권한이 있는지 확인하는 것</li>
 * </ul>
 * 신분증을 발급하려면 먼저 "누구인지"를 저장할 회원 테이블이 있어야 한다.
 *
 * <p>아직 username 중복 체크(unique)는 하지 않는다. → apiKey 를 도입하는 단계에서 함께 추가
 */
@Entity
@Getter
@NoArgsConstructor // JPA 는 리플렉션으로 엔티티를 만들기 때문에 기본 생성자가 필요하다.
public class Member extends BaseEntity {
    private String username; // 로그인 아이디
    private String password; // 학습 단계라 평문 저장 (암호화는 후속 강의)
    private String nickname; // 화면에 보여줄 이름

    public Member(String username, String password, String nickname) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;
    }

    /**
     * 화면/응답에 노출할 "이름".
     * 지금은 nickname 을 그대로 쓰지만, 이름 표시 규칙이 바뀌어도 호출하는 쪽은 그대로 두기 위해 한 번 감싼다.
     */
    public String getName() {
        return nickname;
    }
}
