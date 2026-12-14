# Spec: 액세스 토큰 고속 인증·재발급 · 관리자 API · 스프링 시큐리티 도입 준비 (slog 14181 76~112강) — V5

> V1(1~17강)은 [`SPEC.md`](SPEC.md), V2(18~34강)는 [`SPEC-V2.md`](SPEC-V2.md), V3(35~52강)는 [`SPEC-V3.md`](SPEC-V3.md), V4(53~75강)는 [`SPEC-V4.md`](SPEC-V4.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).
>
> V5 는 두 파트로 진행한다.
> - **Part A (76~89강, 3부 「Access Token(JWT)」 마무리)** — 인증·인가·로그인·로그아웃·쿠키·로컬스토리지·액세스 토큰과 **액세스 토큰 리프레시(재발급)** 까지 완료
> - **Part B (90~112강, 4부 「스프링 시큐리티」 도입)** — 관리자 API 로 "모든 액션마다 인증/인가 if 문" 문제를 드러내고, 스프링 시큐리티·비밀번호 암호화·커스텀 인증 필터를 **준비**한다.
>   아직 시큐리티로 인가를 하지는 않는다(모두 `permitAll`). 컨트롤러의 `rq.getActor()` + `isAdmin()` 체크도 그대로 둔다.

## Objective

V4 끝에서 남은 문제:
1. 유효한 액세스 토큰이 있어도 `findById` 로 SELECT 한다 → **payload 만으로 회원 객체를 만들어** DB 조회를 없앤다 (82~84강)
   → 그러자 글 작성 응답의 작성자 이름이 비고(85강), 내 정보의 가입일이 빈다(87강) → JWT 에 `name` 추가(86강), 최신성이 필요한 곳은 DB 조회(87강)
2. 만료된 토큰은 apiKey 로 대신 인증할 뿐 **새 토큰을 주지 않는다** → 이후 요청도 계속 apiKey SELECT
   → apiKey 로 인증했으면 새 액세스 토큰을 **응답 헤더 `Authorization` + `accessToken` 쿠키**로 재발급 (88~89강)

Part B 의 문제:
3. 관리자 API(회원 목록·단건, 글 수) 를 만들면 **액션마다** `rq.getActor()` + `if (!actor.isAdmin()) throw` 를 반복해야 한다 (90~95강)
   → 스프링 시큐리티는 컨트롤러 **앞(필터)** 에서 인증·인가를 선언적으로 한다 (96~103강)
   → 그런데 시큐리티는 우리의 JWT·apiKey·쿠키·DB 를 모른다 → 우리 방식을 시큐리티가 이해하도록 바꿔 줄 **커스텀 필터**를
   `UsernamePasswordAuthenticationFilter` 앞에 끼운다 (105~112강)
4. 비밀번호가 평문으로 저장된다 → BCrypt (104강)

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 76~112강, 강사 저장소 tags `081`~`112`
- 76~80·82~83·95·98~103·106·109강은 설명 강의(코드 변경 없음) → README 에 정리
- 107강(필터 실험)은 강사도 되돌리는 실험 → 커밋 없이 실행 캡처로 README 에

### 최종 API 계약 (V5 완료 시점 = 112강)

**로그인** `POST /api/v1/members/login` — 비밀번호 비교가 BCrypt 로 (104강)

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 200 | `200-1` | `{nickname}님 환영합니다.` (V4 그대로) |
| 없는 username | 401 | `401-1` | `존재하지 않는 아이디입니다.` |
| 비밀번호 불일치 | 401 | **`401-1`** | `비밀번호가 일치하지 않습니다.` (V4 `401-2` → 104강 강사 코드에 맞춤) |

**내 정보** `GET /api/v1/members/me` — 응답이 RsData 가 아니라 **DTO 그대로** (91강), 항상 DB 조회 (87강)

| 상황 | HTTP | 본문 |
|---|---|---|
| 성공 | 200 | `MemberWithUsernameDto` = `{ id, createDate, modifyDate, username, name }` |
| 인증 실패 | 401 | RsData (`401-1`/`401-2`/`401-3`, V4 그대로) |

**관리자 API** — 신규 (90~94강). 인증 필요, `admin`·`system` 만 (`Member.isAdmin()`, 93강)

| API | 성공 | 권한 없음 |
|---|---|---|
| `GET /api/v1/adm/members` | 200 `List<MemberWithUsernameDto>` | 403 `403-1` `권한이 없습니다.` |
| `GET /api/v1/adm/members/{id}` | 200 `MemberWithUsernameDto` (없는 id → 404-1) | 403 `403-1` `권한이 없습니다.` |
| `GET /api/v1/adm/posts/count` | 200 `{ "all": 글 수 }` | 403 `403-1` `권한이 없습니다.` |

**인증** (Part A 최종 = 89강)
- 액세스 토큰 payload = `{ id, username, name }` (86강)
- 유효한 accessToken → **DB 조회 없이** `new Member(id, username, name)` (84·86강)
- accessToken 이 **있는데 무효**(만료·위조)하고 apiKey 로 인증되면 → 새 액세스 토큰 재발급 (88강)

```
HTTP/1.1 200
Authorization: {새 JWT}
Set-Cookie: accessToken={새 JWT}; Path=/; HttpOnly
```

**스프링 시큐리티** (Part B 최종 = 112강)
- `SecurityConfig`: 모든 요청 `permitAll`, CSRF 비활성화, H2 콘솔 iframe 허용(`sameOrigin`) (97강)
- `CustomAuthenticationFilter`(`OncePerRequestFilter`) 를 `UsernamePasswordAuthenticationFilter` **앞**에 (105강)
  - `/api/` 가 아니거나 로그인·로그아웃·가입이면 통과 (108강)
  - apiKey·accessToken 이 **둘 다 없으면** 통과 — 막는 것은 필터가 아니라 이후의 인가(지금은 컨트롤러) (110강)
  - 하나라도 있으면 `Rq.getActor` 와 같은 인증·재발급 수행, 실패하면 **컨트롤러에 가기 전에** 필터가 직접 JSON 응답 (111~112강)

  ```json
  { "resultCode": "401-3", "msg": "API 키가 유효하지 않습니다." }
  ```
- 비밀번호는 `PasswordEncoder`(BCrypt) 로 저장·비교. 빈은 `AppConfig` 에 (104강 → 108강에서 순환참조 때문에 이동)

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 055 | docs: V5 스펙·계획 | | |
| **Part A** | | | |
| 056 | [1/18] 유효한 accessToken 이면 apiKey 가 틀려도 글 작성 성공 (테스트) | 76~81 | `081` |
| 057 | [2/18] DB 조회 없이 accessToken 으로 회원 객체 생성 (`new Member(id, username)`, `setId` protected) | 82~84 | `084`, `084-2` |
| 058 | [3/18] 글 작성 응답의 작성자 이름 — `findById` (임시) | 85 | `085` |
| 059 | [4/18] JWT claims 에 `name` 추가, 글 작성은 다시 `rq.getActor()` 만 | 86 | `086`, `086-2`, `086-3` |
| 060 | [5/18] 내 정보는 최신성 보장 — `findById` | 87 | `087` |
| 061 | [6/18] 액세스 토큰이 무효하면 apiKey 로 재발급 (응답 헤더 + 쿠키) | 88 | `088`, `088-2` |
| 062 | [7/18] 실제 만료 → 재발급 확인 (만료 토큰 테스트, Postman 응답 헤더로 토큰 갱신) | 89 | `089`, `089-2` |
| **Part B** | | | |
| 063 | [8/18] 관리자용 회원 다건조회 `GET /api/v1/adm/members` + `MemberWithUsernameDto` | 90 | `090`, `090-2`, `090-3` |
| 064 | [9/18] 내 정보 응답 간소화 (`MemberWithUsernameDto`, RsData 없이) | 91 | `091`, `091-2` |
| 065 | [10/18] 관리자용 회원 단건조회 `GET /api/v1/adm/members/{id}` | 92 | `092`, `092-2` |
| 066 | [11/18] 관리자 API 는 관리자만 — `Member.isAdmin()`, 403-1 | 93 | `093`, `093-2` |
| 067 | [12/18] 관리자용 글 수 `GET /api/v1/adm/posts/count` | 94~95 | `094`, `094-2`, `094-3` |
| 068 | [13/18] 스프링 시큐리티 도입 + `SecurityConfig` (전부 허용, CSRF off, H2 iframe) | 96~103 | `096`, `097` |
| 069 | [14/18] 비밀번호 암호화 (BCrypt, `checkPassword`) | 104 | `104` |
| 070 | [15/18] `CustomAuthenticationFilter` 를 `UsernamePasswordAuthenticationFilter` 앞에 + 로그 레벨 DEBUG | 105~107 | `105`~`105-4`, `107`~`107-3` |
| 071 | [16/18] 필터에서 apiKey·accessToken 읽기 + 순환참조 해결(`PasswordEncoder` → `AppConfig`) | 108~109 | `108`, `108-2` |
| 072 | [17/18] 인증 정보가 없는 요청은 필터 통과 | 110 | `110` |
| 073 | [18/18] 필터에서 인증·재발급, 실패하면 필터가 JSON 응답(입구컷) | 111~112 | `111`, `112` |
| 074 | docs: V5 정리 | | |

- 강사가 "테스트 먼저 → 구현"으로 나눈 곳은 **커밋 하나**로 합친다 (각 커밋은 `./gradlew test` 통과).
- 강사 `096`(의존성만)은 모든 요청이 401 이 되어 테스트가 깨진다 → `097`(SecurityConfig) 과 합친다. 기본 동작은 실행 캡처로 README 에.
- 강사 `108` 은 순환참조로 앱이 안 뜨고(`108-2` 에서 해결), `111` 은 t11 이 실패한다(`112` 에서 해결) → 각각 합치고, 실패 화면은 README 에 재현 캡처.
- 강사 `089`(만료 10초) → `089-2`(20분 복구) 는 결과가 같다 → 설정은 그대로 두고, 실행 인자 `--custom.accessToken.expirationSeconds=10` 으로 확인 + 만료 토큰 테스트.

## Boundaries

- **Always**: 강사 코드의 이름·URL·resultCode·msg·DTO 필드(`MemberWithUsernameDto`, `AdmPostCountResBody.all`)·필터/설정 클래스 이름, 커밋마다 테스트 통과·태그, 주석에 강의 번호
- **Ask first**: Spring Boot 버전 변경, 아래 두 개 외 의존성 추가
- **허용된 의존성 추가**: `spring-boot-starter-security`, `spring-boot-starter-security-test` (96강, Boot 관리 버전 — 버전 명시 안 함)
- **Never**: 113강 이후 기능 미리 구현(시큐리티 `SecurityContext` 에 인증 정보 넣기, `@PreAuthorize`/`hasRole` 인가, `Rq.getActor` 제거), 테스트 삭제·`@Disabled`, `db_dev.mv.db` 커밋

## Success Criteria

- [ ] 각 커밋 `./gradlew test` 통과, 태그 `055`~`074`
- [ ] 유효한 accessToken 인증은 SQL 이 0회 (서버 로그로 확인), 글 작성 응답에 작성자 이름이 있다
- [ ] 내 정보는 accessToken 으로 인증해도 DB 의 최신 값(`createDate` 등)
- [ ] 만료·위조 accessToken + 유효한 apiKey → 200 + 응답 헤더 `Authorization` 과 `accessToken` 쿠키가 같은 새 토큰
- [ ] 관리자 API 3개: admin → 200, user1 → 403-1, 인증 없음 → 401-1
- [ ] DB 의 비밀번호가 BCrypt 해시(`$2a$`), 로그인은 그대로 된다
- [ ] 시큐리티 필터 체인에 `CustomAuthenticationFilter` 가 있고, 틀린 apiKey 는 **컨트롤러에 가기 전에** 401-3 JSON
- [ ] Postman CLI 전체 통과 (관리자 API·재발급 반영)
- [ ] README: 단계별 섹션 · 스크린샷 · 강의 코드와 다른 점 · Q&A

## Testing Strategy

- **컨트롤러(MockMvc)**: 토큰만으로 인증(존재하지 않는 id 의 토큰도 통과 = DB 미조회 증명), 재발급 헤더·쿠키, 관리자 API 200/403/401, 필터 입구컷(핸들러 없음)
- **단위·통합**: `AuthTokenServiceTest`(payload 에 name), `MemberServiceTest`(BCrypt 저장·`checkPassword`),
  `SecurityConfigTest`(필터 체인 순서, H2 콘솔 `X-Frame-Options: SAMEORIGIN`), `CustomAuthenticationFilter` 로그(`OutputCaptureExtension`)
- **실행**: bootRun(메모리 DB) → curl SQL 로그, 10초 만료 실험, H2 콘솔 비밀번호 해시, 순환참조 재현, Postman CLI

## Out of Scope (113강 이후)

- 필터에서 시큐리티 `SecurityContextHolder` 에 인증 정보 저장, `authorizeHttpRequests` 로 관리자 경로 인가, `@PreAuthorize`
- `Rq.getActor` 를 시큐리티 기반으로 교체(지금은 필터와 Rq 가 **같은 인증을 두 번** 한다 — 남은 문제로 기록)
- 시큐리티 기본 401/403 응답을 RsData 로 바꾸기(EntryPoint·AccessDeniedHandler), CORS, 쿠키 `SameSite`·`Secure`

## Open Questions (제안 포함)

1. **강사 108강의 인증 제외 목록 `/api/v1/members/join`** — 실제 가입 URL 은 `POST /api/v1/members` 라서 가입이 제외되지 않는다.
   (만료된 쿠키를 가진 브라우저가 가입하면 필터에서 401 이 날 수 있다)
   → 제안: 실제 URL `/api/v1/members` 를 넣는다. 테스트(쿠키에 틀린 apiKey 가 있어도 가입 201)로 고정, README 표에 기록.
2. **강사 112강 필터의 JSON 응답 `application/json`** — 문자셋이 없으면 `getWriter()` 가 ISO-8859-1 이라 한글 msg 가 깨질 수 있다.
   → 제안: `application/json;charset=UTF-8` (실행해서 확인 후 결정), 확인 결과를 README 에.
3. **필터가 apiKey·accessToken 을 DEBUG 로그로 출력**(108강) — 개발 편의지만 토큰이 로그에 남는다.
   → 제안: 강의대로 두되(dev·test 만 DEBUG) 주석·README 에 "운영 로그에 비밀값을 남기지 말 것" 명시.
4. **강사 094-3 에는 글 수 API 의 권한 없음 테스트가 없다.**
   → 제안: user1 → 403-1, 인증 없음 → 401-1 테스트 추가.
5. **필터와 `Rq.getActor` 가 둘 다 재발급** — 같은 요청에 `accessToken` 쿠키가 두 번 내려간다(같은 초면 값도 같다).
   → 제안: 113강 이후 `Rq` 가 정리되므로 지금은 강의대로. 테스트는 "마지막 쿠키 == 헤더" 로 검사해 초 경계에서 흔들리지 않게.
