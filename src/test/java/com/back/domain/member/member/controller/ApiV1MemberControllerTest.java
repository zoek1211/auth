package com.back.domain.member.member.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.standard.util.Ut;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 회원 API 통합 테스트. (18강~)
 * 강사 테스트(성공 케이스)에 더해 실패 케이스까지 고정한다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional // 테스트마다 롤백 → 가입한 회원이 다른 테스트에 남지 않는다.
public class ApiV1MemberControllerTest {
    @Autowired
    private MemberService memberService;
    @Autowired
    private MockMvc mvc;
    // 74강: 로그인 응답의 accessToken 이 "우리 키로 서명한, 이 회원의 토큰"인지 확인할 때
    @Value("${custom.jwt.secretKey}")
    private String jwtSecretKey;

    @Test
    @DisplayName("회원가입")
    void t1() throws Exception {
        long memberCountBefore = memberService.count();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "usernew",
                                            "password": "1234",
                                            "nickname": "무명"
                                        }
                                        """)
                )
                .andDo(print());

        Member member = memberService.findByUsername("usernew").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("join"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.id").value(member.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.name").value("무명"))
                // 최소공개원칙: 아이디·비밀번호·apiKey 는 응답에 없다.
                .andExpect(jsonPath("$.data.username").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.apiKey").doesNotExist());

        assertThat(memberService.count()).isEqualTo(memberCountBefore + 1);
    }

    @Test
    @DisplayName("회원가입, 이미 존재하는 username → 409-1")
    void t2() throws Exception {
        long memberCountBefore = memberService.count();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "1234",
                                            "nickname": "가짜유저1"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().methodName("join"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.resultCode").value("409-1"))
                .andExpect(jsonPath("$.msg").value("이미 존재하는 아이디입니다."));

        assertThat(memberService.count()).isEqualTo(memberCountBefore); // 회원이 늘지 않았다.
    }

    @Test
    @DisplayName("회원가입, 필수값 누락/길이 오류 → 400-1")
    void t3() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "a",
                                            "password": "",
                                            "nickname": "무명"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                // 여러 개가 실패하면 정렬 후 줄바꿈으로 이어진다 (GlobalExceptionHandler)
                .andExpect(jsonPath("$.msg").value("""
                        password-NotBlank-must not be blank
                        password-Size-size must be between 2 and 30
                        username-Size-size must be between 2 and 30
                        """.stripTrailing()));
    }

    @Test
    @DisplayName("로그인 → 200-1, 응답에 회원 정보(item)와 apiKey (20강) + apiKey 쿠키 Path=/, HttpOnly (48~49강) + accessToken 본문·쿠키 (74강) + Domain·Secure·SameSite=Strict·1년 (131강)")
    void t4() throws Exception {
        ResultActions resultActions = mvc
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
                .andDo(print());

        Member member = memberService.findByUsername("user1").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.item.id").value(member.getId()))
                .andExpect(jsonPath("$.data.item.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.name").value("유저1"))
                .andExpect(jsonPath("$.data.item.apiKey").doesNotExist()) // 신분증은 item 이 아니라 바깥 apiKey 로만
                .andExpect(jsonPath("$.data.apiKey").value(member.getApiKey()))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty()) // 74강
                // 48강: 응답에 apiKey 쿠키 (Set-Cookie 헤더)
                .andExpect(
                        result -> {
                            Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                            assertThat(apiKeyCookie).isNotNull();
                            assertThat(apiKeyCookie.getValue()).isEqualTo(member.getApiKey());

                            // 49강 (48강에는 null / false 였다)
                            // - Path=/ → 이 사이트의 모든 요청(/api/v1/posts 등)에 쿠키가 동행 (50강)
                            // - HttpOnly → 자바스크립트(document.cookie)로 못 읽는다 → XSS 로 탈취 불가
                            assertThat(apiKeyCookie.getPath()).isEqualTo("/");
                            assertThat(apiKeyCookie.isHttpOnly()).isTrue();

                            // 74강: accessToken 쿠키도 같은 규칙
                            // (강사 074 는 마지막 줄에서 apiKeyCookie.isHttpOnly() 를 다시 검사한다 — accessTokenCookie 로 바로잡음)
                            Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                            assertThat(accessTokenCookie.getValue()).isNotBlank();
                            assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                            assertThat(accessTokenCookie.isHttpOnly()).isTrue();

                            // 131강: 두 쿠키 모두 Domain=localhost, Secure, SameSite=Strict, 수명 1년 (100 까지는 세션 쿠키)
                            for (Cookie cookie : List.of(apiKeyCookie, accessTokenCookie)) {
                                assertThat(cookie.getDomain()).isEqualTo("localhost");
                                assertThat(cookie.getSecure()).isTrue();
                                assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
                                assertThat(cookie.getMaxAge()).isEqualTo(60 * 60 * 24 * 365);
                            }
                            // 브라우저가 받는 Set-Cookie 헤더 문자열에도 속성이 실린다.
                            // 함정: MockMvc 의 가짜 응답(MockHttpServletResponse)은 이 문자열에 SameSite 를 쓰지 않는다 → 위의 쿠키 객체로 확인.
                            // 실제 톰캣은 "...; Secure; HttpOnly; SameSite=Strict" 로 보낸다 (README 101 curl 캡처)
                            assertThat(result.getResponse().getHeaders("Set-Cookie"))
                                    .allSatisfy(header -> assertThat(header).contains("Secure", "Domain=localhost", "Max-Age=31536000"));

                            // 본문과 쿠키의 토큰은 같은 것이고, 우리 키로 서명된 user1 의 토큰이다 (강의에 없음)
                            String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
                            assertThat(accessTokenCookie.getValue()).isEqualTo(accessToken);
                            assertThat(Ut.jwt.payload(jwtSecretKey, accessToken))
                                    .containsAllEntriesOf(Map.of("id", member.getId(), "username", member.getUsername()));
                        }
                );
    }

    @Test
    @DisplayName("로그인, 존재하지 않는 username → 401-1, 쿠키 없음")
    void t5() throws Exception {
        mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "nouser",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("존재하지 않는 아이디입니다."))
                .andExpect(jsonPath("$.data").doesNotExist()) // 실패하면 apiKey 를 절대 주지 않는다.
                .andExpect(cookie().doesNotExist("apiKey")) // 48강: 쿠키도 마찬가지
                .andExpect(cookie().doesNotExist("accessToken")); // 74강
    }

    @Test
    @DisplayName("로그인, 비밀번호 불일치 → 401-1, 쿠키 없음 (104강부터 401-1, 그 전에는 401-2)")
    void t6() throws Exception {
        mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "wrong"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                // 104강: 비교가 MemberService.checkPassword 로 옮겨지면서 강사 코드의 resultCode 가 401-1
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("비밀번호가 일치하지 않습니다."))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(cookie().doesNotExist("apiKey")) // 48강: 비밀번호가 틀리면 쿠키도 없다
                .andExpect(cookie().doesNotExist("accessToken")); // 74강
    }

    @Test
    @DisplayName("가입 → 로그인 → 받은 apiKey 로 글 작성: 전체 흐름 (강의에 없음)")
    void t7() throws Exception {
        // 1) 가입
        mvc.perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "username": "usernew", "password": "1234", "nickname": "무명" }
                                        """)
                )
                .andExpect(status().isCreated());

        // 2) 로그인 → 응답 JSON 에서 apiKey 꺼내기 (클라이언트가 하는 일)
        String loginResBody = mvc.perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "username": "usernew", "password": "1234" }
                                        """)
                )
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String apiKey = JsonPath.read(loginResBody, "$.data.apiKey");

        // 3) 그 apiKey 로 글 작성 → 작성자 = 방금 가입한 "무명"
        mvc.perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + apiKey) // 23강: 헤더로 보낸다
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "title": "가입 후 첫 글", "content": "내용" }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorName").value("무명"));
    }

    // ===== 내 정보 (40강) =====

    @Test
    @DisplayName("내 정보 → 200, 본문 = MemberWithUsernameDto 그대로 (91강: RsData 없이, username 추가 / apiKey 없음)")
    @WithUserDetails("user1") // 130-3: 인증 헤더 대신 "이미 인증된 상태" — 응답 비교용 actor 는 DB 에서 그대로 읽는다
    void t8() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                // LocalDateTime 은 DB 저장·JSON 직렬화에서 소수점 이하 자릿수가 달라질 수 있어 앞 20자(초와 소수점까지)만 비교 (강사 040 과 같은 방식)
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(actor.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(actor.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.name").value(actor.getName()))
                // 91강: 본인 정보이므로 로그인 아이디(username)는 보여 준다 (40강~90강의 MemberDto 에는 없었다)
                .andExpect(jsonPath("$.username").value(actor.getUsername()))
                // 최소공개원칙 (18강): 신분증(apiKey)은 다시 내려주지 않는다. RsData 껍데기도 없다
                .andExpect(jsonPath("$.apiKey").doesNotExist())
                .andExpect(jsonPath("$.resultCode").doesNotExist());
    }

    @Test
    @DisplayName("내 정보, 인증 정보 없음 → 401-1")
    void t9() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                )
                .andDo(print());

        resultActions
                // 120강: 로그인 필요 API 는 시큐리티(/api/*/** authenticated)가 막는다 → 컨트롤러에 가지 않고 EntryPoint 가 401-1
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));
    }

    // ===== 쿠키 인증 (51강) =====

    @Test
    @DisplayName("내 정보, with apiKey Cookie → 200-1 (헤더 없이 쿠키만으로 인증, 51강)")
    void t10() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                // 브라우저가 HttpOnly 쿠키를 자동으로 실어 보내는 상황 (Cookie: apiKey=...)
                                .cookie(new Cookie("apiKey", actor.getApiKey()))
                )
                .andDo(print());

        resultActions
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                .andExpect(jsonPath("$.name").value(actor.getName()));
    }

    @Test
    @DisplayName("내 정보, 쿠키의 apiKey 가 틀리면 401-3")
    void t11() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", "wrong-api-key"))
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));
    }

    @Test
    @DisplayName("내 정보, 헤더와 쿠키가 둘 다 있으면 헤더가 우선")
    void t12() throws Exception {
        Member headerOwner = memberService.findByUsername("user2").get();
        Member cookieOwner = memberService.findByUsername("user1").get();

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + headerOwner.getApiKey())
                                .cookie(new Cookie("apiKey", cookieOwner.getApiKey()))
                )
                .andDo(print())
                .andExpect(status().isOk())
                // 헤더 주인(user2)으로 인증된다. 쿠키(user1)는 보지 않는다.
                .andExpect(jsonPath("$.id").value(headerOwner.getId()));
    }

    @Test
    @DisplayName("내 정보, 헤더 형식이 틀리면 쿠키가 맞아도 401-2 (쿠키로 대신 인증하지 않는다)")
    void t13() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", actor.getApiKey()) // "Bearer " 없음
                                .cookie(new Cookie("apiKey", actor.getApiKey()))
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"));
    }

    @Test
    @DisplayName("로그인 응답의 쿠키를 그대로 다음 요청에 → 내 정보 (브라우저 흐름, 강의에 없음)")
    void t14() throws Exception {
        // 1) 로그인 → 응답의 Set-Cookie 를 꺼낸다 (브라우저가 저장하는 것)
        Cookie apiKeyCookie = mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user2",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("apiKey");

        // 2) 클라이언트 코드는 apiKey 를 전혀 다루지 않는다. 받은 쿠키를 그대로 돌려보낼 뿐 (브라우저가 자동으로 하는 일)
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(apiKeyCookie)
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저2"));
    }

    @Test
    @DisplayName("내 정보, 로그인 없이 Authorization: Bearer user1 (샘플 회원 apiKey = username, 53강)")
    void t15() throws Exception {
        // 로그인해서 apiKey 를 받아 오는 단계가 없다. → Postman·curl 로 개발할 때 편하다는 것이 53강의 목적
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1")
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저1"));
    }

    @Test
    @DisplayName("로그아웃 → apiKey·accessToken 쿠키 삭제 (Max-Age=0, 55강·74강)")
    void t16() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/members/logout")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("로그아웃 되었습니다."))
                .andExpect(result -> {
                    Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                    assertThat(apiKeyCookie.getValue()).isEmpty();
                    assertThat(apiKeyCookie.getMaxAge()).isEqualTo(0); // 브라우저는 수명 0 인 쿠키를 지운다
                    assertThat(apiKeyCookie.getPath()).isEqualTo("/");  // 만들 때와 같은 Path 여야 같은 쿠키로 본다
                    assertThat(apiKeyCookie.isHttpOnly()).isTrue();

                    // 74강: accessToken 쿠키도 삭제
                    Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                    assertThat(accessTokenCookie.getValue()).isEmpty();
                    assertThat(accessTokenCookie.getMaxAge()).isEqualTo(0);
                    assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                    assertThat(accessTokenCookie.isHttpOnly()).isTrue();
                    // 131강: 지우는 쿠키도 만들 때와 같은 Domain 이어야 같은 쿠키로 본다 (Rq.setCookie 한 곳에서 만들어서 자동으로 맞는다)
                    for (Cookie cookie : List.of(apiKeyCookie, accessTokenCookie)) {
                        assertThat(cookie.getDomain()).isEqualTo("localhost");
                        assertThat(cookie.getSecure()).isTrue();
                        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
                    }
                });
    }

    @Test
    @DisplayName("로그인 → 로그아웃: 로그아웃 응답의 쿠키를 받은 뒤에는 쿠키로 인증할 수 없다 (브라우저 흐름, 강의에 없음)")
    void t17() throws Exception {
        // 1) 로그인 → 브라우저에 apiKey 쿠키가 생긴다
        Cookie loginCookie = mvc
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
                .andReturn()
                .getResponse()
                .getCookie("apiKey");

        // 2) 로그아웃 → 같은 이름·Path 의 빈 쿠키(Max-Age=0)를 받는다
        Cookie logoutCookie = mvc
                .perform(
                        delete("/api/v1/members/logout")
                                .cookie(loginCookie)
                )
                .andReturn()
                .getResponse()
                .getCookie("apiKey");

        assertThat(logoutCookie.getName()).isEqualTo(loginCookie.getName());
        assertThat(logoutCookie.getPath()).isEqualTo(loginCookie.getPath());

        // 3) MockMvc 는 브라우저가 아니라서 쿠키를 지워 주지 않는다.
        //    브라우저가 하는 일(같은 쿠키를 빈 값으로 덮어씀)을 흉내 내 빈 값을 보내면 → 인증 정보 없음 401-1
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(logoutCookie)
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"));
    }

    // ===== 75강: getActor — accessToken 우선, apiKey 필수 =====

    /** 테스트용: 샘플 회원의 id */
    private int idOf(String username) {
        return memberService.findByUsername(username).get().getId();
    }

    /** 테스트용: 설정 파일의 시크릿으로 username 회원의 액세스 토큰을 만든다. expireSeconds 가 음수면 이미 만료된 토큰. */
    private String accessTokenOf(String username, int expireSeconds) {
        Member member = memberService.findByUsername(username).get();

        // 86강부터 진짜 토큰의 claims = {id, username, name} (name 이 없으면 무효 토큰으로 취급된다)
        return Ut.jwt.toString(jwtSecretKey, expireSeconds, Map.of("id", member.getId(), "username", member.getUsername(), "name", member.getName()));
    }

    @Test
    @DisplayName("내 정보, 헤더 Bearer {틀린 apiKey} {유효한 user1 accessToken} → user1 (accessToken 이 유효하면 apiKey 는 DB 확인 안 함, 75강)")
    void t18() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer wrong-api-key " + accessTokenOf("user1", 60))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user1")))
                // 057 에서는 토큰으로 만든 회원에 이름이 없어 id 로만 확인했다. 86강(059)부터 토큰에 name 이 있다
                .andExpect(jsonPath("$.name").value("유저1"));
    }

    @Test
    @DisplayName("내 정보, 헤더 Bearer {user2 apiKey} {user1 accessToken} → user1 (둘 다 유효하면 accessToken 이 이긴다)")
    void t19() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user2 " + accessTokenOf("user1", 60))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user1")))
                .andExpect(jsonPath("$.name").value("유저1"));
    }

    @Test
    @DisplayName("내 정보, accessToken 이 만료·위조면 apiKey 로 인증 (apiKey = 리프레시 토큰 역할, 60강)")
    void t20() throws Exception {
        // 만료된 user1 토큰 + user2 apiKey → user2
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user2 " + accessTokenOf("user1", -1))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저2"));

        // 형식이 엉망인 토큰 + user2 apiKey → user2 (예외 없이 apiKey 로 넘어간다)
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user2 not-a-jwt")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저2"));

        // 만료된 토큰 + 틀린 apiKey → 둘 다 안 되므로 401-3
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer wrong-api-key " + accessTokenOf("user1", -1))
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"));
    }

    @Test
    @DisplayName("내 정보, 쿠키: apiKey 가 틀려도 accessToken 쿠키가 유효하면 그 회원 / accessToken 쿠키만 있어도 그 회원 (122강부터, 75~121강에는 401-1)")
    void t21() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", "wrong-api-key"), new Cookie("accessToken", accessTokenOf("user3", 60)))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user3")))
                .andExpect(jsonPath("$.name").value("유저3"));

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("accessToken", accessTokenOf("user3", 60)))
                )
                .andDo(print())
                // 75강의 "apiKey 필수" 는 Rq.getActor() 의 첫 검사(apiKey 가 비면 401-1)였다.
                // 122강에서 인증을 필터 한 곳으로 모으면서 그 검사가 사라졌다 — 필터는 apiKey·accessToken 중 하나라도 있으면 인증을 시도하고,
                // 유효한 토큰이면 apiKey 를 보지 않는다 (강사 코드와 같음). 토큰이 무효하면 그때 apiKey 가 필요하다 → 401-3 (SecurityConfigTest t13)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user3")));
    }

    @Test
    @DisplayName("로그인 응답의 두 쿠키를 그대로 → 내 정보 (브라우저 흐름, 75강)")
    void t22() throws Exception {
        Cookie[] cookies = mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user2",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andReturn()
                .getResponse()
                .getCookies();

        assertThat(cookies).extracting(Cookie::getName).containsExactlyInAnyOrder("apiKey", "accessToken");

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(cookies)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user2")))
                .andExpect(jsonPath("$.name").value("유저2"));
    }

    // ===== 84강: DB 조회 없이 토큰으로 회원 객체 → 남은 문제 재현 =====

    @Test
    @DisplayName("내 정보, accessToken 으로 인증해도 DB 의 최신 정보 — 가입일·수정일까지 (87강, 84강의 남은 문제 해결)")
    void t23() throws Exception {
        // 057: 토큰으로 만든 회원(new Member(id, username))이라 name·createDate 가 null
        // 059: 토큰에 name 추가 → createDate 만 null
        // 060(87강): 내 정보는 rq.getActor() 의 id 로 DB 에서 다시 찾는다 → 전부 채워진다
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1 " + accessTokenOf("user1", 60))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idOf("user1")))
                .andExpect(jsonPath("$.name").value("유저1"))
                .andExpect(jsonPath("$.createDate").value(notNullValue()))
                .andExpect(jsonPath("$.modifyDate").value(notNullValue()));

        // apiKey 로만 인증해도(토큰 없음) 결과가 같다 — 인증 수단과 상관없이 DB 의 값
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저1"))
                .andExpect(jsonPath("$.createDate").value(notNullValue()));
    }

    @Test
    @DisplayName("내 정보, 토큰의 name 이 옛 값이어도 응답은 DB 의 현재 이름 (87강: JWT 는 발급 시점의 사진)")
    void t24() throws Exception {
        Member user1 = memberService.findByUsername("user1").get();
        // 이름을 바꾸기 전에 발급된 토큰을 흉내: 서명은 정상, name 만 옛 값
        String staleAccessToken = Ut.jwt.toString(jwtSecretKey, 60, Map.of("id", user1.getId(), "username", user1.getUsername(), "name", "옛이름"));

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1 " + staleAccessToken)
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저1"))
                .andExpect(jsonPath("$.username").value("user1"));
    }

    // ===== 88강: 액세스 토큰이 무효하면 apiKey 로 인증하고 새 토큰을 재발급 =====

    @Test
    @DisplayName("내 정보, 헤더 Bearer {apiKey} {무효 토큰} → 200 + 응답 헤더 Authorization·accessToken 쿠키로 새 토큰 (88강)")
    void t25() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        MvcResult result = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " wrong-access-token")
                )
                .andDo(print())
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(header().string("Authorization", not(blankOrNullString())))
                .andReturn();

        Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
        assertThat(accessTokenCookie.getValue()).isNotBlank();
        assertThat(accessTokenCookie.getPath()).isEqualTo("/");
        assertThat(accessTokenCookie.isHttpOnly()).isTrue();

        // 헤더와 쿠키는 같은 새 토큰 → 클라이언트는 둘 중 편한 쪽을 쓰면 된다
        String headerAuthorization = result.getResponse().getHeader("Authorization");
        assertThat(headerAuthorization).isEqualTo(accessTokenCookie.getValue());

        // 새 토큰은 진짜 user1 의 유효한 토큰 (다음 요청부터 다시 SQL 0회로 인증된다)
        assertThat(memberService.payload(headerAuthorization))
                .containsEntry("id", actor.getId())
                .containsEntry("name", actor.getName());
    }

    @Test
    @DisplayName("재발급은 '토큰을 보냈는데 무효' 일 때만 — 유효한 토큰, 토큰 없이 apiKey 만이면 재발급 없음 (88강)")
    void t26() throws Exception {
        // 유효한 토큰 → 바꿀 이유가 없다
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1 " + accessTokenOf("user1", 60))
                )
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Authorization"))
                .andExpect(cookie().doesNotExist("accessToken"));

        // 토큰을 안 보냄 → 토큰을 쓰지 않는 클라이언트일 수 있으니 주지 않는다 (Postman 의 Bearer user1 등)
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1")
                )
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Authorization"))
                .andExpect(cookie().doesNotExist("accessToken"));
    }

    @Test
    @DisplayName("쿠키 방식: 만료된 accessToken 쿠키 + apiKey 쿠키 → 200 + Set-Cookie 로 새 accessToken (브라우저는 할 일이 없다, 88강)")
    void t27() throws Exception {
        String expiredAccessToken = accessTokenOf("user2", -1);

        MvcResult result = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", "user2"), new Cookie("accessToken", expiredAccessToken))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저2"))
                .andReturn();

        String newAccessToken = result.getResponse().getCookie("accessToken").getValue();
        assertThat(newAccessToken).isNotEqualTo(expiredAccessToken);
        assertThat(memberService.payload(newAccessToken)).containsEntry("name", "유저2");
    }

    // ===== 89강: 정말로 만료되면 재발급되는가 — 브라우저 흐름 전체 =====

    @Test
    @DisplayName("로그인 → (20분 경과: 토큰 만료) → 요청 성공 + 새 토큰 쿠키 → 새 토큰으로 다시 SQL 없이 (89강, 브라우저 흐름)")
    void t28() throws Exception {
        // 1) 로그인: 브라우저는 apiKey·accessToken 쿠키를 받아 둔다
        Cookie[] loginCookies = mvc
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
                .andReturn()
                .getResponse()
                .getCookies();
        Cookie apiKeyCookie = Arrays.stream(loginCookies).filter(c -> c.getName().equals("apiKey")).findFirst().get();

        // 2) 20분이 지났다고 치고, accessToken 쿠키를 "이미 만료된 user1 토큰" 으로 바꿔 보낸다
        //    (89강은 만료를 10초로 줄여 실제로 기다렸다. 테스트는 기다리지 않으려고 만료 시각이 과거인 토큰을 만든다)
        MvcResult afterExpire = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(apiKeyCookie, new Cookie("accessToken", accessTokenOf("user1", -1)))
                )
                .andExpect(status().isOk()) // 만료됐어도 요청은 실패하지 않는다 — apiKey 가 대신 인증
                .andReturn();

        Cookie reissuedCookie = afterExpire.getResponse().getCookie("accessToken");
        assertThat(reissuedCookie).isNotNull();

        // 3) 브라우저는 Set-Cookie 로 받은 새 토큰을 다음 요청에 싣는다 → 유효하므로 재발급 없음
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(apiKeyCookie, reissuedCookie)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("유저1"))
                .andExpect(cookie().doesNotExist("accessToken"));
    }
}
