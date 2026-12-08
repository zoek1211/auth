# Implementation Plan V2: 회원가입 · 로그인 · Authorization 헤더 (slog 14181 18~24강)

Source spec: [`SPEC-V2.md`](../SPEC-V2.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#8 ~ #12)

## Overview

로그인 없이 DB 에서 apiKey 를 꺼내 쓰던 V1 → 가입·로그인으로 apiKey 를 **발급받고**, 표준 헤더로 **보내는** 구조로 바꾼다.
커밋 번호는 V1 에 이어서 `012` 부터 (011 = 이 문서 커밋).

## Architecture Decisions

- **회원 API 는 `ApiV1MemberController` (`/api/v1/members`)** — 강사 코드와 같은 경로·이름
- **로그인 응답 = `{ item: MemberDto, apiKey }`** — apiKey 는 MemberDto 에 넣지 않는다. 로그인 응답에서만 준다.
- **중복 체크는 서비스에서 (19강)** — 어떤 경로로 가입하든(API, 초기 데이터) 같은 규칙이 적용되도록
- **헤더 이름 `Authorization`, 값 `Bearer <apiKey>`** — HTTP 표준 위치. 쿼리스트링은 로그·기록에 남는다.
- **헤더 누락 처리는 25강으로 미룸** — 현재 동작을 테스트로 고정

## Task List

### Phase 1: 회원가입
- [ ] #8 회원가입 API + MemberDto (18강) — M
- [ ] #9 username 중복 체크를 서비스로 이동 (19강) — S

### Checkpoint
- [ ] `./gradlew test` 통과, 중복 가입 409

### Phase 2: 로그인
- [ ] #10 로그인 API, 성공 시 apiKey 반환 (20강) — M
- [ ] #11 Postman 컬렉션: apiKey 콜렉션 변수 + 로그인 시 자동 갱신 (21~22강) — S

### Phase 3: 헤더
- [ ] #12 apiKey 를 Authorization: Bearer 헤더로 (23~24강) — M

### Checkpoint: Complete
- [ ] SPEC-V2 Success Criteria 1~6
- [ ] README 단계별 섹션 + 스크린샷, 강사 코드와 다른 점 표
- [ ] push 는 요청 시

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Swagger UI 는 `Authorization` 이름의 헤더 파라미터를 무시(OpenAPI 규칙) → Swagger 로 글 작성 테스트 불가 | Low | README 에 명시, Postman/curl 로 확인 |
| `authorization.replace("Bearer ", "")` 는 접두어가 없어도 통과 | Low | 강사 계약 유지, 주석과 Q&A 로 한계 설명 |
| 헤더 누락 시 RsData 가 아닌 오류 | Low | 25강 범위, 현재 동작 테스트로 고정 |
| dev DB(`db_dev`)에 이전 구조 데이터 | Low | 문제 시 로컬 파일 삭제 |

## Open Questions

- 없음 (SPEC-V2 Open Questions 1~4 제안대로)
