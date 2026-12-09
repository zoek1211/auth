# Implementation Plan V3: Rq 싱글톤 · 엔티티 권한 체크 · 내 정보 · HttpOnly 쿠키 인증 (slog 14181 35~52강)

Source spec: [`SPEC-V3.md`](../SPEC-V3.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#21 ~ #30)

## Overview

V2 에서 만든 인증·인가 구조를 다듬고(Part A, 35~40강), 브라우저 클라이언트를 위해 apiKey 를 **HttpOnly 쿠키**로도 주고받게 한다(Part B, 41~52강).

커밋 번호는 V2 에 이어서 `028` 부터 (028 = 이 문서 커밋, 029~038 = 구현, 039 = 정리 docs).

## Architecture Decisions

Part A
- **`Rq` 는 싱글톤** (35강): Rq 는 요청별 값을 필드에 저장하지 않고 `HttpServletRequest` 를 읽기만 한다.
  싱글톤 빈에 주입되는 `HttpServletRequest` 는 스프링이 만든 **프록시**라 호출 순간의 현재 요청으로 연결된다. → Rq 자체는 요청마다 만들 필요가 없다.
  (요청별 값을 필드에 담게 되면 그때는 다시 `@RequestScope`)
- **권한 체크는 엔티티가** (36강): "이 회원이 이 글을 수정할 수 있나"는 글의 규칙 → `Post.checkActorCanModify(actor)`.
  컨트롤러는 "누가(rq) 무엇을(post) 하려 한다"만 말한다. 비즈니스 로직을 담을 수 있는 곳 = 서비스, 엔티티.
- **수정 403-1 / 삭제 403-2** (36강): 같은 HTTP 403 안에서 상황을 구분하는 뒷자리
- **권한 테스트는 꼼꼼하게** (37강): `@Valid` 검증은 프레임워크가 해주지만 권한 체크는 사람이 짠다 → 요청 × (401, 403) 표를 채운다
- **내 정보는 `MemberDto`** (40강): 로그인 응답과 달리 apiKey 를 다시 주지 않는다

Part B
- **apiKey 저장 위치** (41~47강): 로컬 스토리지는 JS 로 읽힌다 → XSS 한 번에 탈취. HttpOnly 쿠키는 JS 로 못 읽고, 브라우저가 자동 전송한다.
- **쿠키는 서버가 만든다** (48강): 로그인 응답의 `Set-Cookie`. 쿠키 생성 보일러플레이트는 `Rq.setCookie` 로 (컨트롤러 수준 공통 기능 = Rq)
- **`Path=/`** (49강): 없으면 쿠키 경로가 로그인 URL 기준(`/api/v1/members`)이 되어 `/api/v1/posts` 로는 안 간다
- **헤더 우선, 없으면 쿠키** (51강): 앱은 헤더, 웹은 쿠키. 둘 다 받으면 어느 클라이언트든 같은 API
- **`Optional` 로 null 처리** (52강): `req.getCookies()` 는 쿠키가 없으면 빈 배열이 아니라 **null**

## Task List

### Part A — Phase 1: Rq · 엔티티 권한
- [ ] #21 Rq 에서 @RequestScope 제거, RqTest 새 계약 (34~35강) — S
- [ ] #22 권한 체크를 엔티티로, 삭제 403-2 (36강) — M

### Part A — Phase 2: 권한 테스트 보강
- [ ] #23 401-1 "로그인 후 이용해주세요." (37강) — S
- [ ] #24 글 권한 메시지에 번호 + 글 테스트 보강 (38강) — S
- [ ] #25 댓글 권한 메시지에 번호 + 댓글 테스트 보강 (39강) — S

### Part A — Phase 3: 내 정보
- [ ] #26 GET /api/v1/members/me (40강) — S

### Checkpoint: Part A Complete
- [ ] SPEC-V3 Success Criteria 1~6

### Part B — Phase 4: 쿠키 발급
- [ ] #27 로그인 시 apiKey 쿠키, Rq.setCookie (41~48강) — M
- [ ] #28 쿠키 Path=/, HttpOnly (49~50강) — S

### Part B — Phase 5: 쿠키 인증
- [ ] #29 인증 시 쿠키도 확인 (51강) — M
- [ ] #30 getActor 리팩토링: getHeader / getCookieValue (52강) — S

### Checkpoint: Part B Complete
- [ ] SPEC-V3 Success Criteria 7~11
- [ ] README 단계별 섹션 + 스크린샷, 41~47강 이론, 강사 코드와 다른 점 표
- [ ] push 는 요청 시

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| 싱글톤 Rq 에 실수로 요청별 필드를 추가하면 요청끼리 섞임 | High | Rq Javadoc 에 규칙 명시, RqTest 로 "요청을 번갈아도 섞이지 않음" 확인 |
| 싱글톤에 `HttpServletResponse` 주입 — 요청 밖에서 호출 시 예외 | Low | Rq 는 컨트롤러에서만 사용 (V2 와 같은 규칙) |
| 엔티티 권한 체크에서 LAZY 프록시 author 비교 | Med | V2 처럼 id 로 비교 (`getId()` 는 프록시 초기화 없이 반환) |
| 36~39강에서 403 코드·메시지가 바뀌어 기존 테스트 기대값 변경 | Low | 그 시점 계약으로 테스트 수정 (삭제 금지) |
| Postman 쿠키 저장소 때문에 51강 이후 "인증 없음" 요청이 통과 | Med | 해당 요청 전에 쿠키 삭제, README 에 50강 현상으로 기록 |
| `req.getCookies()` 가 null | Med | 51강 구현에서 null 체크, 52강에서 Optional |
| dev DB(`db_dev`)에 이전 데이터 | Low | srv 스크립트가 시작 전에 삭제 |

## Open Questions

- 없음 (SPEC-V3 Open Questions 1~8 제안대로)
