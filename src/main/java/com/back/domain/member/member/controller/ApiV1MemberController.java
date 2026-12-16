package com.back.domain.member.member.controller;

import com.back.domain.member.member.dto.MemberDto;
import com.back.domain.member.member.dto.MemberWithUsernameDto;
import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
// 57강: SpringDocConfig 의 bearerAuth 방식을 이 컨트롤러의 모든 API 에 적용 → Swagger UI 의 Authorize 값이 헤더로 나간다
@SecurityRequirement(name = "bearerAuth")
public class ApiV1MemberController {
    private final MemberService memberService;
    private final Rq rq; // 40강: 내 정보(me)에서 "지금 요청한 회원"을 꺼낼 때, 48강: 로그인 시 쿠키 생성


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
    @Operation(summary = "가입") // 128강: 강사 코드의 요약 문구로
    public RsData<MemberDto> join(
            @RequestBody @Valid MemberJoinReqBody reqBody
    ) {
        // username 중복 체크는 MemberService.join 안에서 한다. (19강)
        // 중복이면 ServiceException("409-1") 이 여기까지 전파 → GlobalExceptionHandler 가 409 로 응답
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


    // 로그인 요청 바디. 사람이 기억할 수 있는 두 값.
    public record MemberLoginReqBody(
            @NotBlank
            @Size(min = 2, max = 30)
            String username,
            @NotBlank
            @Size(min = 2, max = 30)
            String password
    ) {
    }

    /**
     * 로그인 응답 data. (20강)
     *
     * <p>{@code item} = 누가 로그인했는지(MemberDto, 공개해도 되는 정보),
     * {@code apiKey} = 이후 요청에 쓸 신분증. 신분증은 MemberDto 에 섞지 않고 <b>로그인 응답에서만</b> 따로 준다.
     *
     * <p>74강: {@code accessToken} 추가 — 20분짜리 JWT. apiKey 는 앞으로도 계속 준다(만료된 액세스 토큰 대신 쓰는 리프레시 토큰 역할, 60강).
     */
    public record MemberLoginResBody(
            MemberDto item,
            String apiKey,
            String accessToken
    ) {
    }

    /**
     * 로그인 = 신분증(apiKey) 발급. (4강의 정의, 20강에서 구현)
     *
     * <p>17강의 남은 문제 해결: 사용자는 username/password 만 기억하면 되고,
     * 클라이언트는 이 응답의 apiKey 를 저장해 두었다가 이후 요청(글 작성 등)에 실어 보낸다.
     * username/password 는 로그인할 때 <b>한 번만</b> 네트워크를 탄다. (13강의 문제도 완화)
     */
    @PostMapping("/login")
    @Transactional(readOnly = true) // 조회만 한다. (apiKey 는 가입 때 이미 발급, 74강의 accessToken 은 DB 에 저장하지 않음)
    @Operation(summary = "로그인")
    public RsData<MemberLoginResBody> login(
            @RequestBody @Valid MemberLoginReqBody reqBody
    ) {
        // 인증 실패는 7단계(11강)에서 만든 방식 그대로: ServiceException → 401
        Member member = memberService.findByUsername(reqBody.username())
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 아이디입니다."));

        // 104강: DB 에는 BCrypt 해시가 있으므로 equals 로 비교할 수 없다 → 서비스가 matches 로 확인 (틀리면 401-1)
        memberService.checkPassword(
                member,
                reqBody.password()
        );

        // 48강: apiKey 를 응답 본문뿐 아니라 쿠키로도 준다. → 브라우저가 저장했다가 이후 요청마다 자동으로 보낸다.
        // 브라우저 클라이언트는 apiKey 를 로컬 스토리지에 직접 저장할 필요가 없어진다. (41~47강: 로컬 스토리지는 XSS 에 약하다)
        // 본문의 apiKey 는 그대로 둔다 → 쿠키를 못 쓰는 앱 클라이언트는 지금처럼 Authorization 헤더로 보낸다. (47강)
        // 74강: 로그인할 때마다 새 액세스 토큰(20분)을 만든다. apiKey 와 달리 DB 에 저장하지 않는다 (서명만으로 검증)
        String accessToken = memberService.genAccessToken(member);

        rq.setCookie("apiKey", member.getApiKey());
        // 74강: 액세스 토큰도 같은 규칙(Path=/, HttpOnly)의 쿠키로 → 브라우저는 둘 다 자동으로 보낸다
        rq.setCookie("accessToken", accessToken);

        return new RsData<>(
                "200-1", // 새로 만든 데이터가 없으므로 201 이 아니라 200
                "%s님 환영합니다.".formatted(member.getName()),
                new MemberLoginResBody(
                        new MemberDto(member),
                        member.getApiKey(),
                        accessToken // 앱 클라이언트용 (헤더로 보낼 때, 075)
                )
        );
    }


    /**
     * 로그아웃 = apiKey 쿠키 삭제. (55강, 74강부터 accessToken 쿠키도)
     *
     * <p>apiKey 쿠키는 HttpOnly(49강)라 브라우저의 자바스크립트로는 읽지도 지우지도 못한다.
     * → 지울 수 있는 것은 <b>서버뿐</b>: 같은 이름·같은 Path 의 쿠키를 {@code Max-Age=0} 으로 내려보내면 브라우저가 지운다.
     *
     * <p>인증({@code rq.getActor()})은 하지 않는다. 로그인 안 한 상태에서 불러도 "쿠키를 지워라"는 응답일 뿐이라 해가 없고,
     * 쿠키의 apiKey 가 이미 무효여도 로그아웃은 되어야 하기 때문이다. (강사 코드와 같음)
     *
     * <p>DELETE 메서드: "로그인 상태(쿠키)를 없앤다"는 의미. 서버의 apiKey 자체는 그대로다 —
     * 앱처럼 apiKey 를 따로 저장한 클라이언트는 로그아웃 후에도 그 키로 요청할 수 있다. (apiKey 폐기는 이 구간 범위 밖)
     */
    @DeleteMapping("/logout")
    @Operation(summary = "로그아웃")
    public RsData<Void> logout() {
        rq.deleteCookie("apiKey");
        rq.deleteCookie("accessToken"); // 74강: 로그인 때 준 쿠키는 모두 지운다

        return new RsData<>(
                "200-1",
                "로그아웃 되었습니다."
        );
    }


    /**
     * 내 정보 = 지금 요청을 보낸 회원. (40강)
     *
     * <p>클라이언트(웹 화면 등)가 "지금 로그인한 사람이 누구인지" 확인할 때 쓴다.
     * 예: 화면 상단에 "유저1님" 표시, 로그인 상태가 아니면 로그인 버튼 표시.
     *
     * <p>인증은 글·댓글 API 와 똑같이 {@link Rq#getActor()} — 실패하면 401-1/2/3.
     * (122강부터: 401-2·401-3 은 필터가, 401-1 은 시큐리티 인가(120강)가 컨트롤러 앞에서 낸다. 여기까지 오면 actor 가 있다)
     * 응답은 {@link MemberWithUsernameDto} 그대로 (91강): RsData 로 감싸지 않고, 본인 정보이므로 username 도 준다.
     * 로그인 응답과 달리 apiKey 는 다시 주지 않는다. (이미 가지고 있으니 요청할 수 있었다)
     * 인증 실패(401)는 여전히 RsData — 예외는 GlobalExceptionHandler 가 처리한다.
     *
     * <p>87강: 내 정보는 <b>최신성</b>이 보장돼야 한다 → 토큰의 값이 아니라 DB 의 값.
     * JWT 의 claims 는 "발급 시점" 의 사진이다. 그 뒤에 이름을 바꿨다면 토큰은 최대 20분 동안 옛 이름을 갖고 있다.
     * 게다가 토큰에는 가입일(createDate) 같은 정보가 아예 없다(86강에서 일부러 안 넣음).
     */
    @GetMapping("/me")
    @Transactional(readOnly = true)
    @Operation(summary = "내 정보")
    public MemberWithUsernameDto me() {
        // rq.getActor() 는 인증(누구인가?)에만 쓰고, 보여 줄 정보는 그 id 로 DB 에서 (87강)
        Member actor = memberService.findById(rq.getActor().getId()).get();

        return new MemberWithUsernameDto(actor); // 91강: 껍데기 없이 데이터만
    }
}
