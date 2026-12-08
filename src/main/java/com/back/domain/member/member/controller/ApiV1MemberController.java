package com.back.domain.member.member.controller;

import com.back.domain.member.member.dto.MemberDto;
import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 API. (18강~)
 *
 * <p>17강의 남은 문제: apiKey 는 사람이 외워서 쓸 수 없다.
 * → 사람이 기억하는 username/password 로 "로그인"하면 apiKey 를 받아가게 만들고 싶다.
 * → 그러려면 먼저 회원이 스스로 가입할 수 있어야 한다. 그래서 회원가입부터 만든다.
 */
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
@Tag(name = "ApiV1MemberController", description = "API 회원 컨트롤러")
public class ApiV1MemberController {
    private final MemberService memberService;


    // 가입 요청 바디. 세 값 모두 필수이고 길이 제한을 둔다.
    // 검증 실패 → MethodArgumentNotValidException → GlobalExceptionHandler 에서 400-1
    public record MemberJoinReqBody(
            @NotBlank
            @Size(min = 2, max = 30)
            String username,
            @NotBlank
            @Size(min = 2, max = 30)
            String password,
            @NotBlank
            @Size(min = 2, max = 30)
            String nickname
    ) {
    }

    @PostMapping
    @Transactional
    @Operation(summary = "회원가입")
    public RsData<MemberDto> join(
            @RequestBody @Valid MemberJoinReqBody reqBody
    ) {
        // 같은 username 이 이미 있으면 가입시키지 않는다.
        // 409 Conflict = "요청 자체는 올바르지만 현재 서버 상태(이미 있는 데이터)와 충돌한다"
        //
        // Member.username 에 unique 제약(14강)이 있어서 DB 도 막아주지만,
        // 그때는 DataIntegrityViolationException(500)이 나므로 미리 확인해서 친절한 응답을 준다.
        //
        // TODO(19강): 이 규칙은 "가입"이라는 비즈니스 규칙이라 서비스에 있어야 한다. 다음 커밋에서 옮긴다.
        memberService.findByUsername(reqBody.username())
                .ifPresent(_ -> { // Java 22+ 이름 없는 변수 `_` : 값은 안 쓰고 "있다"는 사실만 필요
                    throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
                });

        Member member = memberService.join(
                reqBody.username(),
                reqBody.password(),
                reqBody.nickname()
        );

        return new RsData<>(
                "201-1",
                "%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName()),
                new MemberDto(member) // 가입 응답에도 apiKey 는 주지 않는다. (받으려면 로그인 → 20강)
        );
    }
}
