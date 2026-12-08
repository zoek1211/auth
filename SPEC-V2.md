# Spec: 회원가입 · 로그인 · Authorization 헤더 (slog 14181 1부 18~24강) — V2

> V1(1~17강)은 [`SPEC.md`](SPEC.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).

## Objective

V1 끝에서 남은 문제(17강): **apiKey 는 사람이 외워서 쓰기 어렵다.**
→ 회원이 **가입**하고, username/password 로 **로그인하면 apiKey 를 돌려받는** 구조를 만든다.
그리고 apiKey 를 쿼리스트링이 아니라 표준 위치인 **`Authorization: Bearer <apiKey>` 헤더**로 보낸다.

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 18~24강, 강사 저장소 tags `018`, `018-2`, `019`, `020`, `020-2`, `023`
- 21·22·24강은 Postman 설정 강의(코드 변경 없음) → 이 저장소에서는 **Postman 컬렉션 파일**을 함께 커밋해 재현 가능하게 한다.

### 최종 API 계약 (V2 완료 시점)

**회원가입** `POST /api/v1/members`

```json
{ "username": "usernew", "password": "1234", "nickname": "무명" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `{nickname}님 환영합니다. 회원가입이 완료되었습니다.` · data = `MemberDto` |
| 검증 실패 (`@NotBlank @Size(min=2,max=30)` × 3) | 400 | `400-1` | `username-NotBlank-...` 형식 |
| 이미 있는 username | 409 | `409-1` | `이미 존재하는 아이디입니다.` |

**로그인** `POST /api/v1/members/login`

```json
{ "username": "user1", "password": "1234" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 200 | `200-1` | `{nickname}님 환영합니다.` · data = `{ item: MemberDto, apiKey }` |
| 없는 username | 401 | `401-1` | `존재하지 않는 아이디입니다.` |
| 비밀번호 불일치 | 401 | `401-2` | `비밀번호가 일치하지 않습니다.` |

`MemberDto` = `{ id, createDate, modifyDate, name }` — username·password·apiKey 는 넣지 않는다(최소공개원칙).
apiKey 는 **로그인 응답에서만** 별도 필드로 준다.

**글 작성** `POST /api/v1/posts` + 헤더 `Authorization: Bearer {apiKey}`

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `{id}번 글이 작성되었습니다.` |
| 헤더 형식 오류 (`@NotBlank @Size(min=30,max=50)`) | 400 | `400-1` | `authorization-Size-...` |
| 존재하지 않는 apiKey | 401 | `401-1` | `존재하지 않는 apiKey 입니다.` |
| 헤더 누락 | 400 | (RsData 아님) | 스프링 기본 오류 — **25강에서 처리** (남은 문제로 기록) |

## Tech Stack / Commands

V1 과 동일 (Spring Boot 4.2.0, Java 25, H2, springdoc). Postman CLI 로 컬렉션 실행 검증.

```bash
./gradlew test
./gradlew bootRun
postman collection run postman/auth.postman_collection.json   # bootRun 상태에서
```

## Project Structure (추가분)

```
src/main/java/com/back/domain/member/member/
  controller/ApiV1MemberController.java   ← 신규: join, login
  dto/MemberDto.java                      ← 신규
  service/MemberService.java              ← join 에 중복 체크 (19강)
src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java  ← apiKey → Authorization 헤더
src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java ← 신규
postman/auth.postman_collection.json      ← 신규 (21·22·24강)
```

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 1 | 회원가입 API + MemberDto + 테스트 (중복 체크는 컨트롤러에서) | 18강 | `018`, `018-2` |
| 2 | username 중복 체크를 서비스로 이동 (리팩토링) | 19강 | `019` |
| 3 | 로그인 API — 성공 시 apiKey 반환 + 테스트 | 20강 | `020`, `020-2` |
| 4 | Postman 컬렉션: 콜렉션 변수 `apiKey`, 로그인 성공 시 자동 갱신 | 21~22강 | - |
| 5 | apiKey 를 `Authorization: Bearer` 헤더로 받기 + Postman Authorization 탭(Bearer) | 23~24강 | `023` |

## Testing Strategy

- 강사 테스트(회원가입 성공, 로그인 성공)에 더해 **실패 케이스**도 커버
  - 회원가입: 중복 username → 409 `409-1`, 검증 실패 → 400 `400-1`, 가입한 회원으로 로그인 가능
  - 로그인: 없는 username → 401 `401-1`, 비밀번호 틀림 → 401 `401-2`, 응답의 apiKey 로 글 작성 가능
  - 글 작성: `Authorization: Bearer` 성공, 쿼리스트링 apiKey 는 더 이상 인증 안 됨, 헤더 누락 → 400(현재 동작 고정)
- 19강 리팩토링은 동작 변경이 없으므로 기존 테스트 그대로 통과 + 서비스 단위 테스트(중복 join → ServiceException) 추가
- Postman 컬렉션은 Postman CLI 로 bootRun 서버에 실행해 확인

## Boundaries

- **Always**: 커밋 전 `./gradlew test`, 강사 계약(URL·resultCode·msg·DTO 필드) 호환, 한 커밋 = 한 의미, 공부용 주석
- **Ask first**: 의존성/버전 변경, 강사 계약과 다르게 가야 할 때, push
- **Never**: 테스트 삭제/비활성화, 로컬 DB 커밋, 25강 이후 기능 선구현(MissingRequestHeaderException 처리, Rq 등)

## Success Criteria

1. `./gradlew test` 전체 통과
2. 회원가입 → 로그인 → 응답 apiKey 로 `Authorization: Bearer` 글 작성까지 한 흐름이 동작 (테스트 + Postman CLI)
3. 중복 가입 409, 로그인 실패 401-1/401-2, 없는 apiKey 401-1
4. `MemberDto` 에 username/password/apiKey 노출 없음
5. 히스토리에 Commit Plan 5단계가 번호·태그와 함께 남음
6. README 에 단계별 섹션(핵심 코드·코드 읽기·스크린샷)과 강사 코드와 다른 점 표

## Out of Scope (Deferred)

- 헤더 누락(`MissingRequestHeaderException`) RsData 처리 — 25강
- 인증 로직 공통화(Rq, 인터셉터), 댓글 작성 인증, 수정·삭제 인가 — 후속 강의
- 비밀번호 암호화, 쿠키·JWT·Spring Security — 2부 이후
- Swagger UI 에서 Authorization 헤더 보내기(securityScheme 설정) — 강의 범위 밖

## Open Questions (제안대로 진행)

1. **스펙 파일**: V1 `SPEC.md` 는 그대로 두고 `SPEC-V2.md` / `tasks/plan-v2.md` 를 새로 만든다. → 제안대로
2. **18강 중복 체크 위치**: 강의처럼 18강 커밋은 컨트롤러, 19강 커밋에서 서비스로 옮겨 리팩토링 과정을 남긴다. → 제안대로
3. **헤더 누락 응답**: 25강 범위이므로 손대지 않고, 현재 동작(400, RsData 아님)을 테스트로 고정해 "남은 문제"로 남긴다. → 제안대로
4. **Postman**: 강의는 GUI 설정만 하지만, 재현을 위해 컬렉션 JSON 을 커밋하고 Postman CLI 로 검증한다. → 제안대로
