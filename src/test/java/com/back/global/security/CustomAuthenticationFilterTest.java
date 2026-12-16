package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import com.back.standard.util.Ut;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CustomAuthenticationFilter} 가 인증 결과를 시큐리티에게 알리는지 확인한다. (114강~, 강의에 없는 테스트)
 *
 * <p>왜 MockMvc 가 아니라 필터를 직접 실행하나: 요청이 끝나면 시큐리티({@code SecurityContextHolderFilter})가
 * {@link SecurityContextHolder} 를 비운다. 그래서 응답을 받은 뒤에는 "요청 처리 중에 누가 적혀 있었는지" 볼 수 없다.
 * → 필터의 "다음 필터" 자리에 그 순간의 컨텍스트를 기록하는 람다를 넣는다. (= 필터 바로 뒤에 선 인가 필터가 보게 될 것)
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class CustomAuthenticationFilterTest {
    @Autowired
    private CustomAuthenticationFilter customAuthenticationFilter;
    @Autowired
    private MemberService memberService;
    @Autowired
    private Rq rq; // 123강: 필터가 SecurityContext 에 적은 회원을 복원해 주는 곳 (122강에는 회원을 직접 담아 두었다)
    @Value("${custom.jwt.secretKey}")
    private String jwtSecretKey;
    @Autowired
    private ObjectMapper objectMapper; // 125강: 응답 JSON 을 "파싱" 해 보려고. 스프링 부트가 만들어 둔 Jackson 객체

    @AfterEach
    void tearDown() {
        // 실제 요청이라면 SecurityContextHolderFilter 가 할 정리. 직접 실행했으니 직접 비운다
        // (안 비우면 같은 스레드에서 도는 다음 테스트에 인증 정보가 남는다 — 컨텍스트는 스레드별 저장소)
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    /**
     * 필터를 한 번 실행하고, 다음 필터로 넘어가는 순간의 {@link Authentication} 을 돌려준다. (없으면 null)
     * 필터가 요청을 막으면(다음 필터로 안 넘기면) 테스트 실패.
     */
    private Authentication runFilter(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        // 필터가 쓰는 Rq 는 "현재 요청" 프록시를 통해 요청·응답에 접근한다 → 현재 요청으로 등록해 둔다
        // (실제 서버·MockMvc 에서는 스프링이 해 주는 일)
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        AtomicBoolean passed = new AtomicBoolean(false);
        AtomicReference<Authentication> seen = new AtomicReference<>();
        FilterChain next = (req, res) -> {
            passed.set(true);
            seen.set(SecurityContextHolder.getContext().getAuthentication());
        };

        customAuthenticationFilter.doFilter(request, response, next);

        assertThat(passed).as("필터가 다음 필터로 넘겼다").isTrue();
        return seen.get();
    }

    @Test
    @DisplayName("올바른 apiKey → 다음 필터에서 SecurityContext 에 인증된 사용자(username)가 있다 (114강)")
    void t1() throws Exception {
        String apiKey = memberService.findByUsername("user1").get().getApiKey();

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        request.addHeader("Authorization", "Bearer " + apiKey);

        Authentication authentication = runFilter(request);

        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getPrincipal()).isInstanceOf(UserDetails.class);
        assertThat(((UserDetails) authentication.getPrincipal()).getUsername()).isEqualTo("user1");
    }

    @Test
    @DisplayName("인증 정보 없는 요청 → 필터는 통과시키지만 SecurityContext 는 비어 있다 = 시큐리티 입장에서 익명 (110·114강)")
    void t2() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/posts");

        Authentication authentication = runFilter(request);

        assertThat(authentication).isNull();
    }

    @Test
    @DisplayName("principal 은 SecurityUser — 시큐리티 User 에 없는 회원 id·name 도 담는다 (115강)")
    void t3() throws Exception {
        Member user1 = memberService.findByUsername("user1").get();

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        request.addHeader("Authorization", "Bearer " + user1.getApiKey());

        Authentication authentication = runFilter(request);

        assertThat(authentication.getPrincipal()).isInstanceOf(SecurityUser.class);
        SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
        assertThat(securityUser.getId()).isEqualTo(user1.getId());
        assertThat(securityUser.getUsername()).isEqualTo("user1");
        assertThat(securityUser.getName()).isEqualTo(user1.getName());
        // 비밀번호는 담지 않는다 — 시큐리티가 이걸로 인증하는 게 아니다 (116강)
        assertThat(securityUser.getPassword()).isEmpty();
    }

    @Test
    @DisplayName("accessToken 으로 인증해도(DB 조회 없음) id·name 이 채워진다 — 토큰 payload 의 값 (84·86·115강)")
    void t4() throws Exception {
        Member user1 = memberService.findByUsername("user1").get();
        String accessToken = memberService.genAccessToken(user1);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        request.addHeader("Authorization", "Bearer " + user1.getApiKey() + " " + accessToken);

        SecurityUser securityUser = (SecurityUser) runFilter(request).getPrincipal();

        assertThat(securityUser.getId()).isEqualTo(user1.getId());
        assertThat(securityUser.getName()).isEqualTo(user1.getName());
    }

    @Test
    @DisplayName("관리자(admin)는 ROLE_ADMIN 권한, 일반 회원(user1)은 권한 없음 (118강)")
    void t5() throws Exception {
        MockHttpServletRequest adminRequest = new MockHttpServletRequest("GET", "/api/v1/adm/members");
        adminRequest.addHeader("Authorization", "Bearer " + memberService.findByUsername("admin").get().getApiKey());

        assertThat(runFilter(adminRequest).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");

        SecurityContextHolder.clearContext(); // 같은 테스트 안에서 두 번째 요청 — 실제 요청 사이처럼 비운다

        MockHttpServletRequest userRequest = new MockHttpServletRequest("GET", "/api/v1/adm/members");
        userRequest.addHeader("Authorization", "Bearer " + memberService.findByUsername("user1").get().getApiKey());

        assertThat(runFilter(userRequest).getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("accessToken 으로 인증한 관리자도 ROLE_ADMIN — 토큰의 username 으로 isAdmin() 판단 (118강)")
    void t6() throws Exception {
        Member admin = memberService.findByUsername("admin").get();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/adm/members");
        request.addHeader("Authorization", "Bearer " + admin.getApiKey() + " " + memberService.genAccessToken(admin));

        assertThat(runFilter(request).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    /** 필터를 실행하고, 다음 필터로 넘어가는 순간(= 컨트롤러 직전) {@code rq.getActor()} 가 돌려주는 회원 */
    private Member actorSeenAfterFilter(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        AtomicReference<Member> seen = new AtomicReference<>();
        customAuthenticationFilter.doFilter(request, response, (req, res) -> seen.set(rq.getActor()));

        return seen.get();
    }

    @Test
    @DisplayName("필터가 시큐리티에 적은 회원을 rq.getActor() 가 복원한다 — apiKey 로 인증해도 결과는 사본 (122~123강)")
    void t7() throws Exception {
        Member user1 = memberService.findByUsername("user1").get();

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        request.addHeader("Authorization", "Bearer " + user1.getApiKey());

        Member actor = actorSeenAfterFilter(request);

        assertThat(actor.getId()).isEqualTo(user1.getId());
        assertThat(actor.getUsername()).isEqualTo("user1");
        assertThat(actor.getName()).isEqualTo(user1.getName());
        // 122강에는 필터가 DB 에서 읽은 회원 객체 자체가 넘어왔다(apiKey 도 채워짐).
        // 123강: SecurityUser(id·username·name)로부터 새로 만든 사본 → DB 에만 있는 값은 비어 있다
        assertThat(actor).isNotSameAs(user1);
        assertThat(actor.getApiKey()).isNull();
    }

    @Test
    @DisplayName("유효한 accessToken 이면 DB 에 없는 회원이라도 인증된다 = DB 를 조회하지 않았다는 증거 (84강, 085 에서 RqTest 에서 옮김)")
    void t8() throws Exception {
        // 우리 시크릿으로 서명했지만 DB 에는 없는 회원(id 999999)의 토큰. 서명이 맞으니 "믿을 수 있는" payload 다 (76강)
        String ghostAccessToken = Ut.jwt.toString(jwtSecretKey, 60, Map.of("id", 999999, "username", "ghost", "name", "유령"));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        // apiKey 자리도 아무 값 — 토큰이 유효하면 apiKey 는 DB 로 확인하지 않는다 (81강)
        request.addHeader("Authorization", "Bearer wrong-api-key " + ghostAccessToken);

        Member actor = actorSeenAfterFilter(request);

        assertThat(actor.getId()).isEqualTo(999999);
        assertThat(actor.getUsername()).isEqualTo("ghost");
        assertThat(actor.getName()).isEqualTo("유령"); // 86강: name 도 토큰에서
        // DB 에서 왔다면 채워져 있을 값들이 비어 있다 → payload 만으로 만든 "신분증 사본"
        assertThat(actor.getCreateDate()).isNull();
        assertThat(actor.getApiKey()).isNull();
        assertThat(memberService.findById(999999)).isEmpty();
    }

    @Test
    @DisplayName("인증 정보 없는 요청이면 rq.getActor() 는 null (122~123강)")
    void t9() throws Exception {
        assertThat(actorSeenAfterFilter(new MockHttpServletRequest("GET", "/api/v1/posts"))).isNull();
    }

    // ===== 125강: 오류 JSON 은 Jackson 으로 =====

    @Test
    @DisplayName("필터의 오류 JSON = RsData 를 Jackson 으로 직렬화한 것 — 컨트롤러 오류 응답처럼 data(null) 키도 있다 (125강)")
    void t10() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/members/me");
        request.addHeader("Authorization", "key"); // Bearer 형식 아님 → 401-2 (강사 125 의 테스트와 같은 상황)
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        customAuthenticationFilter.doFilter(request, response, (req, res) -> {});

        assertThat(response.getStatus()).isEqualTo(401);
        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertThat(body.get("resultCode").asString()).isEqualTo("401-2");
        assertThat(body.get("msg").asString()).isEqualTo("Authorization 헤더가 Bearer 형식이 아닙니다.");
        // 091 까지는 문자열 템플릿이라 resultCode·msg 두 키뿐이었다
        assertThat(body.has("data")).isTrue();
        assertThat(body.get("data").isNull()).isTrue();
        // statusCode 는 @JsonIgnore — HTTP 상태로 이미 전달된다
        assertThat(body.has("statusCode")).isFalse();
    }

    @Test
    @DisplayName("msg 에 따옴표·역슬래시·줄바꿈이 있어도 올바른 JSON — 문자열 템플릿은 이스케이프를 하지 않아 깨졌다 (125강)")
    void t11() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        String trickyMsg = "\"admin\" 은 C:\\temp 에\n없습니다.";

        // private 메서드지만 "오류 응답을 쓰는 부분" 만 따로 확인하려고 리플렉션으로 부른다 (지금 필터가 던지는 msg 에는 따옴표가 없다)
        ReflectionTestUtils.invokeMethod(customAuthenticationFilter, "writeErrorResponse", response, new RsData<Void>("401-9", trickyMsg));

        // 파싱이 되고(= 올바른 JSON), 원래 문자열이 그대로 돌아와야 한다
        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertThat(body.get("msg").asString()).isEqualTo(trickyMsg);
    }
}
