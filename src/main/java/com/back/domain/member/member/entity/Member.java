package com.back.domain.member.member.entity;

import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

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
 */
@Entity
@Getter
@NoArgsConstructor // JPA 는 리플렉션으로 엔티티를 만들기 때문에 기본 생성자가 필요하다.
public class Member extends BaseEntity {
    // 로그인 아이디. 같은 username 이 둘이면 "누구인지" 특정할 수 없으므로 DB 차원에서 중복을 막는다. (14강)
    @Column(unique = true)
    private String username;
    private String password; // 104강부터 BCrypt 해시 (MemberService.join 에서 암호화). 평문은 어디에도 저장하지 않는다
    private String nickname; // 화면에 보여줄 이름

    /**
     * API 호출용 인증 키. (14강)
     *
     * <p><b>왜 username/password 대신 apiKey 인가?</b> (13강 총정리)
     * <ul>
     *   <li>매 요청마다 개인정보(username/password)가 네트워크를 타는 것은 위험하다.</li>
     *   <li>클라이언트(앱/브라우저)가 username/password 를 저장하고 있는 것도 위험하다.</li>
     *   <li>apiKey 는 그 자체로 개인정보가 아니고, 유출돼도 비밀번호보다 피해가 작다.
     *       (다른 사이트에서 같은 비밀번호를 쓰는 경우 등) — 단, 탈취가 더 어려워지는 건 아니다. (16강)</li>
     * </ul>
     *
     * <p>apiKey 하나로 회원을 특정해야 하므로 unique.
     */
    @Column(unique = true)
    private String apiKey;

    /**
     * 액세스 토큰(JWT) payload 로 만드는 회원. <b>DB 를 거치지 않는다.</b> (84강, 86강에서 name 추가)
     *
     * <p>검증에 성공한 토큰의 {@code id}·{@code username} 은 우리 시크릿 키로 서명된 값이라 믿을 수 있다(76강).
     * 그래서 {@code findById} 로 SELECT 하지 않고 바로 객체를 만든다 → 인증에 SQL 0회.
     *
     * <p>주의: JPA 가 관리하는 엔티티(영속 상태)가 아니라 "신분증 사본" 이다.
     * <ul>
     *   <li>{@code id}, {@code username}, {@code name} 외의 필드(createDate, apiKey 등)는 비어 있다 → 87강의 문제</li>
     *   <li>글 작성자 등 연관관계로 넘기면 Hibernate 는 id 가 있는 "준영속(detached)" 객체로 보고 FK(author_id)만 저장한다</li>
     * </ul>
     */
    public Member(int id, String username, String name) {
        setId(id); // 084-2: 부모의 id 를 직접 건드리지 않고 protected 세터로
        this.username = username;
        setName(name); // 86강: 토큰의 name 으로 → 글 작성 응답의 작성자 이름이 DB 없이 채워진다
    }

    public Member(String username, String password, String nickname) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;
        // 회원이 만들어질 때 apiKey 를 발급한다.
        // UUID: 36자 랜덤 문자열 (예: "3f2b8c1e-....") — 추측하기 사실상 불가능하다.
        // 단점: 사람이 외워서 쓰기 어렵다 (17강) → 후속 강의에서 "로그인하면 apiKey 를 받는" 구조로 개선
        this.apiKey = UUID.randomUUID().toString();
    }

    /**
     * 화면/응답에 노출할 "이름".
     * 지금은 nickname 을 그대로 쓰지만, 이름 표시 규칙이 바뀌어도 호출하는 쪽은 그대로 두기 위해 한 번 감싼다.
     */
    public String getName() {
        return nickname;
    }

    /**
     * "이름" 을 바꾼다. (86강) {@link #getName()} 의 짝 — 이름이 nickname 에 저장된다는 사실을 이 두 메서드만 안다.
     * 지금은 토큰으로 회원 객체를 만들 때만 쓴다.
     */
    public void setName(String name) {
        this.nickname = name;
    }

    /**
     * apiKey 를 바꾼다. (53강)
     *
     * <p>지금은 샘플 회원의 apiKey 를 username 과 같게 만들 때만 쓴다 → {@code BaseInitData}.
     * 세터({@code @Setter}) 대신 이름 있는 메서드로 둔다: "apiKey 는 아무 데서나 바꾸는 값이 아니다"가 코드에 드러나고,
     * 호출하는 곳을 검색하기 쉽다.
     */
    public void modifyApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    /**
     * 관리자인가? (93강)
     *
     * <p>아직 권한(role) 컬럼이 없어서 username 으로 정한다: {@code system}, {@code admin}.
     * 규칙을 엔티티 한 곳에 두면, 나중에 권한 컬럼이 생겨도 이 메서드만 바꾸면 된다(부르는 쪽은 그대로).
     * 토큰으로 만든 회원 객체(84강)도 username 은 있으므로 DB 조회 없이 판단할 수 있다.
     */
    public boolean isAdmin() {
        if ("system".equals(username)) return true; // 상수를 앞에: username 이 null 이어도 NPE 없음
        if ("admin".equals(username)) return true;

        return false;
    }

    /**
     * 시큐리티에게 알려 줄 이 회원의 권한 목록. (130-2, 118강에 필터 안에 있던 규칙을 엔티티로)
     *
     * <p>권한이 필요한 곳이 두 군데가 됐다: 필터(실제 요청)와 {@code CustomUserDetailsService}(테스트의 {@code @WithUserDetails}).
     * 둘이 각자 "관리자면 ROLE_ADMIN" 을 쓰면 언젠가 어긋난다 → 회원이 스스로 답하게 한다 ({@link #isAdmin()} 과 같은 이유).
     *
     * <p>이름이 get 으로 시작해도 JPA 컬럼이 아니다: 이 엔티티는 필드에 {@code @Id} 가 있어(BaseEntity) 필드 접근 방식이라 게터는 매핑에 쓰이지 않는다.
     */
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return getAuthoritiesAsStringList()
                .stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    /** 권한 이름 목록. "ROLE_" 접두사 = 역할이라는 시큐리티의 이름 규칙 — hasRole("ADMIN") 은 "ROLE_ADMIN" 을 찾는다 (118~119강) */
    private List<String> getAuthoritiesAsStringList() {
        List<String> authorities = new ArrayList<>();

        if (isAdmin())
            authorities.add("ROLE_ADMIN");

        return authorities;
    }
}
