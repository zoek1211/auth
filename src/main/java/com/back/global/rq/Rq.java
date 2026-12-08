package com.back.global.rq;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/**
 * Rq = Request 의 줄임말. 컨트롤러들이 공통으로 쓰는 "현재 요청" 관련 기능을 모아둘 곳. (31강)
 *
 * <p>24강까지(021~024) 글·댓글 컨트롤러 6곳에 "헤더 → apiKey → 회원" 코드가 복붙됐다.
 * 33강에서 그 코드를 이 클래스의 {@code getActor()} 로 옮긴다. 이 커밋(31~32강)에서는 빈과 스코프만 먼저 준비한다.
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
public class Rq {
}
