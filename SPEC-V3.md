# Spec: Rq 싱글톤 · 엔티티 권한 체크 · 내 정보 · HttpOnly 쿠키 인증 (slog 14181 35~52강) — V3

> V1(1~17강)은 [`SPEC.md`](SPEC.md), V2(18~34강)는 [`SPEC-V2.md`](SPEC-V2.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).
>
> V3 는 두 파트로 진행한다.
> - **Part A (35~40강)** — `Rq` 를 싱글톤으로, 권한 체크를 엔티티로, 권한 테스트 보강, 내 정보 API
> - **Part B (41~52강, 2부 「HTTP ONLY 쿠키」)** — 로그인 시 apiKey 를 HttpOnly 쿠키로 내려주고, 인증 시 쿠키도 읽기

## Objective

V2 끝에서 남은 문제:
1. `Rq` 는 `@RequestScope` 라 **요청마다 새로 만들어진다.** 그런데 Rq 는 요청별 값을 필드에 저장하지 않는다 → 정말 필요한가? (35강)
2. 권한 체크(`actor.getId() != 작성자 id`)가 **컨트롤러 4곳**에 흩어져 있다 → "이 글을 수정할 수 있는가"는 글이 가장 잘 안다. (36강)
3. 권한 체크는 개발자가 손으로 짜는 코드라 **실수하기 쉽다** → 테스트를 꼼꼼히 (37~39강)
4. 클라이언트가 "지금 로그인한 사람이 누구인지" 물어볼 API 가 없다 → `GET /api/v1/members/me` (40강)
5. **브라우저 클라이언트**는 apiKey 를 어디에 둘까? 로컬 스토리지는 XSS 로 탈취될 수 있다 (41~47강)
   → 서버가 로그인 응답에서 **HttpOnly 쿠키**로 apiKey 를 심고(48~50강), 인증할 때 쿠키도 읽는다(51~52강).
   Authorization 헤더(앱용)와 쿠키(웹용) **둘 다** 지원한다.

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 35~52강, 강사 저장소 tags `035`~`040-2`, `048`~`052-3`
- 34·41~47·50강은 설명 강의(코드 변경 없음) → README 에 정리, 50강은 Postman 쿠키 자동 전송을 스크린샷으로

### 최종 API 계약 (V3 완료 시점 = 52강)

**인증이 필요한 요청** — 글 작성·수정·삭제, 댓글 작성·수정·삭제, 내 정보 — `Rq.getActor()`

apiKey 를 찾는 순서 (51강):
1. `Authorization` 헤더가 있으면(빈 값 아님) **헤더만** 본다 → `Bearer ` 로 시작해야 한다.
2. 헤더가 없으면 `apiKey` **쿠키**를 본다.

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 헤더도 쿠키도 없음 (또는 빈 값) | 401 | `401-1` | `로그인 후 이용해주세요.` (37강, V2 는 `Authorization 헤더가 존재하지 않습니다.`) |
| 헤더가 `Bearer ` 로 시작하지 않음 | 401 | `401-2` | `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 그런 apiKey 를 가진 회원 없음 (헤더든 쿠키든) | 401 | `401-3` | `API 키가 유효하지 않습니다.` |

**인가(권한 체크)** — 엔티티 메서드 `checkActorCanModify/Delete(actor)` (36강), 메시지에 대상 번호 (38강)

| 요청 | HTTP | resultCode | msg |
|---|---|---|---|
| `PUT /api/v1/posts/{id}` | 403 | `403-1` | `{id}번 글 수정 권한이 없습니다.` |
| `DELETE /api/v1/posts/{id}` | 403 | `403-2` | `{id}번 글 삭제 권한이 없습니다.` |
| `PUT /api/v1/posts/{postId}/comments/{id}` | 403 | `403-1` | `{id}번 댓글 수정 권한이 없습니다.` |
| `DELETE /api/v1/posts/{postId}/comments/{id}` | 403 | `403-2` | `{id}번 댓글 삭제 권한이 없습니다.` |

**내 정보** `GET /api/v1/members/me` (40강)

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 200 | `200-1` | `{nickname}님의 정보입니다.` · data = `MemberDto` |
| 인증 실패 | 401 | 위 표 | |

**로그인** `POST /api/v1/members/login` — 본문·resultCode 는 V2 그대로, 성공 시 응답 헤더 추가 (48~49강)

```
Set-Cookie: apiKey={apiKey}; Path=/; HttpOnly
```

### 중간 계약 (참고)

| 시점 | Rq | 권한 체크 위치 | 403 | 401-1 msg | 쿠키 |
|---|---|---|---|---|---|
| V2 끝 (027) | `@RequestScope` | 컨트롤러 | 수정·삭제 모두 `403-1`, 번호 없음 | `Authorization 헤더가 존재하지 않습니다.` | - |
| 35강 (029) | 싱글톤 | 컨트롤러 | 〃 | 〃 | - |
| 36강 (030) | 〃 | **엔티티** | 삭제는 **`403-2`** | 〃 | - |
| 37강 (031) | 〃 | 〃 | 〃 | **`로그인 후 이용해주세요.`** | - |
| 38~39강 (032~033) | 〃 | 〃 | 메시지에 **번호** | 〃 | - |
| 48강 (035) | 〃 | 〃 | 〃 | 〃 | 로그인 시 `apiKey` 쿠키 생성 (Path·HttpOnly 없음) |
| 49강 (036) | 〃 | 〃 | 〃 | 〃 | `Path=/; HttpOnly` |
| 51강 (037) | 〃 | 〃 | 〃 | 〃 | **인증에 쿠키 사용** |

## Tech Stack / Commands

V2 와 동일 (Spring Boot 4.2.0, Java 25, H2, springdoc, Postman CLI). 새 의존성 없음.

```bash
./gradlew test
./gradlew bootRun
postman collection run postman/auth.postman_collection.json   # bootRun 상태에서
```

## Project Structure (변경분)

```
src/main/java/com/back/global/rq/Rq.java                 ← @RequestScope 제거(35), 401-1 msg(37), setCookie(48~49), 쿠키 인증(51), getHeader/getCookieValue(52)
src/main/java/com/back/domain/post/post/entity/Post.java ← checkActorCanModify/Delete (36, 38)
src/main/java/com/back/domain/post/postComment/entity/PostComment.java ← 〃 (36, 39)
src/main/java/com/back/domain/post/*/controller/*         ← 권한 체크를 엔티티 호출로 (36)
src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java ← me (40), 로그인 시 쿠키 (48)
src/test/java/com/back/global/rq/RqTest.java             ← 싱글톤 계약으로 수정 (35)
src/test/java/.../*ControllerTest.java                   ← 계약 변경 반영 + 인증/인가 테스트 보강
postman/auth.postman_collection.json                     ← 403-2, 내 정보, 쿠키 인증
```

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| **Part A** | | | |
| 1 | `Rq` 에서 `@RequestScope` 제거 (싱글톤), RqTest 를 새 계약으로 | 34~35강 | `035` |
| 2 | 권한 체크를 엔티티 메서드로 이동, 삭제는 `403-2` | 36강 | `036` |
| 3 | 인증 정보 없음 → `401-1 로그인 후 이용해주세요.` | 37강 | `037` |
| 4 | 글 권한 메시지에 글 번호 + 글 인증·인가 테스트 보강 | 38강 | `038`, `038-2`, `038-3` |
| 5 | 댓글 권한 메시지에 댓글 번호 + 댓글 인증·인가 테스트 보강 | 39강 | `038-2`(댓글 부분), `039`, `039-2` |
| 6 | 내 정보 API `GET /api/v1/members/me` | 40강 | `040`, `040-2` |
| **Part B** | | | |
| 7 | 로그인 성공 시 `apiKey` 쿠키 생성, `Rq.setCookie` | 41~48강 | `048`, `048-2`, `048-3` |
| 8 | 쿠키에 `Path=/`, `HttpOnly` | 49~50강 | `049`, `049-2` |
| 9 | 인증 시 Authorization 헤더가 없으면 `apiKey` 쿠키 사용 | 51강 | `051`, `051-2` |
| 10 | `getActor` 리팩토링: `Rq.getHeader`, `Rq.getCookieValue` (Optional) | 52강 | `052`, `052-2`, `052-3` |

## Testing Strategy

- 강사 테스트(성공·권한 없음)에 더해 **경계 케이스**도 커버
- 35강: 주입된 `rq` 는 프록시가 아닌 실제 `Rq`, 어디서 꺼내도 같은 객체(싱글톤),
  그래도 `rq.getActor()` 는 **그 순간의 요청** 헤더를 읽는다(요청 2개를 번갈아 → 다른 회원), 요청 밖에서는 예외
- 36강: 삭제 403 이 `403-2` 로 바뀜 (기존 테스트를 새 계약으로 수정) + 엔티티 메서드 단위 테스트(스프링 없이)
- 37~39강: "권한 체크는 꼼꼼하게" — 인증이 필요한 6개 요청 각각에 대해 401(인증 없음)과 403(남의 것)이 있는지 표로 확인하고 빈 칸을 채운다
- 40강: 내 정보 성공(헤더), 인증 없음 401-1
- 48~49강: 로그인 응답 쿠키 값 = apiKey, `Path=/`, `HttpOnly`; 로그인 실패 시 쿠키 없음
- 51강: 쿠키만으로 내 정보·글 작성 성공, 쿠키의 키가 틀리면 401-3, **헤더와 쿠키가 둘 다 있으면 헤더 우선**
- 52강: 동작 변경 없음 → 기존 테스트 그대로 통과
- Postman 컬렉션은 Postman CLI 로 bootRun 서버에 실행해 확인

## Boundaries

- **Always**: 커밋 전 `./gradlew test`, 강사 계약(URL·resultCode·msg·DTO 필드) 호환, 한 커밋 = 한 의미, 공부용 주석
- **Ask first**: 의존성/버전 변경, 강사 계약과 다르게 가야 할 때, push
- **Never**: 테스트 삭제/비활성화, 로컬 DB 커밋, 53강 이후 기능 선구현(샘플 회원 apiKey = username, 로그아웃·쿠키 삭제, `@SecurityScheme`, JWT 등)

## Success Criteria

Part A (40강 시점)
1. `./gradlew test` 전체 통과
2. `Rq` 에 `@RequestScope` 없음, RqTest 가 "싱글톤이어도 요청별 헤더를 읽는다"를 증명
3. 컨트롤러에 권한 비교 코드 없음 — `post.checkActorCanModify(actor)` 형태
4. 403-1(수정)/403-2(삭제) 메시지에 대상 번호, 남의 글·댓글은 DB 불변
5. 인증이 필요한 요청마다 401·403 테스트가 있다
6. `GET /api/v1/members/me` 200-1 / 401-1

Part B (52강 시점)
7. `./gradlew test` 전체 통과
8. 로그인 응답에 `Set-Cookie: apiKey=...; Path=/; HttpOnly`
9. 쿠키만으로 인증 가능, 헤더가 있으면 헤더 우선
10. Postman CLI 실행 실패 0 (쿠키 자동 전송을 고려한 컬렉션)
11. README 에 단계별 섹션(핵심 코드·코드 읽기·스크린샷), 41~47강 이론 정리, 강사 코드와 다른 점 표

## Out of Scope (Deferred)

- 샘플 회원 apiKey = username (53~54강)
- 로그아웃, 쿠키 삭제 (55강, 59강)
- Swagger UI 로그인/`@SecurityScheme` (56~57강)
- JWT 액세스 토큰 (60강~)
- 쿠키 `Secure`·`SameSite`·`Max-Age`, CORS(`credentials: "include"`) 설정 — 강의 범위 밖
- 존재하지 않는 글/댓글 id 의 404 처리 개선
- 비밀번호 암호화, Spring Security

## Open Questions (제안대로 진행)

1. **스펙 파일**: 새 구간이므로 `SPEC-V3.md` / `tasks/plan-v3.md` 를 만든다. → 제안
2. **35강 RqTest**: V2 의 RqTest(프록시·요청마다 다른 객체)는 35강 이후 계약과 맞지 않는다. 삭제하지 않고 **같은 4개 테스트를 새 계약으로 고친다**:
   실제 객체(프록시 아님) / 싱글톤 / 요청을 번갈아 쓰면 다른 actor / 요청 밖 예외. → 제안
3. **38·39강 커밋 나누기**: 강사 `038-2` 는 글·댓글 메시지를 한 번에 바꾼다. → 글은 38강 커밋, 댓글은 39강 커밋으로 나눠 강의 순서와 맞춘다. → 제안
4. **권한 테스트 보강 범위 (37~39강)**: 강사 테스트(`user3` 로 1번 글/댓글)는 V2 에서 이미 비슷한 것이 있다 → 강사 이름·의도에 맞춰 메시지를 고치고,
   비어 있던 칸(글 삭제·댓글 수정·댓글 삭제의 인증 없음 401-1 등)을 채운다. → 제안
5. **41~47강(이론)**: 코드 변경이 없으므로 커밋을 따로 만들지 않고, 48강 커밋의 README 섹션 앞에 "왜 쿠키인가"(로컬 스토리지 vs 쿠키 표, XSS 시나리오, HttpOnly)로 정리한다. → 제안
6. **헤더·쿠키가 둘 다 있을 때**: 강사처럼 **헤더 우선** (헤더가 있으면 쿠키는 보지 않음, 헤더 형식이 틀리면 쿠키가 맞아도 401-2). 테스트로 고정. → 제안
7. **Postman 쿠키 자동 전송**: Postman 은 브라우저처럼 쿠키 저장소를 가진다 → 51강 이후 "인증 없음 401" 확인 요청이 로그인 쿠키 때문에 통과해 버릴 수 있다(50강의 요지).
   → 해당 요청은 쿠키를 지우고 보내도록 컬렉션을 고치고, README 에 이 현상을 기록한다. → 제안
8. **엔티티 권한 체크 단위 테스트**: 강의에는 없음. 엔티티로 옮긴 이점(스프링 없이 테스트 가능)을 보여주기 위해 `PostTest`/`PostCommentTest` 를 추가한다. → 제안
