# Implementation Plan V6: 스프링 시큐리티로 인증 결과 전달 · 선언적 인가 (slog 14181 113~122강)

Source spec: [`SPEC-V6.md`](../SPEC-V6.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#62 ~ #69)

## Overview

V5 에서 만든 `CustomAuthenticationFilter` 의 인증 결과를 **시큐리티에게 알려 주고**(SecurityContext), 인가를 컨트롤러의 if 문에서
`SecurityConfig` 의 **선언**으로 옮긴다. 마지막으로 `Rq.getActor()` 의 중복 인증을 없앤다.

커밋 번호는 V5 에 이어서 `077` 부터 (077 = 이 문서 커밋, 078~085 = 구현, 086 = 정리 docs).

## Architecture Decisions

- **인증은 우리 방식, 인가는 시큐리티 방식** (116~117강): 시큐리티의 비밀번호 인증(`UsernamePasswordAuthenticationFilter`)은 쓰지 않는다.
  우리 필터가 신원을 확인한 뒤, 그 결과를 시큐리티가 아는 모양(`UserDetails` + `Authentication`)으로 **번역**해 `SecurityContextHolder` 에 넣는다
- **`SecurityUser extends User`** (115강): 시큐리티 기본 `User` 에는 id·name 이 없다. 비밀번호 칸은 쓰지 않으므로 `""`
- **관리자 = `ROLE_ADMIN`** (118강): `hasRole("ADMIN")` 은 권한 이름 `ROLE_ADMIN` 을 찾는다(`ROLE_` 접두사 규칙)
- **규칙 순서** (119강): `authorizeHttpRequests` 는 위에서부터 처음 맞는 규칙 하나만 적용 → 좁은 규칙을 위에
- **실패 응답도 우리 모양** (119-3): EntryPoint(인증 안 됨 → 401-1), AccessDeniedHandler(권한 없음 → 403-1)
- **"작성자인가?" 는 시큐리티 인가가 아니다** (117강): URL 단위 접근만 시큐리티. 글 수정 권한(작성자 확인)은 그대로 컨트롤러·엔티티
- **Rq 는 다시 요청 스코프** (122강): 요청별 값(`actor`)을 필드로 갖게 되므로 싱글톤이면 요청끼리 섞인다 (35강에서 예고한 조건)

## Task List

### Phase 1: 시큐리티에게 인증 결과 알리기 (113~118강)
- [x] #62 필터 인증 결과 → SecurityContextHolder (113~114강) — S
- [x] #63 SecurityUser (115~117강) — S
- [x] #64 ROLE_ADMIN (118강) — S

### Phase 2: 선언적 인가 (119~121강)
- [x] #65 `/api/*/adm/**` hasRole — 기본 실패 응답 재현 (119강) — S
- [x] #66 EntryPoint·AccessDeniedHandler JSON (119-3) — S
- [x] #67 관리자 액션 수동 인가 제거 (119-4) — S
- [x] #68 `/api/*/**` authenticated + 121강 실험 (120~121강) — M

### Phase 3: Rq 정리 (122강)
- [x] #69 Rq.getActor 는 꺼내기만, @RequestScope (122강) — M

### Checkpoint
- [x] `./gradlew test` 통과, Postman CLI 전체 통과, curl 로 401/403 JSON·재발급 쿠키 1개 확인, README 정리

## Risks and Mitigations

| 위험 | 영향 | 대응 |
|---|---|---|
| 요청이 끝나면 시큐리티가 컨텍스트를 비움 | MockMvc 결과로 `SecurityContext` 를 확인할 수 없다 | 필터를 직접 실행하고 다음 필터 자리의 람다에서 확인 |
| `hasRole` 만 넣은 중간 상태(119강) | 관리자 테스트(403-1 JSON) 실패 | 081 은 실제 기본 응답을 테스트로 고정, 082 에서 계약 복원 |
| 시큐리티가 막으면 컨트롤러에 안 감 | `handler().methodName(...)` 확인하는 테스트 실패 | 그 시점 계약대로 `handler == null` 로 (V5 073 과 같은 방식) |
| `RqTest` 가 싱글톤·`getActor` 인증을 증명 | 122강에서 계약이 바뀌어 실패 | 요청 스코프 프록시·`setActor`/`getActor` 를 증명하는 테스트로 교체 |
| 요청 스코프 빈을 필터에서 사용 | 요청 컨텍스트가 없으면 예외 | 스프링 부트의 `RequestContextFilter`(-105)가 시큐리티 체인(-100)보다 먼저 → 실행으로 확인 |
| (진행 중 발견) Rq 의 "apiKey 필수" 검사가 함께 사라짐 | apiKey 없이 유효한 토큰만 → 401-1 이던 것이 200 | 강사 필터와 같은 동작이라 따른다. 회원 t21 을 새 계약으로, README 085 에 계약 변화 표 |
