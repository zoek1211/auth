package com.back.domain.member.member.dto;

import com.back.domain.member.member.entity.Member;

import java.time.LocalDateTime;

/**
 * {@link MemberDto} + {@code username}. (90강)
 *
 * <p>{@link MemberDto} 는 최소공개원칙(18강)에 따라 username 을 뺐다. 남에게 보여 줄 이유가 없기 때문이다.
 * 하지만 <b>관리자</b>는 회원을 관리하려면 로그인 아이디를 알아야 하고, <b>본인</b>(내 정보, 91강)은 자기 아이디를 봐도 된다.
 * → "누가 보느냐" 에 따라 DTO 를 나눈다. MemberDto 에 username 을 추가하면 글 작성자 등 모든 응답에 아이디가 새어 나간다.
 *
 * <p>password, apiKey 는 여기에도 없다. 관리자에게도 필요 없는 정보다.
 */
public record MemberWithUsernameDto(
        int id,
        LocalDateTime createDate,
        LocalDateTime modifyDate,
        String username,
        String name
) {
    public MemberWithUsernameDto(Member member) {
        this(
                member.getId(),
                member.getCreateDate(),
                member.getModifyDate(),
                member.getUsername(),
                member.getName()
        );
    }
}
