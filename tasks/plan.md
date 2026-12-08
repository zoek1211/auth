# Implementation Plan: API KEY 인증 (slog 14181 1~17강)

Source spec: `SPEC.md`

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#1 ~ #7)

## Overview

068 기반 코드를 가져온 뒤, Member 도입 → 작성자 연관관계 → username → password → ServiceException → apiKey 순으로
인증 수단을 진화시킨다. 각 이슈 = 한 커밋이며, 커밋 메시지에 `closes #N` 과 강의 번호를 남긴다.

## Architecture Decisions

- **068 반입은 squash 단일 커밋** — 강의 `002`와 동일. 기반 저장소 히스토리는 가져오지 않는다.
- **Spring Boot 4.2.0, 현 Gradle Wrapper 유지** — 068(4.1.2)의 버전으로 내리지 않는다.
- **`com.back` 패키지 / `BackApplication`** — 강사 코드와 경로 호환 (18강 이후 따라가기 쉽게).
- **인증은 컨트롤러에서 `MemberService`로 직접 조회** — 15강 시점 설계. Rq/인터셉터 추상화는 후속 강의 몫.
- **실패 응답 = `ServiceException` → `GlobalExceptionHandler`** — resultCode 앞자리를 HTTP 상태코드로.
- **진화 단계마다 그 시점 계약의 테스트를 둔다** — username/password 단계 테스트는 apiKey 전환 시 교체.

## Task List

### Phase 1: Foundation
- [x] #1 068 기반 코드 가져오기 (Spring Boot 4.2.0 유지) — L
- [x] #2 Member 엔티티 + 샘플 회원 5명 — M

### Checkpoint: Foundation
- [x] `./gradlew test` 통과, dev 기동 시 회원 5명 생성

### Phase 2: 작성자
- [x] #3 글·댓글 작성자 연관관계 + DTO — L (단일 개념이라 분할 안 함)

### Checkpoint: 작성자
- [x] 조회 응답에 authorId/authorName(/postId), 기존 테스트 전부 통과

### Phase 3: 인증 진화
- [x] #4 username 파라미터 + ConstraintViolation 400 — S
- [x] #5 password 검증 — S
- [x] #6 ServiceException 통일 (401) — S
- [x] #7 apiKey 인증 전환 — M

### Checkpoint: Complete
- [x] SPEC.md Success Criteria 1~8 충족
- [x] 강의 코드와 다르게 구현한 지점 목록 작성
- [x] 사람 리뷰 후 push 여부 결정 (2026-12-07 push 완료)

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| 068(Boot 4.1.2) 코드가 4.2.0에서 컴파일/테스트 실패 | Med | #1에서 `./gradlew test`로 즉시 확인, 실패 시 최소 수정 후 보고 |
| H2 `ddl-auto: update` + 로컬 `db_dev` 파일 → 스키마 변경 시 기존 데이터 충돌(unique 추가 등) | Low | dev DB 파일은 커밋하지 않고, 문제 시 로컬 파일 삭제 |
| `ConstraintViolationException` 메시지 파싱(propertyPath split)이 파라미터 이름 컴파일 옵션에 의존 | Med | `-parameters` 기본 활성(Spring Boot Gradle 플러그인) 확인, 400 테스트로 검증 |
| 진화 단계 커밋에서 테스트가 그 시점 계약과 어긋남 | Low | 이슈마다 해당 시점 계약 테스트를 함께 수정 |

## Open Questions

- 없음 (SPEC Open Questions 1~4 모두 제안대로 확정)
