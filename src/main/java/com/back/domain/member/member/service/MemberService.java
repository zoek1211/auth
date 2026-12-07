package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 회원 관련 비즈니스 로직.
 * 컨트롤러/초기데이터는 리포지터리를 직접 쓰지 않고 이 서비스를 거친다.
 */
@Service
@RequiredArgsConstructor
public class MemberService {
    private final MemberRepository memberRepository;

    public long count() {
        return memberRepository.count();
    }

    /**
     * 회원 생성.
     * 이름은 "가입(join)"이지만 아직 회원가입 API 는 없다. (18강 이후)
     * 지금은 샘플 데이터 생성에만 쓴다.
     */
    public Member join(String username, String password, String nickname) {
        Member member = new Member(username, password, nickname);

        return memberRepository.save(member);
    }

    public Optional<Member> findByUsername(String username) {
        return memberRepository.findByUsername(username);
    }

    // 요청에 담긴 apiKey 로 "요청자가 누구인지" 알아낼 때 쓴다. (15강)
    public Optional<Member> findByApiKey(String apiKey) {
        return memberRepository.findByApiKey(apiKey);
    }
}
