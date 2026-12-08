package com.back.domain.member.member.dto;

import com.back.domain.member.member.entity.Member;

import java.time.LocalDateTime;

/**
 * 회원 응답 DTO. (18강)
 *
 * <p><b>최소공개원칙</b>: 화면에 필요한 것만 담는다.
 * <ul>
 *   <li>{@code username} — 로그인 아이디. 남에게 보여줄 이유가 없고, 알려지면 비밀번호 대입 공격의 절반이 풀린다.</li>
 *   <li>{@code password} — 당연히 제외.</li>
 *   <li>{@code apiKey} — 신분증 그 자체. 이게 새면 그 회원으로 행세할 수 있다.
 *       로그인 응답에서만 본인에게 <b>따로</b> 준다. (20강 {@code MemberLoginResBody})</li>
 * </ul>
 * 표시용 이름은 {@code name}(= {@link Member#getName()}) 하나로 내보낸다. PostDto 의 {@code authorName} 과 같은 규칙.
 */
public record MemberDto(
        int id,
        LocalDateTime createDate,
        LocalDateTime modifyDate,
        String name
) {
    public MemberDto(Member member) {
        this(
                member.getId(),
                member.getCreateDate(),
                member.getModifyDate(),
                member.getName()
        );
    }
}
