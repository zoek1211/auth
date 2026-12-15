# Spec: 스프링 시큐리티로 인증 결과 전달 · 선언적 인가 (slog 14181 113~122강) — V6

> V1(1~17강)은 [`SPEC.md`](SPEC.md), V2(18~34강)는 [`SPEC-V2.md`](SPEC-V2.md), V3(35~52강)는 [`SPEC-V3.md`](SPEC-V3.md),
> V4(53~75강)는 [`SPEC-V4.md`](SPEC-V4.md), V5(76~112강)는 [`SPEC-V5.md`](SPEC-V5.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).

## Objective

V5 끝(112강)에서 남은 문제:
1. `CustomAuthenticationFilter` 가 인증에 성공해도 **시큐리티는 그 사실을 모른다** → 시큐리티 입장에서는 모든 요청이 익명이다.
   그래서 인가(관리자인가? 로그인했나?)를 시큐리티에 맡길 수 없고, 컨트롤러가 여전히 액션마다 `rq.getActor()` + `isAdmin()` 으로 확인한다.
2. 필터와 `Rq.getActor()` 가 **같은 인증을 두 번** 한다 → 무효 accessToken 이면 재발급도 두 번(`Set-Cookie: accessToken` 2개)

V6 에서 하는 일:
- 필터가 인증 결과를 `SecurityContextHolder` 에 넣어 시큐리티에게 알린다 (113~114강). 시큐리티의 `User` 에는 id·name 이 없어 `SecurityUser` 로 (115강)
- 관리자면 `ROLE_ADMIN` 권한을 함께 준다 (118강) → `/api/*/adm/**` 은 `hasRole("ADMIN")`, 컨트롤러의 수동 인가 코드 제거 (119강)
- 시큐리티의 인증·인가 실패 응답을 우리 RsData JSON 으로 (119-3)
- 로그인이 필요한 API 도 선언적으로: 공개 API 목록만 `permitAll`, 나머지 `/api/*/**` 는 `authenticated()` (120강)
- `Rq.getActor()` 는 더 이상 인증하지 않고 필터가 넣어 둔 회원을 돌려준다 → `Rq` 는 다시 `@RequestScope` (122강)

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 113~122강, 강사 저장소 tags `114`~`122`
- 113·116·117강은 설명 강의(코드 변경 없음) → README 에 정리
- 121강(글 상세를 로그인 필수로 바꿨다가 원상복구)은 강사도 되돌리는 실험 → 커밋 없이 실행 캡처로 README 에 (V5 의 107강과 같은 방식)

### 최종 API 계약 (V6 완료 시점 = 122강)

URL·성공 응답은 V5 와 같다. 바뀌는 것은 **누가 막는가**(컨트롤러 → 시큐리티)와, 그에 따른 몇몇 실패 응답이다.

**인가 규칙** (`SecurityConfig.authorizeHttpRequests`, 위에서부터 처음 맞는 규칙)

| 요청 | 규칙 |
|---|---|
| `GET /api/*/posts`, `/api/*/posts/{id}`, `/api/*/posts/{postId}/comments`, `/api/*/posts/{postId}/comments/{id}` | `permitAll` |
| `/api/*/members/login`, `/api/*/members/logout`, `POST /api/*/members`(가입) | `permitAll` |
| `/api/*/adm/**` | `hasRole("ADMIN")` |
| 그 밖의 `/api/*/**` (글·댓글 작성/수정/삭제, 내 정보) | `authenticated()` |
| 나머지 (Swagger, H2 콘솔, favicon 등) | `permitAll` |

**실패 응답**

| 상황 | 누가 | HTTP | resultCode | msg |
|---|---|---|---|---|
| 로그인 필요 API 에 인증 정보 없음 | 시큐리티 `AuthenticationEntryPoint` (119-3) | 401 | `401-1` | `로그인 후 이용해주세요.` |
| 관리자 API 에 관리자가 아닌 회원 | 시큐리티 `AccessDeniedHandler` (119-3) | 403 | `403-1` | `권한이 없습니다.` |
| 관리자 API 에 인증 정보 없음 | 시큐리티 `AuthenticationEntryPoint` | 401 | `401-1` | `로그인 후 이용해주세요.` |
| Bearer 형식 아님 / 없는 apiKey | `CustomAuthenticationFilter` (V5 그대로) | 401 | `401-2` / `401-3` | V5 그대로 |
| 글·댓글 작성자가 아님 | 컨트롤러 (V5 그대로 — 시큐리티의 "인가" 가 아니다, 117강) | 403 | `403-1`, `403-2` | V5 그대로 |

- 위 401/403 은 모두 **컨트롤러에 도착하기 전**에 나간다 (테스트에서 `handler` 가 null)
- (085 에서 확인) apiKey 없이 **유효한** accessToken 만 보내면 V5 의 401-1 이 아니라 **200** — "apiKey 필수" 는 `Rq.getActor()` 에만 있던 검사였고 강사 필터에도 없다.
  무효한 accessToken 만이면 V5 와 같이 401-3
- 무효 accessToken + 올바른 apiKey 의 재발급은 **필터에서 한 번만** → `Set-Cookie: accessToken` 이 1개 (122강, V5 의 남은 문제 해결)

**SecurityContext 에 들어가는 것** (114·115·118강)
- `Authentication` = `UsernamePasswordAuthenticationToken(principal = SecurityUser, credentials = "", authorities)`
- `SecurityUser extends User` — `id`, `username`, `name`, 비밀번호는 `""`(쓰지 않음), 권한 = 관리자면 `ROLE_ADMIN`, 아니면 없음

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 077 | docs: V6 스펙·계획 | | |
| 078 | [1/8] 필터 인증 성공을 `SecurityContextHolder` 에 알린다 (`User`) | 113~114 | `114` |
| 079 | [2/8] `SecurityUser` (id·name 을 담는 시큐리티 사용자) | 115~117 | `115` |
| 080 | [3/8] 관리자는 `ROLE_ADMIN` 권한 | 118 | `118` |
| 081 | [4/8] `/api/*/adm/**` 은 `hasRole("ADMIN")` — 시큐리티 기본 실패 응답(본문 없음)을 테스트로 재현 | 119 | `119`, `119-2` |
| 082 | [5/8] 시큐리티 인증·인가 실패 응답을 RsData JSON 으로 (EntryPoint·AccessDeniedHandler) | 119 | `119-3` |
| 083 | [6/8] 관리자 액션의 수동 인가 코드 제거 | 119 | `119-4` |
| 084 | [7/8] 로그인 필요 API 를 선언적으로 (`/api/*/**` authenticated) + 121강 실험 캡처 | 120~121 | `120`, `120-2`, `121`, `121-2` |
| 085 | [8/8] `Rq.getActor()` 는 필터가 넣은 회원을 꺼내기만 (`@RequestScope`) | 122 | `122` |
| 086 | docs: V6 정리 | | |

- 강사 `119` 는 관리자 테스트(403-1 JSON)가 깨지고 `119-3` 에서 고쳐진다. 이 저장소는 커밋마다 테스트가 통과해야 하므로
  081 에서 **그 시점의 실제 응답**(시큐리티 기본: 본문 없음)을 테스트로 고정하고, 082 에서 계약(401-1/403-1 JSON)으로 되돌린다.
- 강사 `120` → `120-2`(테스트에서 handler 확인 제거)는 한 커밋으로.
- 강사 `121`·`121-2` 는 서로 되돌리는 한 쌍 → 커밋 없이 실험 캡처를 084 README 섹션에.

## Boundaries

- **Always**: 강사 코드의 이름(`SecurityUser`, `ROLE_ADMIN`, `rq.setActor`)·URL·resultCode·msg, 커밋마다 테스트 통과·태그, 주석에 강의 번호
- **Ask first**: Spring Boot 버전 변경, 의존성 추가 (V6 는 추가 없음)
- **Never**: 123강 이후 기능 미리 구현(`SecurityUser` 에서 `Member` 복원, `@PreAuthorize`, CORS 등), 테스트 삭제·`@Disabled`, `db_dev.mv.db` 커밋

## Success Criteria

- [x] 각 커밋 `./gradlew test` 통과, 태그 `077`~`086`
- [x] 필터 인증 후 `SecurityContextHolder` 에 `SecurityUser`(id·username·name·권한)가 있다 (테스트)
- [x] 관리자 API: admin → 200, user1 → 403-1, 인증 없음 → 401-1 — 모두 **컨트롤러 도달 전**에 결정 (관리자 컨트롤러에 인가 코드 없음)
- [x] 로그인 필요 API 에 인증 없이 → 시큐리티가 401-1 JSON (handler 없음), 공개 API 는 그대로 200
- [x] `Rq.getActor()` 에 인증 로직이 없다. 재발급 시 `Set-Cookie: accessToken` 1개
- [x] Postman CLI 전체 통과
- [x] README: 단계별 섹션 · 스크린샷 · 강의 코드와 다른 점 · Q&A · 한눈에 보기 갱신

## Testing Strategy

- **필터 단위(통합)**: `CustomAuthenticationFilter` 를 직접 실행하고, 다음 필터 자리에 "그 순간의 `SecurityContextHolder`" 를 들여다보는 람다를 넣는다
  (요청이 끝나면 시큐리티가 컨텍스트를 비우므로 MockMvc 결과로는 볼 수 없다)
- **MockMvc**: 관리자·로그인 필요 API 의 401/403 (handler 없음), 공개 API 200, 재발급 쿠키 1개
- **실행**: bootRun(8081, 메모리 DB) → curl 로 401/403 JSON, 121강 실험, Postman CLI

## Out of Scope (123강 이후)

- `SecurityUser` 로부터 `Member` 복원(123강~), `@PreAuthorize`, CORS, 쿠키 `SameSite`·`Secure`
- 권한 컬럼(지금도 관리자 = username `admin`·`system`, 93강)

## Open Questions (제안 포함)

1. **119강만 적용한 중간 상태의 응답** — `hasRole` 만 넣고 실패 응답을 설정하지 않으면 무엇이 나가나?
   → 제안: 실행해서 확인한 값(예상: 인증 없음·권한 없음 모두 시큐리티 기본 처리, 본문 없음)을 081 테스트로 고정하고 README 에 캡처.
2. **인증 실패 JSON 을 쓰는 곳이 셋**(필터, EntryPoint, AccessDeniedHandler) — 강사 코드는 각자 JSON 문자열을 쓴다.
   → 제안: 강의 흐름을 따라 각자 쓰되 `Content-Type: application/json;charset=UTF-8` 은 V5 결정(필터)과 같게. 공통화는 README "남은 문제" 에 기록.
3. **공개 URL 목록이 두 곳**(필터의 `PERMIT_ALL_URIS`, `SecurityConfig` 의 `permitAll`) — 강사 코드도 둘.
   → 제안: 강사 코드대로 둘 다 유지하고, 역할 차이(필터 = 인증 정보를 **읽지 않음**, 설정 = **막지 않음**)를 주석·Q&A 로 설명.
4. **122강 `Rq` 의 `@RequestScope`** — 필터(싱글톤)가 요청 스코프 빈을 주입받는다.
   → 제안: 스코프 프록시가 주입되어 요청마다 실제 Rq 로 연결됨을 `RqTest` 로 증명(V3 의 35강 테스트를 새 계약으로 교체).
