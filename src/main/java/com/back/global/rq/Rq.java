package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/**
 * Rq = Request 의 줄임말. 컨트롤러들이 공통으로 쓰는 "현재 요청" 관련 기능을 모아둔 곳. (31강)
 *
 * <p>27~30강(이 저장소 021~024)에서 글·댓글 컨트롤러 6곳에 "헤더 → apiKey → 회원" 코드가 복붙됐다.
 * 33강에서 그 코드를 {@link #getActor()} 하나로 모았다. 컨트롤러는 이제 {@code rq.getActor()} 한 줄이면 된다.
 *
 * <p>34강: Rq 는 비즈니스 로직(서비스)이 아니라 <b>컨트롤러 수준의 중복</b>(요청에서 무언가 꺼내기)을 모으는 역할이다.
 * 그래서 서비스가 아니라 global/rq 에 두고, 컨트롤러에서만 쓴다.
 *
 * <h3>왜 @RequestScope 인가?</h3>
 * <ul>
 *   <li>기본 스코프(싱글톤) 빈은 앱 전체에 1개 → 모든 요청이 공유한다. "현재 요청"의 정보를 필드에 담으면 요청끼리 섞인다.</li>
 *   <li>@RequestScope 빈은 <b>HTTP 요청마다 새로 생기고 요청이 끝나면 버려진다.</b> → 요청별 상태를 안전하게 가질 수 있다.</li>
 * </ul>
 *
 * <h3>싱글톤 컨트롤러에 요청마다 다른 Rq 를 어떻게 주입하나? (32강)</h3>
 * 컨트롤러는 앱 시작 시 1번 만들어지는데, 그때는 아직 요청이 없다.
 * 그래서 스프링은 진짜 Rq 대신 <b>프록시(대리 객체)</b>를 주입한다.
 * 프록시의 메서드를 호출하면 그 순간의 "현재 요청"에 붙은 실제 Rq 를 찾아(없으면 만들어) 호출을 넘긴다.
 * <ul>
 *   <li>같은 요청 안에서 rq 를 여러 번 써도 실제 Rq 는 1개 (매번 새로 생기지 않는다)</li>
 *   <li>요청이 다르면 실제 Rq 도 다르다 (F5 두 번 = 요청 2개 = Rq 2개)</li>
 *   <li>요청 밖(앱 시작 시 초기 데이터, 테스트 메서드 본문 등)에서 쓰면 예외</li>
 * </ul>
 * 이 동작은 {@code RqTest} 가 증명한다. (강사는 31강에서 println 으로 확인)
 */
@Component
// = @Scope(value = "request", proxyMode = ScopedProxyMode.TARGET_CLASS)
// TARGET_CLASS: 인터페이스가 없으므로 Rq 를 상속한 CGLIB 프록시를 만든다.
@RequestScope
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    // 현재 요청. 이것도 실제로는 프록시가 주입되어 "지금 처리 중인 요청"으로 연결된다.
    // (Rq 자체가 요청마다 만들어지므로 여기서는 생성될 때의 그 요청이라고 생각해도 된다)
    private final HttpServletRequest req;

    /**
     * 현재 요청을 보낸 회원(actor)을 돌려준다. (33강)
     *
     * <p>{@code Authorization: Bearer <apiKey>} 헤더를 읽어 apiKey 의 주인을 찾는다.
     * 실패하면 {@link ServiceException} → GlobalExceptionHandler 가 RsData + 401 로 응답.
     *
     * <ul>
     *   <li>401-1 헤더 없음/빈 값</li>
     *   <li>401-2 "Bearer " 로 시작하지 않음</li>
     *   <li>401-3 그런 apiKey 를 가진 회원이 없음</li>
     * </ul>
     *
     * @return 인증된 회원 (절대 null 아님)
     */
    public Member getActor() {
        // @RequestHeader 대신 요청 객체에서 직접 꺼낸다.
        // → 헤더가 없으면 MissingRequestHeaderException(400) 이 아니라 null → 우리가 정한 401-1 로 응답할 수 있다.
        //   (헤더가 없다 = "누군지 모른다" 이므로 400 보다 401 이 의미상 맞다)
        String headerAuthorization = req.getHeader("Authorization");

        if (headerAuthorization == null || headerAuthorization.isBlank())
            throw new ServiceException("401-1", "Authorization 헤더가 존재하지 않습니다.");

        // 016~024 의 replace("Bearer ", "") 는 접두어가 없어도 통과시켰다. 이제 형식을 확인한다.
        if (!headerAuthorization.startsWith("Bearer "))
            throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

        // "Bearer " 뒤만 잘라낸다. (replace 는 문자열 중간의 "Bearer " 까지 지워버릴 수 있다)
        String apiKey = headerAuthorization.substring("Bearer ".length()).trim();

        return memberService
                .findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }
}
