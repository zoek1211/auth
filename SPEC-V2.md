# Spec: 회원가입 · 로그인 · Authorization 헤더 · 인가 · Rq (slog 14181 1부 18~34강) — V2

> V1(1~17강)은 [`SPEC.md`](SPEC.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).
>
> V2 는 두 파트로 진행했다.
> - **Part A (18~24강, 커밋 011~017)** — 가입·로그인으로 apiKey 발급, `Authorization: Bearer` 헤더로 전송
> - **Part B (25~34강, 커밋 018~)** — 헤더 누락 처리, 수정/삭제 **인가**, 댓글 **인증**, 인증 코드를 `Rq` 로 모으기

## Objective

V1 끝에서 남은 문제(17강): **apiKey 는 사람이 외워서 쓰기 어렵다.**
→ 회원이 **가입**하고, username/password 로 **로그인하면 apiKey 를 돌려받는** 구조를 만든다.
그리고 apiKey 를 쿼리스트링이 아니라 표준 위치인 **`Authorization: Bearer <apiKey>` 헤더**로 보낸다. (Part A)

Part A 끝에서 남은 문제:
1. **헤더 누락 응답이 RsData 가 아니다** (스프링 기본 오류, dev 에서는 스택트레이스 노출) → 25강
2. **글 작성만 인증한다.** 글 수정·삭제는 아무나, 댓글 작성자는 여전히 `user1` 고정 → 27~30강
3. 인증이 붙는 곳마다 **같은 헤더 파싱 코드가 복붙**된다 → 31~34강에서 `Rq`(@RequestScope 빈)로 모은다

→ **인증(누구인가)** 과 **인가(그 일을 해도 되는가)** 를 구분해 적용하고, 컨트롤러 공통 기능을 `Rq` 로 모은다. (Part B)

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 18~34강, 강사 저장소 tags `018`, `018-2`, `019`, `020`, `020-2`, `023`, `025`, `027`~`033`
- 21·22·24·26강은 Postman 설정 강의(코드 변경 없음) → 이 저장소에서는 **Postman 컬렉션 파일**을 함께 커밋해 재현 가능하게 한다.
- 34강은 설명 강의(코드 변경 없음)

### 최종 API 계약 (V2 완료 시점 = 34강)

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

**인증이 필요한 요청** — 글 작성·수정·삭제, 댓글 작성·수정·삭제
헤더 `Authorization: Bearer {apiKey}` → `Rq.getActor()` 가 해석 (33강)

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 헤더 없음 / 빈 값 | 401 | `401-1` | `Authorization 헤더가 존재하지 않습니다.` |
| `Bearer ` 로 시작하지 않음 | 401 | `401-2` | `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 존재하지 않는 apiKey | 401 | `401-3` | `API 키가 유효하지 않습니다.` |

**인가(권한 체크)** — 요청자 id ≠ 작성자 id

| 요청 | HTTP | resultCode | msg |
|---|---|---|---|
| `PUT /api/v1/posts/{id}` | 403 | `403-1` | `글 수정 권한이 없습니다.` |
| `DELETE /api/v1/posts/{id}` | 403 | `403-1` | `글 삭제 권한이 없습니다.` (강사 033 은 "글 수정 …" — Open Question 7) |
| `PUT /api/v1/posts/{postId}/comments/{id}` | 403 | `403-1` | `댓글 수정 권한이 없습니다.` |
| `DELETE /api/v1/posts/{postId}/comments/{id}` | 403 | `403-1` | `댓글 삭제 권한이 없습니다.` |

**댓글 작성** `POST /api/v1/posts/{postId}/comments` — 작성자 = 헤더 apiKey 의 주인 (더 이상 `user1` 고정 아님)

**헤더 누락 예외 처리 (25강)** — `@RequestHeader` 필수 헤더가 없을 때 `MissingRequestHeaderException`

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 필수 헤더 없음 | 400 | `400-1` | `{헤더이름}-NotBlank-{예외 메시지}` |

> 33강 이후 컨트롤러는 `@RequestHeader` 를 쓰지 않으므로 이 처리기는 "안전망"으로 남는다.

### 중간 계약 (참고)

| 시점 | 인증 방식 | 헤더 누락 | 형식 오류 | 없는 apiKey |
|---|---|---|---|---|
| 24강 (016) | 글 작성만, `@RequestHeader` + `replace("Bearer ", "")` | 400 (RsData 아님) | 400-1 `authorization-Size-...` | 401-1 `존재하지 않는 apiKey 입니다.` |
| 25~30강 (019~024) | 위 방식을 수정·삭제·댓글에 복붙 | **400-1** `Authorization-NotBlank-...` | 400-1 | 401-1 |
| 31~34강 (025~026) | `Rq.getActor()` | 401-1 | 401-2 / 401-3 | 401-3 |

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
  controller/ApiV1MemberController.java   ← 신규: join, login (A)
  dto/MemberDto.java                      ← 신규 (A)
  service/MemberService.java              ← join 에 중복 체크 (19강)
src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java   ← Authorization 헤더(A), 수정·삭제 인가(B) → Rq
src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java ← 작성 인증, 수정·삭제 인가(B) → Rq
src/main/java/com/back/global/rq/Rq.java  ← 신규 (31강), getActor (33강)
src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java ← MissingRequestHeaderException (25강)
src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java ← 신규 (A)
src/test/java/com/back/global/rq/RqTest.java ← 신규: 요청 스코프 프록시 동작 (32강)
postman/auth.postman_collection.json      ← 신규 (21·22·24강), 콜렉션 수준 Bearer 상속 (26강)
```

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| **Part A** | | | |
| 1 | 회원가입 API + MemberDto + 테스트 (중복 체크는 컨트롤러에서) | 18강 | `018`, `018-2` |
| 2 | username 중복 체크를 서비스로 이동 (리팩토링) | 19강 | `019` |
| 3 | 로그인 API — 성공 시 apiKey 반환 + 테스트 | 20강 | `020`, `020-2` |
| 4 | Postman 컬렉션: 콜렉션 변수 `apiKey`, 로그인 성공 시 자동 갱신 | 21~22강 | - |
| 5 | apiKey 를 `Authorization: Bearer` 헤더로 받기 + Postman Authorization 탭(Bearer) | 23~24강 | `023` |
| **Part B** | | | |
| 6 | `MissingRequestHeaderException` → RsData 400-1 | 25강 | `025` |
| 7 | Postman: 콜렉션 수준 Bearer 인증, 요청은 상속(inherit) | 26강 | - |
| 8 | 글 수정: 인증 + 작성자 본인만(403-1) | 27강 | `027` |
| 9 | 글 삭제: 인증 + 작성자 본인만(403-1) | 28강 | `028` |
| 10 | 댓글 작성: 인증된 회원이 작성자 | 29강 | `029` |
| 11 | 댓글 수정·삭제: 인증 + 작성자 본인만(403-1) | 30강 | `030` |
| 12 | `Rq` @RequestScope 빈 추가, 프록시 동작 테스트 | 31~32강 | `031`, `032` |
| 13 | 인증 로직을 `Rq.getActor()` 로 모으기 (401-1/2/3) | 33~34강 | `033` |

## Testing Strategy

- 강사 테스트(성공 케이스)에 더해 **실패 케이스**도 커버
- Part A
  - 회원가입: 중복 username → 409 `409-1`, 검증 실패 → 400 `400-1`, 가입한 회원으로 로그인 가능
  - 로그인: 없는 username → 401 `401-1`, 비밀번호 틀림 → 401 `401-2`, 응답의 apiKey 로 글 작성 가능
  - 글 작성: `Authorization: Bearer` 성공, 쿼리스트링 apiKey 는 더 이상 인증 안 됨, 헤더 누락 → 400(그 시점 동작 고정)
  - 19강 리팩토링은 동작 변경이 없으므로 기존 테스트 그대로 통과 + 서비스 단위 테스트(중복 join → ServiceException) 추가
- Part B
  - 25강: 헤더 누락 → 400 `400-1` `Authorization-NotBlank-...` (Part A 의 "RsData 아님" 테스트를 새 계약으로 수정)
  - 27·28·30강: 남의 글/댓글 수정·삭제 → 403 `403-1` + **DB 가 바뀌지 않았는지** 확인
  - 29강: 댓글 작성자 = 헤더 apiKey 의 주인 (user1 이 아닌 회원으로 검증)
  - 31~32강: `Rq` 주입 객체는 프록시, 같은 요청 안에서는 같은 실제 객체, 다른 요청이면 다른 객체, 요청 밖에서는 예외
  - 33강: 401-1/401-2/401-3, `"Bearer "` 없이 보내면 이제 401-2 (Part A 의 "접두어 없이도 통과" 한계 테스트를 새 계약으로 수정)
- Postman 컬렉션은 Postman CLI 로 bootRun 서버에 실행해 확인

## Boundaries

- **Always**: 커밋 전 `./gradlew test`, 강사 계약(URL·resultCode·msg·DTO 필드) 호환, 한 커밋 = 한 의미, 공부용 주석
- **Ask first**: 의존성/버전 변경, 강사 계약과 다르게 가야 할 때, push
- **Never**: 테스트 삭제/비활성화, 로컬 DB 커밋, 35강 이후 기능 선구현(`@RequestScope` 제거, 권한 체크를 엔티티로 이동, 403-2 등)

## Success Criteria

Part A (24강 시점, 완료)
1. `./gradlew test` 전체 통과
2. 회원가입 → 로그인 → 응답 apiKey 로 `Authorization: Bearer` 글 작성까지 한 흐름이 동작 (테스트 + Postman CLI)
3. 중복 가입 409, 로그인 실패 401-1/401-2, 없는 apiKey 401-1
4. `MemberDto` 에 username/password/apiKey 노출 없음
5. 히스토리에 Commit Plan 1~5 가 번호·태그와 함께 남음
6. README 에 단계별 섹션(핵심 코드·코드 읽기·스크린샷)과 강사 코드와 다른 점 표

Part B (34강 시점)
7. `./gradlew test` 전체 통과
8. 인증이 필요한 6개 요청 모두 `Rq.getActor()` 사용, 컨트롤러에 헤더 파싱 코드 없음
9. 남의 글/댓글 수정·삭제 → 403-1, DB 불변 · 댓글 작성자 = 요청자
10. 헤더 없음/형식 오류/없는 키 → 401-1/401-2/401-3 (RsData)
11. Postman: 콜렉션 수준 Bearer 상속, CLI 실행 실패 0
12. README 에 Part B 단계별 섹션과 강사 코드와 다른 점 표

## Out of Scope (Deferred)

- `Rq` 의 `@RequestScope` 제거 — 35강
- 권한 체크를 엔티티 메서드로 이동, 삭제 403-2 — 36강 이후
- 존재하지 않는 글/댓글 id 의 404 처리 개선
- 비밀번호 암호화, 쿠키·JWT·Spring Security — 2부 이후
- Swagger UI 에서 Authorization 헤더 보내기(securityScheme 설정) — 강의 범위 밖

## Open Questions (제안대로 진행)

Part A
1. **스펙 파일**: V1 `SPEC.md` 는 그대로 두고 `SPEC-V2.md` / `tasks/plan-v2.md` 를 새로 만든다. → 제안대로
2. **18강 중복 체크 위치**: 강의처럼 18강 커밋은 컨트롤러, 19강 커밋에서 서비스로 옮겨 리팩토링 과정을 남긴다. → 제안대로
3. **헤더 누락 응답**: 25강 범위이므로 손대지 않고, 그 시점 동작(400, RsData 아님)을 테스트로 고정해 "남은 문제"로 남긴다. → 제안대로
4. **Postman**: 강의는 GUI 설정만 하지만, 재현을 위해 컬렉션 JSON 을 커밋하고 Postman CLI 로 검증한다. → 제안대로

Part B
5. **스펙 파일**: 25~34강도 V2 로 합친다 (`SPEC-V2.md` / `tasks/plan-v2.md` 확장, V3 파일 만들지 않음). → 사용자 요청
6. **31·32강 커밋**: 강사는 31강에 `System.out.println(rq)` 를 넣고 32강에 뺀다. → 출력 대신 **테스트(RqTest)로 프록시 동작을 증명**하고 한 커밋으로 묶는다. → 제안대로
7. **글 삭제 403 메시지**: 강사 `028`~`035` 는 삭제에도 `"글 수정 권한이 없습니다."` (복붙 실수, 강사도 36강에서 `글 삭제 권한이 없습니다.` 로 고침). → resultCode 는 `403-1` 그대로, **메시지만 `글 삭제 권한이 없습니다.`** 로 쓰고 다른 점 표에 기록. → 제안대로
8. **댓글 컨트롤러 `@Validated`**: 강사 029·030 은 댓글 컨트롤러에 `@Validated` 가 없어 헤더의 `@NotBlank @Size` 가 동작하지 않는다. → 글 컨트롤러와 같게 `@Validated` 를 붙여 실제로 검증되게 한다. (33강에서 헤더 파라미터가 사라지므로 최종 계약에는 영향 없음) → 제안대로
9. **25강 처리기 메시지 형식**: 강사처럼 `"%s-%s-%s".formatted(headerName, "NotBlank", ex.getLocalizedMessage())` — 400-1 의 `필드-규칙-메시지` 형식에 맞춘다. → 제안대로
