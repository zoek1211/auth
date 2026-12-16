# Implementation Plan V7: 시큐리티 마무리 (slog 14181 123~132강)

Source spec: [`SPEC-V7.md`](../SPEC-V7.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#70 ~ #81)

## Overview

V6 에서 시큐리티에게 인증 결과를 알렸으니, 이제 **시큐리티를 유일한 출처**로 삼는다(`Rq.actor` 제거).
그다음 오류 JSON 을 Jackson 으로 바꾸고, 테스트·설정·쿠키·CORS 를 정리해 4부(스프링 시큐리티)를 마무리한다.

커밋 번호는 V6 에 이어서 `090` 부터 (090 = 이 문서 커밋, 091~102 = 구현, 103 = 정리 docs).

## Architecture Decisions

- **인증 결과의 출처는 하나** (123강): `SecurityContextHolder` 의 `SecurityUser` 에 id·username·name 이 있으니 `Member` 를 복원할 수 있다.
  → `Rq` 에 요청별 필드가 없어져 다시 싱글톤(35강 조건). 필터는 `rq.setActor` 를 하지 않는다
- **JSON 은 손으로 만들지 않는다** (125~127강): 문자열 템플릿은 따옴표·역슬래시를 이스케이프하지 않는다. Jackson 으로 직렬화
- **`ObjectMapper` 는 하나** (127강): 메모리 때문이 아니라 `application.yml` 의 Jackson 설정이 적용된 **같은** 직렬화 규칙을 쓰기 위해
- **`standard` 는 스프링을 모른다** (127-2): `Ut` 가 `AppConfig` 를 import 하면 다른 프로젝트로 못 가져간다 → `AppConfig`(global) 가 `Ut.json` 에 넣어 준다
- **`UserDetailsService` 는 테스트용** (130강): REST API 의 인증은 여전히 우리 필터. `@WithUserDetails` 가 회원을 불러올 통로로만 쓴다
- **인증 방식 테스트는 그대로** (130강): `@WithUserDetails` 는 필터를 건너뛴 "이미 인증됨" 상태 → apiKey·JWT·쿠키 자체를 검증하는 테스트에는 쓰지 않는다
- **CORS 는 시큐리티에서** (132강): preflight(`OPTIONS`)는 인증 정보가 없으므로, 시큐리티가 먼저 막기 전에 CORS 처리가 되어야 한다

## Task List

### Phase 1: 인증 결과 출처 하나로 (123~124강)
- [x] #70 Rq.getActor 는 Principal 로부터 복원, @RequestScope 제거 (123강) — M

### Phase 2: Jackson (125~127강)
- [x] #71 필터 오류 JSON → ObjectMapper (125강) — S
- [x] #72 EntryPoint·AccessDeniedHandler → ObjectMapper (125-3) — S
- [x] #73 Ut.json.toString (126강) — S
- [x] #74 Ut.json 이 스프링 ObjectMapper 사용 — AppConfig 를 바라봄 (127강) — S
- [x] #75 Ut 가 AppConfig 를 모르게 (127-2) — S

### Phase 3: 점검·정리 (128~129강)
- [x] #76 @Operation·@Transactional 점검 테스트 (128강) — S
- [x] #77 안 쓰는 시큐리티 기능 끄기 (129강) — S

### Phase 4: 테스트 보일러플레이트 (130강)
- [x] #78 CustomUserDetailsService + @WithUserDetails 관리자 테스트 (130, 130-2) — M
- [x] #79 나머지 테스트 @WithUserDetails (130-3) — M

### Phase 5: 쿠키·CORS (131~132강)
- [x] #80 쿠키 Secure·SameSite·Max-Age (131강) — S
- [x] #81 CORS 를 시큐리티로 (132강) — S

### Checkpoint
- [x] `./gradlew test` 통과, Postman CLI 전체 통과, curl 로 쿠키 속성·CORS·오류 JSON 확인, README 정리

## Risks and Mitigations

| 위험 | 영향 | 대응 |
|---|---|---|
| `RqTest` 가 `@RequestScope`·`setActor` 를 증명 | 123강에서 계약이 바뀌어 실패 | `SecurityContextHolder` 기반 복원·싱글톤을 증명하는 테스트로 교체 |
| 오류 JSON 에 `data: null` 이 생김 | 본문 전체를 비교하는 테스트가 있으면 실패 | `jsonPath` 로 키별 확인. `data` 키가 있다는 것을 새 계약으로 고정 |
| `Ut.json` 의 static `ObjectMapper` 가 주입 전이면 null | 스프링 밖 단위 테스트·초기화 순서에서 NPE | 앱 요청 시점에는 주입 완료. 예외를 삼키지 않아 원인이 드러나게(Open Question 1) |
| 강사 `130` 은 테스트 실패 커밋 | 커밋마다 통과 규칙 위반 | `130`+`130-2` 한 커밋, 실패는 실행 캡처로 |
| `@WithUserDetails` 는 필터를 거치지 않음 | 인증 방식 테스트에 쓰면 아무것도 검증하지 못한다 | 헤더·쿠키·토큰 검증 테스트는 그대로 둔다 |
| `Secure` 쿠키와 `http://localhost` | curl·Postman 이 쿠키를 안 보내면 실행 확인 실패 | 실제로 실행해서 확인, 결과를 README 에 |
| `Domain=localhost` 고정 | 다른 호스트(예: 127.0.0.1)로 접속하면 쿠키가 안 붙는다 | 강사 코드대로 두고 README "남은 문제" 에 |
