package com.back.domain.member.member.service;

import org.springframework.stereotype.Service;

/**
 * 인증 토큰(액세스 토큰, JWT) 담당 서비스. (64강~)
 *
 * <p><b>왜 필요한가</b> (60~63강): 지금은 인증이 필요한 요청마다 {@code SELECT ... WHERE api_key = ?} 를 실행한다.
 * apiKey 는 "일련번호로 은행 DB 를 조회해야 진짜인지 아는 지폐"다.
 * JWT 액세스 토큰은 "전문가가 지폐 자체만 보고 위조를 가려내는" 방식 — 우리 <b>시크릿 키</b>로 서명했는지만 확인하면 되므로 DB 가 필요 없다.
 *
 * <p>설계 (65강): 이 서비스는 오직 {@link MemberService} 만 사용한다. 컨트롤러·Rq 는 MemberService 를 통해서 토큰을 다룬다.
 */
@Service
public class AuthTokenService {
}
