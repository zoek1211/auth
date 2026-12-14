package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.post.post.service.PostService;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자용 글 API. (94강)
 *
 * <p>회원 관리자 API(93강)와 똑같이 액션 첫머리에서 인증 + 인가를 한다.
 * 99강에서 강의가 보여 주는 "미래의 모습" 은 이 클래스에서 {@code rq} 와 첫 세 줄이 <b>사라진</b> 코드다 —
 * 시큐리티가 컨트롤러 앞에서 {@code /api/v1/adm/**} 를 관리자만 통과시키면 컨트롤러는 자기 일(글 수 세기)만 한다.
 */
@RestController
@RequestMapping("/api/v1/adm/posts")
@RequiredArgsConstructor
@Tag(name = "ApiV1AdmPostController", description = "관리자용 API 글 컨트롤러")
@SecurityRequirement(name = "bearerAuth")
public class ApiV1AdmPostController {
    private final PostService postService;
    private final Rq rq;

    /** 글 수 응답. 지금은 전체 글 수({@code all}) 하나지만, 통계가 늘면 필드를 추가한다 (숫자 하나를 그대로 주지 않고 객체로 감싸는 이유) */
    public record AdmPostCountResBody(
            long all
    ) {
    }

    /**
     * 글 수 (관리자용 통계). (94강)
     *
     * <p>95강 — <b>입구컷</b>: 인증·인가처럼 "안 되면 바로 끝" 인 검사를 메서드 <b>맨 앞</b>에 둔다.
     * 뒤의 로직은 "여기까지 왔으면 관리자" 라고 믿고 단순해진다. (if 안에 본문을 넣는 중첩 구조보다 읽기 쉽다)
     */
    @GetMapping("/count")
    @Transactional(readOnly = true)
    @Operation(summary = "글 수")
    public AdmPostCountResBody count() {
        Member actor = rq.getActor();

        if (!actor.isAdmin())
            throw new ServiceException("403-1", "권한이 없습니다.");

        return new AdmPostCountResBody(
                postService.count()
        );
    }
}
