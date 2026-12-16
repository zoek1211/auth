package com.back.global.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * {@link SecurityConfig} 가 시큐리티 기본 동작을 어떻게 바꿨는지 확인한다. (97강, 강의에 없는 테스트)
 *
 * <p>{@code @AutoConfigureMockMvc} 는 시큐리티 필터 체인도 MockMvc 에 끼워 넣는다 → 실제 요청과 같은 필터를 지난다.
 * (그래서 의존성만 넣었을 때 기존 테스트 76개가 401·302 로 실패했다)
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(OutputCaptureExtension.class) // 105강: 콘솔 출력(로그)을 테스트에서 읽기 위해
public class SecurityConfigTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private FilterChainProxy filterChainProxy; // 시큐리티 필터 체인들을 담은 진짜 서블릿 필터

    @Test
    @DisplayName("인증 정보 없이 공개 API → 200 (시큐리티 기본값이면 401) — permitAll")
    void t1() throws Exception {
        mvc
                .perform(get("/api/v1/posts"))
                .andDo(print())
                .andExpect(status().isOk())
                // 기본 설정이라면 붙었을 HTTP Basic 요구 헤더가 없다
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    @Test
    @DisplayName("CSRF 토큰 없이 POST(로그인) → 200 (CSRF 를 켜 두면 403) — csrf disable, 98강")
    void t2() throws Exception {
        mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("응답 헤더 X-Frame-Options: SAMEORIGIN (기본값 DENY 면 H2 콘솔 iframe 이 안 그려진다)")
    void t3() throws Exception {
        mvc
                .perform(get("/api/v1/posts"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"));
    }

    // ===== 105강: CustomAuthenticationFilter =====

    @Test
    @DisplayName("시큐리티 필터 체인에 CustomAuthenticationFilter 가 있고, 보안 컨텍스트 준비 뒤·인가 판단 앞에 있다 (105강)")
    void t4() {
        // SecurityConfig 의 filterChain 빈 하나 → 체인 하나. 그 안의 필터 순서를 꺼낸다
        List<Filter> filters = filterChainProxy.getFilterChains().getFirst().getFilters();
        List<Class<?>> types = filters.stream().<Class<?>>map(Object::getClass).toList();

        int custom = types.indexOf(CustomAuthenticationFilter.class);
        assertThat(custom).isNotNegative();
        // addFilterBefore(…, UsernamePasswordAuthenticationFilter.class) 의 결과:
        // 이 체인에는 폼 로그인이 없어 UsernamePasswordAuthenticationFilter 자체는 없지만, 그 "자리" 에 들어간다
        assertThat(custom).isGreaterThan(types.indexOf(SecurityContextHolderFilter.class)); // 보안 컨텍스트 준비 뒤
        assertThat(custom).isLessThan(types.indexOf(AuthorizationFilter.class));           // "들어갈 수 있나" 판단 앞
    }

    @Test
    @DisplayName("요청마다 DEBUG 로그 \"Processing request for {URI}\" 가 딱 한 번 (105~106강, OncePerRequestFilter)")
    void t5(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/posts/1"));

        // com.back: DEBUG 설정이 없으면(부트 기본 INFO) 출력되지 않는다
        String log = "Processing request for /api/v1/posts/1";
        assertThat(output.getOut()).contains(log);
        // @Component 라서 일반 서블릿 필터로도 등록되지만, OncePerRequestFilter 가 두 번째 실행을 건너뛴다
        assertThat(output.getOut().split(log, -1).length - 1).isEqualTo(1);
    }

    @Test
    @DisplayName("필터가 Authorization 헤더 \"Bearer {apiKey} {accessToken}\" 에서 둘을 꺼낸다 (108강)")
    void t6(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/posts/1").header("Authorization", "Bearer user1 some.jwt.token"));

        assertThat(output.getOut()).contains("apiKey : user1");
        assertThat(output.getOut()).contains("accessToken : some.jwt.token");
    }

    @Test
    @DisplayName("헤더가 없으면 필터가 쿠키 apiKey·accessToken 에서 꺼낸다 (108강)")
    void t7(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/posts/1")
                .cookie(new Cookie("apiKey", "user2"), new Cookie("accessToken", "cookie.jwt.token")));

        assertThat(output.getOut()).contains("apiKey : user2");
        assertThat(output.getOut()).contains("accessToken : cookie.jwt.token");
    }

    @Test
    @DisplayName("API 가 아닌 요청, 로그인·로그아웃·가입은 필터가 인증 정보를 읽지 않고 통과 (108강)")
    void t8(CapturedOutput output) throws Exception {
        mvc.perform(get("/swagger-ui/index.html").header("Authorization", "Bearer user1"));
        // 로그인: 쿠키에 쓰레기 값이 남아 있어도 필터는 건드리지 않는다 → 결과는 컨트롤러가 정한다
        mvc.perform(post("/api/v1/members/login")
                        .cookie(new Cookie("apiKey", "wrong"), new Cookie("accessToken", "expired"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "user1", "password": "1234"}
                                """))
                .andExpect(status().isOk());
        // 가입 URL 은 강사 코드의 /api/v1/members/join 이 아니라 실제 URL POST /api/v1/members
        mvc.perform(post("/api/v1/members")
                        .header("Authorization", "Bearer wrong")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "filterJoin", "password": "1234", "nickname": "필터가입"}
                                """))
                .andExpect(status().isCreated());

        assertThat(output.getOut()).contains("Processing request for /api/v1/members/login");
        assertThat(output.getOut()).contains("Processing request for /api/v1/members");
        assertThat(output.getOut()).doesNotContain("apiKey :");
    }

    @Test
    @DisplayName("Bearer 형식이 아닌 헤더 → 필터가 401-2 를 직접 응답, 컨트롤러까지 가지 않는다 (112강. 071~072 에서는 Rq 가 응답)")
    void t9() throws Exception {
        mvc.perform(get("/api/v1/members/me").header("Authorization", "user1"))
                .andExpect(result -> assertThat(result.getHandler()).isNull()) // DispatcherServlet 에 도착하지 않았다
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(jsonPath("$.msg").value("Authorization 헤더가 Bearer 형식이 아닙니다."));
    }

    @Test
    @DisplayName("인증 정보가 하나도 없는 요청은 필터가 막지 않는다 — 공개 API 는 200, 로그인 필요 API 는 그 뒤의 시큐리티 인가가 401-1 (110강, 120강)")
    void t10(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/posts/1"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "제목", "content": "내용"}
                                """))
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"));

        // 두 요청 모두 필터는 "인증 정보 없음" 으로 통과시켰다.
        // 401-1 은 072~083 에는 컨트롤러(Rq.getActor)가, 120강부터는 필터 뒤의 시큐리티 인가(AuthorizationFilter → EntryPoint)가 낸다.
        // "신분증 확인(필터)" 과 "입장 결정(인가)" 의 역할 분리가 완성됐다
        assertThat(output.getOut().split("인증 정보 없음", -1).length - 1).isEqualTo(2);
    }

    @Test
    @DisplayName("없는 apiKey → 필터가 401-3 JSON 을 UTF-8 로 직접 응답, 컨트롤러는 실행되지 않는다 (111~112강)")
    void t11() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/members/me").header("Authorization", "Bearer wrong-api-key"))
                .andExpect(result1 -> assertThat(result1.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                // 강사 코드는 application/json 만 지정. 문자셋이 없으면 서블릿 기본(ISO-8859-1)이라 한글 msg 가 ? 로 깨진다
                .andExpect(header().string("Content-Type", "application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andReturn();

        // jsonPath 는 문자셋을 알아서 맞춰 읽으므로, 실제로 내려간 바이트를 UTF-8 로 읽어 한글을 따로 확인한다
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("API 키가 유효하지 않습니다.");
    }

    @Test
    @DisplayName("올바른 apiKey → 필터 인증 성공 후 컨트롤러까지 간다 (111강)")
    void t12(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/members/me").header("Authorization", "Bearer user1"))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user1"));

        assertThat(output.getOut()).contains("인증 성공 : user1");
    }

    @Test
    @DisplayName("apiKey 없이 무효 accessToken 만 → 112강부터 필터가 401-3 (071 까지는 Rq 의 401-1, 강사 코드에 맞춤)")
    void t13() throws Exception {
        // 필터는 "무효 토큰 → apiKey 로 확인" 을 apiKey 가 빈 값인지 따지지 않고 한다 → findByApiKey("") 실패 → 401-3
        // (Rq.getActor 는 apiKey 빈 값을 먼저 401-1 로 막았지만, 필터가 먼저 실행되므로 Rq 까지 오지 않는다)
        mvc.perform(get("/api/v1/members/me").cookie(new Cookie("accessToken", "invalid.token.value")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"));
    }

    @Test
    @DisplayName("무효 accessToken + 올바른 apiKey → 필터만 재발급, Set-Cookie accessToken 은 1개이고 응답 헤더와 같은 새 토큰 (111강 → 122강에서 중복 해결)")
    void t14(CapturedOutput output) throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/members/me")
                        .cookie(new Cookie("apiKey", "user1"), new Cookie("accessToken", "expired.or.forged")))
                .andExpect(status().isOk())
                .andReturn();

        // 111~121강: 필터(111강)와 Rq.getActor()(88강)가 각각 Set-Cookie 를 추가해 2개였다 (브라우저는 마지막 값을 씀)
        // 122강: Rq 의 인증이 사라져 재발급은 필터 한 곳에서만 → 1개
        Cookie[] accessTokenCookies = Arrays.stream(result.getResponse().getCookies())
                .filter(cookie -> cookie.getName().equals("accessToken"))
                .toArray(Cookie[]::new);
        assertThat(accessTokenCookies).hasSize(1);
        String newAccessToken = accessTokenCookies[0].getValue();
        assertThat(newAccessToken).isNotBlank();
        // 헤더 방식 클라이언트를 위한 응답 헤더도 같은 새 토큰
        assertThat(result.getResponse().getHeader("Authorization")).isEqualTo(newAccessToken);
        // 인증 로그도 한 번 (Rq 는 더 이상 인증하지 않는다)
        assertThat(output.getOut().split("인증 성공 : user1", -1).length - 1).isEqualTo(1);
    }

    @Test
    @DisplayName("시큐리티가 막은 응답도 RsData 모양 JSON, UTF-8 — 인증 없음 401-1 (EntryPoint), 권한 없음 403-1 (AccessDeniedHandler) (119-3)")
    void t15() throws Exception {
        MvcResult anonymous = mvc.perform(get("/api/v1/adm/members"))
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", "application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andReturn();
        // 실제로 내려간 바이트를 UTF-8 로 읽어 한글이 깨지지 않았는지 (t11 과 같은 방법)
        assertThat(anonymous.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("로그인 후 이용해주세요.");

        MvcResult notAdmin = mvc.perform(get("/api/v1/adm/members").header("Authorization", "Bearer user1"))
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Type", "application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andReturn();
        assertThat(notAdmin.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("권한이 없습니다.");
        // 참고: 익명 요청에 JSESSIONID 쿠키가 생기는 것(RequestCache 가 요청을 세션에 저장)은 EntryPoint 를 바꿔도 그대로다.
        // 응답 모양과는 별개의 동작이고 강의 범위 밖이라 여기서는 다루지 않는다 (README 082)
    }

    @Test
    @DisplayName("비로그인: 공개 API(글·댓글 조회, 가입, Swagger)는 시큐리티가 막지 않는다 — 컨트롤러까지 간다 (120강)")
    void t16() throws Exception {
        // 조회 4종 (GET 만 permitAll)
        for (String url : List.of("/api/v1/posts", "/api/v1/posts/1", "/api/v1/posts/1/comments", "/api/v1/posts/1/comments/1")) {
            mvc.perform(get(url))
                    .andExpect(result -> assertThat(result.getHandler()).as(url).isNotNull())
                    .andExpect(status().isOk());
        }

        // 가입 (POST /api/*/members 만 permitAll)
        mvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "newUser120", "password": "1234", "nickname": "새회원"}
                                """))
                .andExpect(handler().methodName("join"))
                .andExpect(status().isCreated());

        // API 가 아닌 것 (anyRequest().permitAll())
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("비로그인: 같은 URL 이라도 GET 이 아니면, 그리고 그 밖의 API 는 시큐리티가 401-1 — 컨트롤러에 가지 않는다 (120강)")
    void t17() throws Exception {
        List<MockHttpServletRequestBuilder> requests = List.of(
                put("/api/v1/posts/1"),               // 같은 URL, 다른 메서드 → GET 규칙에 안 맞음
                delete("/api/v1/posts/1"),
                post("/api/v1/posts/1/comments"),
                get("/api/v1/members/me"),            // 내 정보
                get("/api/v1/posts/abc")              // {id:\\d+} — 숫자가 아니면 공개 규칙에 안 맞는다 → 나머지 /api/*/** 로
        );

        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request)
                    .andExpect(result -> assertThat(result.getHandler()).isNull())
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.resultCode").value("401-1"));
        }
    }

    @Test
    @DisplayName("EntryPoint·AccessDeniedHandler 의 JSON 도 Jackson 이 RsData 를 직렬화한 모양 — data(null) 키까지 컨트롤러 오류와 같다 (125-3)")
    void t18() throws Exception {
        // 092 의 필터 오류 JSON 과 같은 확인. 093 전에는 템플릿이라 data 키가 없었다
        mvc.perform(get("/api/v1/adm/members"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasKey("data")))
                .andExpect(jsonPath("$.data").isEmpty()) // null
                .andExpect(jsonPath("$.statusCode").doesNotExist());

        mvc.perform(get("/api/v1/adm/members").header("Authorization", "Bearer user1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasKey("data")))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.statusCode").doesNotExist());
    }

    @Test
    @DisplayName("시큐리티 기본 로그아웃(/logout)이 꺼져 있다 — 우리 로그아웃은 DELETE /api/v1/members/logout 하나 (129강)")
    void t19() throws Exception {
        // 129강 전: 시큐리티의 LogoutFilter 가 /logout 을 가로채 302 → /login?logout (있지도 않은 로그인 페이지)
        // CSRF 를 꺼 두면(98강) GET 으로도 동작했다
        for (var request : List.of(get("/logout"), post("/logout"))) {
            mvc.perform(request)
                    .andExpect(status().isNotFound())               // 이제 아무도 처리하지 않는 URL
                    .andExpect(header().doesNotExist("Location"));
        }
    }

    @Test
    @DisplayName("HTTP Basic 인증(Authorization: Basic ...)은 쓰지 않는다 — 필터가 Bearer 형식이 아니라고 401-2 (129강)")
    void t20() throws Exception {
        // "user1:1234" 를 Base64 로 → 시큐리티의 HTTP Basic 이 켜져 있었다면 아이디·비밀번호 인증을 시도했을 헤더
        String basic = "Basic " + java.util.Base64.getEncoder().encodeToString("user1:1234".getBytes());

        mvc.perform(get("/api/v1/members/me").header("Authorization", basic))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(header().doesNotExist("WWW-Authenticate")); // Basic 이 켜져 있으면 브라우저에 로그인 창을 띄우라는 헤더
    }

    @Test
    @DisplayName("남은 문제: sessionManagement 를 꺼도 익명 요청이 막히면 세션(JSESSIONID)이 생긴다 — RequestCache 의 일 (129강에서 확인)")
    void t21() throws Exception {
        // 시큐리티는 인증이 필요한 곳에서 막을 때 "로그인 후 돌아올 원래 요청" 을 세션에 저장해 둔다(RequestCache, 폼 로그인용 기능).
        // sessionManagement 는 세션 "관리"(고정 공격 방어 등)를 끄는 것이지 세션 사용 자체를 막지 않는다
        MvcResult result = mvc.perform(get("/api/v1/members/me"))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNotNull(); // 세션이 만들어졌다 (강사 코드도 같음, 강의 범위 밖이라 그대로 둔다)
    }
}
