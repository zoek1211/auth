package com.back.domain.member.member.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 관리자용 회원 API 테스트. (90강~)
 *
 * <p>강사 코드는 구현(090, 090-2)을 먼저 하고 테스트(090-3)를 뒤에 붙였다.
 * "구현을 먼저 했다면 뒤늦게라도 테스트케이스를 추가해야 한다" 는 것이 90강의 교훈 — 이 저장소는 한 커밋으로.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1AdmMemberControllerTest {
    @Autowired
    private MemberService memberService;
    @Autowired
    private MockMvc mvc;

    /** 테스트용: 샘플 회원의 apiKey (test 프로필에서는 username 과 같지만, 그 사실에 기대지 않고 DB 에서 읽는다) */
    private String apiKeyOf(String username) {
        return memberService.findByUsername(username).get().getApiKey();
    }

    @Test
    @DisplayName("다건조회 → 200, MemberWithUsernameDto 목록 (90강)")
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/members")
                                .header("Authorization", "Bearer " + apiKeyOf("admin")) // 93강: 관리자로
                )
                .andDo(print());

        List<Member> members = memberService.findAll();

        resultActions
                .andExpect(handler().handlerType(ApiV1AdmMemberController.class))
                .andExpect(handler().methodName("getItems"))
                .andExpect(status().isOk())
                // RsData 로 감싸지 않은 배열 그대로
                .andExpect(jsonPath("$.length()").value(members.size()));

        for (int i = 0; i < members.size(); i++) {
            Member member = members.get(i);
            resultActions
                    .andExpect(jsonPath("$[%d].id".formatted(i)).value(member.getId()))
                    .andExpect(jsonPath("$[%d].createDate".formatted(i)).value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].modifyDate".formatted(i)).value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].name".formatted(i)).value(member.getName()))
                    .andExpect(jsonPath("$[%d].username".formatted(i)).value(member.getUsername()))
                    // 관리자에게도 비밀번호·apiKey 는 주지 않는다
                    .andExpect(jsonPath("$[%d].password".formatted(i)).doesNotExist())
                    .andExpect(jsonPath("$[%d].apiKey".formatted(i)).doesNotExist());
        }
    }

    @Test
    @DisplayName("단건조회 → 200, MemberWithUsernameDto (92강)")
    void t2() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/members/" + id)
                                .header("Authorization", "Bearer " + apiKeyOf("admin"))
                )
                .andDo(print());

        Member member = memberService.findById(id).get();

        resultActions
                .andExpect(handler().handlerType(ApiV1AdmMemberController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(member.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.username").value(member.getUsername()))
                .andExpect(jsonPath("$.name").value(member.getName()));
    }

    @Test
    @DisplayName("단건조회, 없는 id → 404-1 (GlobalExceptionHandler, 강의에 없음)")
    void t5() throws Exception {
        mvc
                .perform(
                        get("/api/v1/adm/members/" + Integer.MAX_VALUE)
                                .header("Authorization", "Bearer " + apiKeyOf("admin"))
                )
                .andDo(print())
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.resultCode").value("404-1"))
                .andExpect(jsonPath("$.msg").value("해당 데이터가 존재하지 않습니다."));
    }

    // ===== 93강: 관리자만 → 119강: 시큐리티가 컨트롤러 앞에서 막는다 =====
    // 081(119강) 시점: hasRole("ADMIN") 만 넣고 실패 응답은 아직 시큐리티 기본값.
    // MockMvc 에는 서블릿 컨테이너의 오류 페이지(/error) 단계가 없어서 본문이 빈 채로 온다.
    // (실제 서버에서는 스프링 부트의 기본 오류 JSON {timestamp, status, error, path} — README 081 캡처)
    // → 우리 계약(403-1·401-1 RsData)은 082 에서 되돌린다

    @Test
    @DisplayName("다건조회, 일반 회원 → 시큐리티가 403, 컨트롤러에 가지 않는다. 본문은 아직 시큐리티 기본(빈 값) (93강 → 119강)")
    void t3() throws Exception {
        mvc
                .perform(
                        get("/api/v1/adm/members")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                )
                .andDo(print())
                // 93강에는 컨트롤러 안에서 거절했다(handler = getItems). 이제 시큐리티의 인가 필터가 먼저 막는다
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(content().string("")); // 남은 문제: 우리 형식(resultCode·msg)이 아니다 → 082
    }

    @Test
    @DisplayName("단건조회, 일반 회원 → 시큐리티가 403, 컨트롤러에 가지 않는다 (93강 → 119강)")
    void t4() throws Exception {
        mvc
                .perform(
                        get("/api/v1/adm/members/1")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                )
                .andDo(print())
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    @DisplayName("다건·단건, 인증 정보 없음 → 시큐리티 기본은 401 이 아니라 403 (119강 시점의 남은 문제)")
    void t6() throws Exception {
        for (String url : new String[]{"/api/v1/adm/members", "/api/v1/adm/members/1"}) {
            mvc
                    .perform(get(url))
                    .andExpect(result -> assertThat(result.getHandler()).isNull())
                    // 인증 안 된 요청을 어떻게 처리할지(AuthenticationEntryPoint) 정하지 않았다.
                    // 로그인 폼·HTTP Basic 을 켜지 않았으니 시큐리티는 기본 Http403ForbiddenEntryPoint → 403.
                    // "누군지 모른다"(401)와 "누군지 알지만 안 된다"(403)가 구분되지 않는다 → 082 에서 401-1 로
                    .andExpect(status().isForbidden());
        }
    }
}
