package com.back.domain.member.member.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import org.hamcrest.Matchers;
import com.back.global.rq.Rq;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import java.lang.reflect.Field;
import java.util.Arrays;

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
    @WithUserDetails("admin") // 130강: "admin 으로 이미 인증된 상태" 로 실행. 93강의 apiKey 헤더 보일러플레이트 대신
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/members")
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
    // 081(119강): hasRole("ADMIN") 만 넣었을 때는 시큐리티 기본 응답(403, 본문 없음)이었다.
    // 082(119-3): SecurityConfig 의 AccessDeniedHandler·AuthenticationEntryPoint 가 93강 계약(403-1·401-1)으로 응답한다.
    // 응답 모양은 93강과 같지만, 이제 컨트롤러에 가기 전에 나간다 (handler 없음)

    @Test
    @DisplayName("다건조회, 일반 회원 → 403-1 권한이 없습니다. — 시큐리티 AccessDeniedHandler 가, 컨트롤러에 가기 전에 (93강 → 119강)")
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
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("권한이 없습니다."));
    }

    @Test
    @DisplayName("단건조회, 일반 회원 → 403-1, 컨트롤러에 가지 않는다 (93강 → 119강)")
    void t4() throws Exception {
        mvc
                .perform(
                        get("/api/v1/adm/members/1")
                                .header("Authorization", "Bearer " + apiKeyOf("user1"))
                )
                .andDo(print())
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("권한이 없습니다."));
    }

    @Test
    @DisplayName("다건·단건, 인증 정보 없음 → 401-1 (403 이 아니라 401: 누군지부터 모른다) — 시큐리티 AuthenticationEntryPoint (119-3)")
    void t6() throws Exception {
        for (String url : new String[]{"/api/v1/adm/members", "/api/v1/adm/members/1"}) {
            mvc
                    .perform(get(url))
                    .andExpect(result -> assertThat(result.getHandler()).isNull())
                    // 081 에서는 EntryPoint 를 정하지 않아 기본 Http403ForbiddenEntryPoint → 403 이었다
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.resultCode").value("401-1"))
                    .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));
        }
    }

    @Test
    @DisplayName("관리자 컨트롤러는 Rq 에 의존하지 않는다 — 인증·인가는 시큐리티가 컨트롤러 앞에서 (119-4)")
    void t7() {
        // 93강에는 rq.getActor() + isAdmin() 이 액션마다 있었다. 이제 지워도 위 t3·t4·t6 이 그대로 통과한다 = 시큐리티가 막는다
        assertThat(Arrays.stream(ApiV1AdmMemberController.class.getDeclaredFields()).map(Field::getType))
                .doesNotContain(Rq.class);
    }
}
