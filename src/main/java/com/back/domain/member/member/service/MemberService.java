package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.repository.MemberRepository;
import com.back.global.exception.ServiceException;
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
     * 회원 가입. (18강 API, 샘플 데이터 생성 모두 이 메서드를 거친다)
     *
     * <p><b>중복 체크가 여기 있는 이유</b> (19강):
     * "같은 아이디로는 가입할 수 없다"는 가입의 <b>비즈니스 규칙</b>이다.
     * 컨트롤러에 두면 API 로 가입할 때만 지켜지고, 다른 경로(초기 데이터, 관리자 기능 등)는 규칙을 건너뛴다.
     * 서비스에 두면 누가 호출하든 항상 지켜진다.
     *
     * @throws ServiceException 409-1 이미 존재하는 username
     */
    public Member join(String username, String password, String nickname) {
        findByUsername(username)
                .ifPresent(_ -> { // Java 22+ 이름 없는 변수 `_` : 값은 안 쓰고 "있다"는 사실만 필요
                    throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
                });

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
