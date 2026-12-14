package com.back.domain.member.member.controller;

import com.back.domain.member.member.dto.MemberWithUsernameDto;
import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 관리자용 회원 API. (90강~)
 *
 * <p>URL 에 {@code /adm/} 을 넣어 일반 API({@code /api/v1/members}) 와 나눈다.
 * 같은 "회원" 이라도 관리자는 다른 것(목록·아이디)을 보고, 접근 권한 규칙도 다르다.
 * 경로가 나뉘어 있으면 나중에 "{@code /api/v1/adm/**} 는 관리자만" 같은 규칙을 <b>경로 하나로</b> 걸 수 있다 (4부, 스프링 시큐리티).
 *
 * <p>응답은 RsData 로 감싸지 않고 DTO 그대로 — 강사 코드의 새 API 스타일 (91강의 내 정보도 같은 방식으로 바뀐다).
 *
 * <p><b>93강: 액션마다 인증 + 인가</b> — 모든 메서드 첫머리에 같은 세 줄이 붙는다.
 * <pre>
 * Member actor = rq.getActor();                                    // 인증: 너는 누구니?
 * if (!actor.isAdmin()) throw new ServiceException("403-1", ...);  // 인가: 여기 들어올 수 있니?
 * </pre>
 * 관리자 API 가 늘어날수록 이 복붙도 늘어난다. 빠뜨리면 그 API 는 누구나 쓸 수 있다(063 처럼).
 * → 4부의 목표: 스프링 시큐리티가 컨트롤러에 들어오기 <b>전에</b>, {@code /api/v1/adm/**} 경로 규칙 하나로 처리하게 만든다.
 */
@RestController
@RequestMapping("/api/v1/adm/members")
@RequiredArgsConstructor
@Tag(name = "ApiV1AdmMemberController", description = "관리자용 API 회원 컨트롤러")
@SecurityRequirement(name = "bearerAuth")
public class ApiV1AdmMemberController {
    private final MemberService memberService;
    private final Rq rq; // 93강

    /**
     * 회원 다건조회. (90강)
     *
     * <p>90강에서는 인증·인가가 없어 누구나 모든 회원의 아이디를 볼 수 있었다. → 93강: 관리자만 (아니면 403-1)
     */
    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "다건 조회")
    public List<MemberWithUsernameDto> getItems() {
        Member actor = rq.getActor(); // 인증 (실패하면 401)

        // 인가: 로그인했더라도 관리자가 아니면 거절. 401(누군지 모름)과 403(누군지 알지만 권한 없음)을 구분한다
        if (!actor.isAdmin())
            throw new ServiceException("403-1", "권한이 없습니다.");

        List<Member> members = memberService.findAll();

        return members.stream()
                .map(MemberWithUsernameDto::new)
                .toList();
    }

    /**
     * 회원 단건조회. (92강)
     *
     * <p>없는 id 면 {@code Optional.get()} 의 {@code NoSuchElementException} → GlobalExceptionHandler 가 404-1.
     * (글 단건조회와 같은 규칙 — 컨트롤러가 "없을 때" 를 따로 처리하지 않는다)
     */
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "단건 조회")
    public MemberWithUsernameDto getItem(
            @PathVariable int id
    ) {
        // 93강: getItems 와 똑같은 세 줄 — 이 복붙이 4부에서 시큐리티로 옮길 대상
        Member actor = rq.getActor();

        if (!actor.isAdmin())
            throw new ServiceException("403-1", "권한이 없습니다.");

        Member member = memberService.findById(id).get();

        return new MemberWithUsernameDto(member);
    }
}
