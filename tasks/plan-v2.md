# Implementation Plan V2: 회원가입 · 로그인 · Authorization 헤더 · 인가 · Rq (slog 14181 18~34강)

Source spec: [`SPEC-V2.md`](../SPEC-V2.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#8 ~ #20)

## Overview

로그인 없이 DB 에서 apiKey 를 꺼내 쓰던 V1 → 가입·로그인으로 apiKey 를 **발급받고**, 표준 헤더로 **보내는** 구조로 바꾼다. (Part A, 18~24강)
이어서 헤더 누락도 RsData 로 응답하고, 수정·삭제에 **인가(본인만)** 를, 댓글 작성에 **인증** 을 붙인 뒤,
여섯 군데로 복붙된 인증 코드를 `Rq` 로 모은다. (Part B, 25~34강)

커밋 번호는 V1 에 이어서 `012` 부터 (011 = Part A 문서 커밋, 018 = Part B 문서 커밋).

## Architecture Decisions

Part A
- **회원 API 는 `ApiV1MemberController` (`/api/v1/members`)** — 강사 코드와 같은 경로·이름
- **로그인 응답 = `{ item: MemberDto, apiKey }`** — apiKey 는 MemberDto 에 넣지 않는다. 로그인 응답에서만 준다.
- **중복 체크는 서비스에서 (19강)** — 어떤 경로로 가입하든(API, 초기 데이터) 같은 규칙이 적용되도록
- **헤더 이름 `Authorization`, 값 `Bearer <apiKey>`** — HTTP 표준 위치. 쿼리스트링은 로그·기록에 남는다.
- **헤더 누락 처리는 25강으로 미룸** — 그 시점 동작을 테스트로 고정

Part B
- **인증 → 인가 순서**: 먼저 요청자를 확인(401)하고, 그 다음 대상의 작성자와 비교(403)한다.
- **작성자 비교는 id 로** (27강): `post.getAuthor()` 는 LAZY 프록시일 수 있어 객체 비교(`==`, `equals`)는 위험하다. `getId()` 는 프록시도 초기화 없이 돌려준다.
- **27~30강은 일부러 복붙**: 강의처럼 중복을 먼저 만들고, 33강에서 `Rq` 로 모으는 과정을 히스토리에 남긴다.
- **`Rq` = @RequestScope 빈** (31강): 요청마다 새 인스턴스. 싱글톤 컨트롤러에는 **프록시**가 주입되고, 프록시가 현재 요청의 실제 `Rq` 로 연결한다 (32강).
- **33강부터 401 코드 세분화**: 401-1(헤더 없음) / 401-2(Bearer 아님) / 401-3(없는 키). `replace` 대신 `startsWith` + `substring` → Part A 의 "접두어 없이도 통과" 한계가 해결된다.

## Task List

### Part A — Phase 1: 회원가입
- [x] #8 회원가입 API + MemberDto (18강) — M
- [x] #9 username 중복 체크를 서비스로 이동 (19강) — S

### Checkpoint
- [x] `./gradlew test` 통과, 중복 가입 409

### Part A — Phase 2: 로그인
- [x] #10 로그인 API, 성공 시 apiKey 반환 (20강) — M
- [x] #11 Postman 컬렉션: apiKey 콜렉션 변수 + 로그인 시 자동 갱신 (21~22강) — S

### Part A — Phase 3: 헤더
- [x] #12 apiKey 를 Authorization: Bearer 헤더로 (23~24강) — M

### Checkpoint: Part A Complete
- [x] SPEC-V2 Success Criteria 1~6
- [x] README 단계별 섹션 + 스크린샷, 강사 코드와 다른 점 표
- [x] push

### Part B — Phase 4: 오류 응답 · Postman
- [x] #13 MissingRequestHeaderException → RsData 400-1 (25강) — S
- [x] #14 Postman: 콜렉션 수준 Bearer 인증 상속 (26강) — S

### Part B — Phase 5: 인가 (복붙 단계)
- [x] #15 글 수정 인증 + 인가 (27강) — S
- [x] #16 글 삭제 인증 + 인가 (28강) — S
- [x] #17 댓글 작성 인증 (29강) — S
- [x] #18 댓글 수정·삭제 인증 + 인가 (30강) — M

### Checkpoint
- [x] `./gradlew test` 통과, 남의 글/댓글 수정·삭제 403-1

### Part B — Phase 6: Rq
- [x] #19 Rq @RequestScope 빈 + 프록시 동작 테스트 (31~32강) — S
- [x] #20 인증 로직을 Rq.getActor() 로 모으기 (33~34강) — M

### Checkpoint: Part B Complete
- [x] SPEC-V2 Success Criteria 7~12
- [x] README 단계별 섹션 + 스크린샷, 강사 코드와 다른 점 표
- [ ] push 는 요청 시

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Swagger UI 는 `Authorization` 이름의 헤더 파라미터를 무시(OpenAPI 규칙) → Swagger 로 인증 요청 테스트 불가 | Low | README 에 명시, Postman/curl 로 확인 |
| `authorization.replace("Bearer ", "")` 는 접두어가 없어도 통과 | Low | Part A 는 강사 계약 유지, 33강 `Rq` 에서 `startsWith` 로 해결 |
| 헤더 누락 시 RsData 가 아닌 오류 | Low | 25강에서 처리 |
| 테스트가 글/댓글을 수정·삭제하면 다른 테스트에 영향 | Med | 테스트 클래스 `@Transactional` 롤백 유지 확인 |
| `@RequestScope` 빈은 요청 밖(테스트 메서드, 초기 데이터)에서 쓰면 예외 | Med | `Rq` 는 컨트롤러에서만 사용, RqTest 에서 요청 밖 예외를 명시적으로 확인 |
| Postman 실행이 데이터를 바꿔 재실행 시 결과가 달라짐 | Low | 삭제는 방금 작성한 글로, 수정은 같은 값으로 |
| 33강에서 401 코드가 바뀌어 기존 테스트 기대값 변경 | Low | 그 시점 계약으로 테스트 수정 (삭제 금지 규칙) |
| dev DB(`db_dev`)에 이전 구조 데이터 | Low | 문제 시 로컬 파일 삭제 |

## Open Questions

- 없음 (SPEC-V2 Open Questions 1~9 제안대로)
