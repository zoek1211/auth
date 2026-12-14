package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.repository.MemberRepository;
import com.back.global.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 회원 관련 비즈니스 로직.
 * 컨트롤러/초기데이터는 리포지터리를 직접 쓰지 않고 이 서비스를 거친다.
 */
@Service
@RequiredArgsConstructor
public class MemberService {
    private final AuthTokenService authTokenService; // 74강: 토큰은 이 서비스를 통해서만 (65강 설계)
    private final PasswordEncoder passwordEncoder; // 104강: BCrypt (SecurityConfig 의 빈)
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

        // 104강: 평문 대신 해시를 저장한다. 가입 API·샘플 데이터 모두 이 메서드를 거치므로 여기 한 곳이면 된다 (19강의 이유와 같음)
        password = passwordEncoder.encode(password);

        Member member = new Member(username, password, nickname);

        return memberRepository.save(member);
    }

    /**
     * 입력한 비밀번호가 회원의 비밀번호와 맞는지 확인한다. 틀리면 401-1. (104강)
     *
     * <p>저장된 값은 해시라서 {@code equals} 로 비교할 수 없다. 해시를 되돌리는 대신
     * {@code matches(평문, 해시)} 가 평문을 같은 솔트로 해시해 비교한다.
     * 비교 규칙(암호화 방식)을 아는 곳은 서비스 하나 — 컨트롤러는 "확인해 줘" 만 한다.
     *
     * @throws ServiceException 401-1 비밀번호 불일치 (75강까지는 컨트롤러에서 401-2 → 104강 강사 코드에 맞춤)
     */
    public void checkPassword(Member member, String password) {
        if (!passwordEncoder.matches(password, member.getPassword()))
            throw new ServiceException("401-1", "비밀번호가 일치하지 않습니다.");
    }

    public Optional<Member> findByUsername(String username) {
        return memberRepository.findByUsername(username);
    }

    // 요청에 담긴 apiKey 로 "요청자가 누구인지" 알아낼 때 쓴다. (15강)
    public Optional<Member> findByApiKey(String apiKey) {
        return memberRepository.findByApiKey(apiKey);
    }

    /**
     * 회원의 액세스 토큰(JWT)을 발급한다. (74강, 로그인 성공 시)
     * 컨트롤러는 AuthTokenService 를 모르고 회원 서비스에 "이 회원의 토큰"을 달라고만 한다.
     */
    public String genAccessToken(Member member) {
        return authTokenService.genAccessToken(member);
    }

    /**
     * 액세스 토큰에서 {@code {id, username}}. 위조·만료·형식 오류면 null. (75강)
     * Rq 는 AuthTokenService 를 직접 모르고 이 메서드를 쓴다. (065 설계, 074 에서 AuthTokenService 를 package-private 으로)
     */
    public Map<String, Object> payload(String accessToken) {
        return authTokenService.payload(accessToken);
    }

    // id 로 회원 찾기. 75강에서 Rq 가 쓰려고 추가 → 84강부터 Rq 는 DB 없이 토큰으로 회원 객체를 만들어 여기를 안 쓴다.
    // DB 의 "진짜" 회원이 필요할 때(이름·가입일 등 토큰에 없는 정보) 쓴다. (85·87강)
    public Optional<Member> findById(int id) {
        return memberRepository.findById(id);
    }

    // 90강: 관리자용 회원 목록
    public List<Member> findAll() {
        return memberRepository.findAll();
    }
}
