package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 우리 인증 방식(apiKey·JWT·쿠키)을 시큐리티가 이해하도록 "번역" 할 커스텀 필터. (105강~)
 *
 * <p>시큐리티는 우리 토큰을 모른다(99강). 시큐리티가 "인증됐나?" 를 판단하기 <b>전에</b>
 * 이 필터가 요청의 인증 정보를 읽어 처리해 둬야 한다(102강) → {@link SecurityConfig} 에서
 * {@code UsernamePasswordAuthenticationFilter} 앞에 끼운다.
 *
 * <p>하는 일:
 * <ul>
 *   <li>인증 정보가 없으면(비로그인) 그냥 통과 (110강)</li>
 *   <li>있으면 인증하고(33~112강에 {@code Rq.getActor()} 가 하던 규칙 그대로), 무효 accessToken 이면 재발급 (111강)</li>
 *   <li>인증 정보가 <b>틀렸으면</b> 컨트롤러까지 가지 않고 여기서 401 JSON 으로 응답 (112강)</li>
 *   <li>인증에 성공하면 그 사실을 {@link SecurityContextHolder} 에 적어 <b>시큐리티에게 알린다</b> (114강) → 인가는 시큐리티가 (119~120강)</li>
 *   <li>컨트롤러는 {@code rq.getActor()} 로 그 기록에서 회원을 복원한다 (123강. 122강에는 Rq 에도 따로 적었다)</li>
 * </ul>
 *
 * <p>인증 로직은 이제 <b>이 필터 한 곳</b>에만 있다. (111~121강에는 {@code Rq.getActor()} 도 같은 인증을 한 번 더 했다)
 *
 * <p>{@link OncePerRequestFilter}: 한 요청에 <b>딱 한 번</b>만 실행되는 필터의 부모 클래스.
 * {@code @Component} 로 등록한 필터는 스프링 부트가 일반 서블릿 필터로도 자동 등록하는데, 시큐리티 체인에도 넣었으니
 * 같은 요청에 두 번 불릴 수 있다. 부모 클래스가 "이미 실행됨" 표시를 요청에 남겨 두 번째는 건너뛴다.
 */
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    /**
     * 인증·인가 없이 열려 있어야 하는 API. (108강)
     * 예: 로그인 요청에 만료된 accessToken 쿠키나 틀린 apiKey 쿠키가 남아 있어도 로그인은 되어야 한다.
     *
     * <p>강사 코드는 가입을 {@code /api/v1/members/join} 으로 적었지만, 실제 가입 URL 은 {@code POST /api/v1/members} 다
     * (V2 부터 그대로). 그래서 이 저장소는 실제 URL 을 적었다.
     */
    private static final List<String> PERMIT_ALL_URIS = List.of(
            "/api/v1/members/login",
            "/api/v1/members/logout",
            "/api/v1/members"
    );

    // 108강: 요청 헤더·쿠키를 읽고(getHeader, getCookieValue), 응답에 쿠키·헤더를 쓰는(setCookie, setHeader) 방법은 Rq 에 이미 있다.
    // Rq 는 싱글톤이지만(123강) 안의 req·resp 프록시가 "지금 처리 중인 요청" 으로 연결된다 (35강).
    // 스프링 부트의 RequestContextFilter 가 시큐리티 체인보다 먼저 현재 요청을 등록해 두므로 필터 안에서도 쓸 수 있다
    private final Rq rq;
    // 111강: 토큰 해석(payload)·apiKey 조회·토큰 발급
    // 주의: 필터 → MemberService → PasswordEncoder 로 의존이 이어진다 → PasswordEncoder 를 SecurityConfig 에 두면 순환 → AppConfig 에 (108-2)
    private final MemberService memberService;
    // 125강: 오류 JSON 을 손으로 쓰지 않고 Jackson 으로. 스프링 부트가 미리 만들어 둔 ObjectMapper 빈을 주입받는다
    // (Spring Boot 4 = Jackson 3 → 패키지가 com.fasterxml.jackson 이 아니라 tools.jackson)
    private final ObjectMapper objectMapper;

    /**
     * 요청마다 한 번 실행된다. 인증을 시도하고, 통과하면 {@code filterChain.doFilter} 로 다음 필터 → ... → 컨트롤러로 넘긴다.
     *
     * <p>112강: 인증 중 {@link ServiceException} 이 나면 다음으로 넘기지 않고 여기서 바로 오류 JSON 을 쓴다.
     * 필터는 컨트롤러 <b>밖</b>이라 {@code GlobalExceptionHandler}({@code @RestControllerAdvice}) 가 잡아 주지 못하기 때문이다.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        // 105강: System.out.println 대신 로거. logger 는 부모(GenericFilterBean)가 준비해 둔 것
        // DEBUG 레벨이라 스프링 부트 기본(INFO)에서는 안 보인다 → application.yaml 에서 com.back 을 DEBUG 로 (105-4, 106강)
        logger.debug("Processing request for " + request.getRequestURI());

        try {
            authenticate(request);
        } catch (ServiceException e) {
            // 112강: 잡지 않으면 예외가 서블릿 컨테이너까지 올라가 500 오류 페이지가 된다(111강 상태). 계약대로 401 JSON 을 직접 쓴다.
            writeErrorResponse(response, e.getRsData());
            return; // 다음 필터로 넘기지 않는다 = 컨트롤러는 실행되지 않는다 (107강 실험 1 과 같은 원리)
        }

        // try 밖에 둔 이유: 이 아래(다른 필터·컨트롤러)에서 난 예외까지 "인증 실패" 로 바꿔 버리지 않게.
        // 컨트롤러의 ServiceException 은 지금처럼 GlobalExceptionHandler 가 처리한다.
        // 다음 필터로 넘긴다. 이 줄이 없으면 요청이 여기서 끝나 컨트롤러에 도착하지 못한다 (107강 실험 2)
        filterChain.doFilter(request, response);
    }

    /**
     * 요청의 인증 정보를 확인한다. 인증할 필요가 없는 요청이면 아무것도 하지 않고 돌아온다. (108~111강)
     *
     * @throws ServiceException 인증 정보를 보냈는데 틀렸을 때 (401-2 형식, 401-3 없는 apiKey)
     */
    private void authenticate(HttpServletRequest request) {
        // 108강: API 가 아니면(Swagger·H2 콘솔·favicon 등) 우리 인증과 무관
        if (!request.getRequestURI().startsWith("/api/")) return;

        // 108강: 인증이 필요 없는 API
        if (PERMIT_ALL_URIS.contains(request.getRequestURI())) return;

        String apiKey;
        String accessToken;

        // 108강: Rq.getActor() 가 하던 규칙 그대로 — 헤더가 있으면 헤더만, 없으면 쿠키 (51·75강)
        String headerAuthorization = rq.getHeader("Authorization", "");

        if (!headerAuthorization.isBlank()) {
            // 112강: 이제 필터가 예외를 JSON 으로 바꿀 수 있으므로 강사 코드처럼 여기서 던진다 (071 에서는 Rq 에 맡겼다)
            if (!headerAuthorization.startsWith("Bearer "))
                throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

            // "Bearer {apiKey} {accessToken}" → 최대 3조각 (75강)
            String[] headerAuthorizationBits = headerAuthorization.split(" ", 3);

            apiKey = headerAuthorizationBits[1];
            accessToken = headerAuthorizationBits.length == 3 ? headerAuthorizationBits[2] : "";
        } else {
            apiKey = rq.getCookieValue("apiKey", "");
            accessToken = rq.getCookieValue("accessToken", "");
        }

        // 108강: 제대로 꺼냈는지 눈으로 확인하는 용도. 비밀값이므로 운영(INFO)에서는 찍히지 않는 DEBUG 로만.
        logger.debug("apiKey : " + apiKey);
        logger.debug("accessToken : " + accessToken);

        boolean isApiKeyExists = !apiKey.isBlank();
        boolean isAccessTokenExists = !accessToken.isBlank();

        // 110강: 인증 정보가 하나도 없다 = 로그인 안 한 요청. 막지 않고 그냥 통과시킨다.
        // 글 목록·단건 조회처럼 비로그인도 쓰는 API 가 있다. "누구인지 확인" 은 이 필터, "들어가도 되는지" 판단은 다른 곳의 일
        // (120강부터 시큐리티 인가 설정 — /api/*/** authenticated). 신분증 확인 담당과 입장 결정 담당을 나눈다.
        if (!isApiKeyExists && !isAccessTokenExists) {
            logger.debug("인증 정보 없음 → 그냥 통과 (110강)");
            return;
        }

        // 111강: 여기부터 33~112강의 Rq.getActor() 인증 로직. 122강에서 Rq 쪽을 지워 이제 여기에만 있다
        Member member = null;
        boolean isAccessTokenValid = false;

        // ① accessToken 우선: 유효하면 DB 조회 없이 payload 로 회원 객체를 만든다 (84강)
        if (isAccessTokenExists) {
            Map<String, Object> payload = memberService.payload(accessToken); // 위조·만료·형식 오류 → null

            if (payload != null) {
                int id = (int) payload.get("id");
                String username = (String) payload.get("username");
                String name = (String) payload.get("name");

                member = new Member(id, username, name);
                isAccessTokenValid = true;
            }
        }

        // ② accessToken 이 없거나 무효면 apiKey 로. 보낸 apiKey 가 틀렸다 = "가짜 신분증" → 여기서 막는다
        if (member == null) {
            member = memberService
                    .findByApiKey(apiKey)
                    .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
        }

        // ③ 88강: 토큰을 보냈는데 무효였다(만료 등) → apiKey 로 확인한 회원의 새 토큰을 쿠키·응답 헤더로 내려 준다
        //    111~121강에는 rq.getActor() 도 같은 판단을 해서 Set-Cookie 가 2개였다. 122강부터 여기서 한 번만
        if (isAccessTokenExists && !isAccessTokenValid) {
            String actorAccessToken = memberService.genAccessToken(member);

            rq.setCookie("accessToken", actorAccessToken);
            rq.setHeader("Authorization", actorAccessToken);
        }

        logger.debug("인증 성공 : " + member.getUsername());

        // 122강에는 여기서 rq.setActor(member) 로 Rq 에도 적었다.
        // 123강: 컨트롤러는 rq.getActor() 로 아래 SecurityContext 의 SecurityUser 에서 회원을 복원한다 → 적는 곳은 한 곳
        setAuthentication(member);
    }

    /**
     * 우리 방식으로 확인한 회원을 시큐리티가 이해하는 모양으로 바꿔 {@link SecurityContextHolder} 에 적는다. (114강)
     *
     * <p>왜 필요한가: 시큐리티는 {@link Member} 를 모른다. 우리가 JWT·apiKey 로 신원을 확인해도, 알려 주지 않으면
     * 시큐리티 입장에서 이 요청은 여전히 "익명" 이다. 시큐리티가 아는 말({@link UserDetails}, {@link Authentication})로 번역해 준다.
     * (애초에 시큐리티의 로그인 폼 방식으로 로그인했다면 시큐리티가 알아서 하는 일이다)
     *
     * <p>{@code SecurityContextHolder} = "이 요청을 보낸 사람이 누구인지" 적어 두는 요청별 메모장 (114강).
     * 요청마다 따로(스레드별) 관리되고, 요청이 끝나면 시큐리티({@code SecurityContextHolderFilter})가 비운다.
     * 이 필터 뒤의 인가 필터(119강~)가 이 메모를 보고 "들어가도 되는가" 를 판단한다.
     */
    private void setAuthentication(Member member) {
        // 118강: 관리자면 ROLE_ADMIN 권한. 시큐리티는 이 목록만 보고 인가한다 (119강 hasRole("ADMIN"))
        // "ROLE_" 접두사 = 역할(role)이라는 시큐리티의 이름 규칙. hasRole("ADMIN") 은 "ROLE_ADMIN" 을 찾는다.
        // 관리자 판단 규칙은 여전히 Member.isAdmin() 한 곳 (093). 토큰으로 만든 회원도 username 이 있어 판단 가능
        Collection<? extends GrantedAuthority> authorities = member.isAdmin()
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                : List.of();

        // 114강에서는 시큐리티 기본 User(username 뿐). 115강: id·name 도 담는 SecurityUser 로.
        // 비밀번호 칸은 없다 — 인증(신원 확인)은 이미 우리가 끝냈다 (116강)
        UserDetails user = new SecurityUser(
                member.getId(),
                member.getUsername(),
                member.getName(),
                authorities
        );

        // 권한 목록을 받는 생성자 = "인증 완료" 표시(isAuthenticated() == true) 가 된 토큰.
        // (권한 없이 username·password 만 받는 생성자는 "아직 확인 전인 로그인 시도" 를 뜻한다)
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user,                  // principal: 누구인가
                user.getPassword(),    // credentials: 무엇으로 증명했나 (쓰지 않음)
                user.getAuthorities()  // 무엇을 할 수 있나
        );

        // 이 줄 이후부터 시큐리티는 이 요청을 "인증된 사용자의 요청" 으로 본다
        SecurityContextHolder
                .getContext()
                .setAuthentication(authentication);
    }

    /**
     * 인증 실패를 컨트롤러 오류 응답과 같은 모양의 JSON 으로 쓴다. (112강)
     *
     * <p>{@code charset=UTF-8} 을 꼭 붙인다: 서블릿 응답의 기본 문자 인코딩은 ISO-8859-1 이라, 없으면 한글 msg 가 {@code ?} 로 깨진다.
     * (강사 코드는 {@code application/json} 만 지정)
     *
     * <p>112~124강은 문자열 템플릿으로 JSON 을 만들었다. 템플릿은 값을 <b>그대로 끼워 넣을 뿐</b>이라
     * msg 에 따옴표·역슬래시·줄바꿈이 있으면 깨진 JSON 이 된다(테스트 t11). 125강: Jackson 이 {@link RsData} 를 직렬화한다.
     * 덤으로 컨트롤러 오류 응답(GlobalExceptionHandler → RsData)과 <b>모양이 같아진다</b> — {@code data: null} 키까지.
     */
    private void writeErrorResponse(HttpServletResponse response, RsData<Void> rsData) throws IOException {
        response.setStatus(rsData.statusCode());               // "401-3" → 401
        response.setContentType("application/json;charset=UTF-8");
        // RsData 의 statusCode 는 @JsonIgnore 라 JSON 에 나오지 않는다 (HTTP 상태로 이미 전달)
        response.getWriter().write(
                objectMapper.writeValueAsString(rsData)
        );
    }
}
