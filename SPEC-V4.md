# Spec: 개발 편의 · 로그아웃 · Swagger 인증 · JWT 액세스 토큰 (slog 14181 53~75강) — V4

> V1(1~17강)은 [`SPEC.md`](SPEC.md), V2(18~34강)는 [`SPEC-V2.md`](SPEC-V2.md), V3(35~52강)는 [`SPEC-V3.md`](SPEC-V3.md). 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).
>
> V4 는 두 파트로 진행한다.
> - **Part A (53~59강, 2부 「HTTP ONLY 쿠키」 마무리)** — 샘플 회원 apiKey = username(개발 모드만), 로그아웃(쿠키 삭제), Swagger 인증 버튼
> - **Part B (60~75강, 3부 「Access Token(JWT)」)** — JWT 액세스 토큰을 만들고, 로그인 때 발급하고, 인증할 때 apiKey 보다 먼저 본다

## Objective

V3 끝에서 남은 문제:
1. 샘플 회원의 apiKey 가 UUID 라서 Postman·curl 로 테스트할 때마다 **로그인해서 복사**해야 한다 (53강)
   → 개발·테스트 모드에서는 apiKey 를 username 과 같게(`user1` 의 apiKey = `user1`). 운영 모드에서는 하면 안 된다 (54강)
2. 로그아웃이 없다. apiKey 쿠키는 **HttpOnly** 라서 브라우저 JS 로 지울 수 없다 → 서버가 지워야 한다 (55강)
3. Swagger UI 에서 Authorization 헤더를 넣을 방법이 없다 (쿠키로만 가능, 56강) → `@SecurityScheme` 으로 Authorize 버튼 (57강)
4. `setCookie` 와 `deleteCookie` 가 거의 같은 코드 → 빈 값이면 삭제로 합친다 (59강)
5. **모든 인증 요청이 `SELECT ... WHERE api_key = ?` 를 한 번씩 실행한다** (61~62강)
   → 시크릿 키로 서명한 JWT(액세스 토큰)는 **DB 없이** 위조 여부를 알 수 있다 (63강)
   → JWT 를 만들고(64~68강), 검증·해석하고(69~72강), 설정 파일로 빼고(73강), 로그인 때 발급하고(74강), 인증 때 먼저 본다(75강)
   → apiKey 는 버리지 않는다: 액세스 토큰이 만료·위조됐을 때 쓰는 **리프레시 토큰** 역할 (60·74강)

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 53~75강, 강사 저장소 tags `053`~`075`
- 56·58·60~63·67강은 설명 강의(코드 변경 없음) → README 에 정리 (56강은 Swagger UI 화면으로)

### 최종 API 계약 (V4 완료 시점 = 75강)

**로그인** `POST /api/v1/members/login` — V3 + `data.accessToken`, 쿠키 2개 (74강)

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 200 | `200-1` | `{nickname}님 환영합니다.` · data = `{ item: MemberDto, apiKey, accessToken }` |

```
Set-Cookie: apiKey={apiKey}; Path=/; HttpOnly
Set-Cookie: accessToken={JWT}; Path=/; HttpOnly
```

**로그아웃** `DELETE /api/v1/members/logout` — 신규 (55강), 인증 불필요

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 항상 | 200 | `200-1` | `로그아웃 되었습니다.` |

```
Set-Cookie: apiKey=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/; HttpOnly
Set-Cookie: accessToken=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/; HttpOnly     (74강부터)
```

서버 코드는 `cookie.setMaxAge(0)`. 강의 화면은 `Max-Age=0` 이지만 이 저장소의 Tomcat 은 같은 뜻을 과거 `Expires` 로 쓴다 (043 에서 확인).

**인증이 필요한 요청** — 글·댓글 작성/수정/삭제, 내 정보 — `Rq.getActor()` (75강)

인증 정보를 찾는 곳:
1. `Authorization` 헤더가 있으면 **헤더만** — `Bearer {apiKey} {accessToken}` (accessToken 은 생략 가능)
2. 헤더가 없으면 쿠키 — `apiKey`, `accessToken`

회원을 정하는 순서:
1. accessToken 이 있고 **유효**하면(서명·만료 OK) → payload 의 `id` 로 회원 (75강은 아직 `findById` — 임시)
2. 아니면 apiKey 로 회원 (V3 그대로)

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| apiKey 가 없음 (accessToken 만 있어도) | 401 | `401-1` | `로그인 후 이용해주세요.` |
| 헤더가 `Bearer ` 로 시작하지 않음 | 401 | `401-2` | `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| accessToken 이 없거나 무효 **그리고** apiKey 회원 없음 | 401 | `401-3` | `API 키가 유효하지 않습니다.` |

→ **apiKey 는 필수, accessToken 은 선택** (75강 제목). accessToken 이 유효하면 apiKey 는 DB 에서 확인하지 않는다.

**인가(403)**, **내 정보**, **회원가입** — V3 그대로

### 설정 (73강)

```yaml
custom:
  jwt:
    secretKey: <64바이트 이상 문자열>      # HS512 → 512비트 이상. 저장소 값은 로컬 샘플
  accessToken:
    expirationSeconds: "#{60*20}"          # 20분 (SpEL)
```

### 샘플 데이터 (53~54강)

| 프로필 | 샘플 회원 apiKey |
|---|---|
| dev, test | username 과 같음 (`system`, `admin`, `user1`, `user2`, `user3`) |
| prod | 가입 시 발급한 UUID 그대로 |

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 040 | docs: V4 스펙·계획 | | |
| 041 | [1/13] 샘플 회원 apiKey = username (`Member.modifyApiKey`) | 53 | `053` |
| 042 | [2/13] `AppConfig.isNotProd()` — 운영 모드가 아닐 때만 (static 필드 세터 주입) | 54 | `054`, `054-2` |
| 043 | [3/13] 로그아웃 `DELETE /api/v1/members/logout` (`Rq.deleteCookie`) | 55~56 | `055`, `055-2` |
| 044 | [4/13] Swagger `@SecurityScheme` + `@SecurityRequirement` | 57~58 | `057`, `057-2` |
| 045 | [5/13] 쿠키 삭제 리팩토링 (`setCookie` 빈 값 = 삭제) | 59 | `059` |
| 046 | [6/13] jjwt 의존성 + `AuthTokenService` + JWT 생성 테스트 | 60~65 | `064`, `065` |
| 047 | [7/13] `Ut.jwt.toString(secret, expireSeconds, body)` | 66 | `066` |
| 048 | [8/13] `AuthTokenService.genAccessToken(member)` | 67~68 | `068` |
| 049 | [9/13] JWT 검증·payload 추출 — `Ut.jwt.isValid`, `Ut.jwt.payload` | 69~71 | `069`, `070`, `071` |
| 050 | [10/13] `AuthTokenService.payload(accessToken)` | 72 | `072` |
| 051 | [11/13] 시크릿 키·만료기간을 설정 파일로 (`@Value`) | 73 | `073` |
| 052 | [12/13] 로그인 시 accessToken 발급(본문 + 쿠키), 로그아웃 시 삭제 | 74 | `074`, `074-2` |
| 053 | [13/13] `Rq.getActor` — accessToken 우선, apiKey 필수 | 75 | `075` |
| 054 | docs: V4 정리 | | |

강사가 "테스트 먼저(`055`, `074`) → 구현(`055-2`, `074-2`)"으로 나눈 곳은 **커밋 하나**로 합친다 (각 커밋은 `./gradlew test` 통과).

## Boundaries

- **Always**: 강사 코드의 이름·URL·resultCode·msg·DTO 필드·설정 키(`custom.jwt.secretKey`, `custom.accessToken.expirationSeconds`), 커밋마다 테스트 통과·태그, 주석에 강의 번호
- **Ask first**: Spring Boot 버전 변경, jjwt 외 의존성 추가
- **Never**: 76강 이후 기능 미리 구현(액세스 토큰 재발급, DB 조회 없는 회원 객체, Spring Security), 테스트 삭제·`@Disabled`, `db_dev.mv.db` 커밋

## Success Criteria

- [ ] 각 커밋 `./gradlew test` 통과, 태그 `041`~`054`
- [ ] dev·test 에서 `Authorization: Bearer user1` 만으로 인증된다 (로그인 불필요)
- [ ] 로그아웃 응답이 `apiKey`·`accessToken` 쿠키를 "지금 만료"(`setMaxAge(0)`)·`Path=/`·`HttpOnly` 로 내려보낸다
- [ ] Swagger UI 에 Authorize 버튼이 있고, 입력한 값이 `Authorization: Bearer ...` 로 나간다
- [ ] `Ut.jwt` — 생성·검증·payload 추출 / 위조(다른 키)·만료·형식 오류는 `isValid == false`, `payload == null`
- [ ] 로그인 응답 `data.accessToken` 이 유효한 JWT 이고 payload 에 `id`, `username`
- [ ] 유효한 accessToken 이 있으면 apiKey 가 틀려도 인증 성공(accessToken 우선), accessToken 이 무효면 apiKey 로 인증, apiKey 가 없으면 401-1
- [ ] Postman CLI 전체 통과 (로그아웃·accessToken 요청 추가)
- [ ] README: 단계별 섹션 · 스크린샷 · 강의 코드와 다른 점 · Q&A

## Testing Strategy

- **단위**: `AppConfigTest`(test 프로필 → `isTest`/`isNotProd`), `AuthTokenServiceTest`(jjwt 직접 → `Ut.jwt` → 서비스, 위조·만료 케이스 추가)
- **컨트롤러(MockMvc)**: 로그아웃 쿠키 속성, 로그인 accessToken, getActor 우선순위 (헤더 3단 / 쿠키 2개 / 무효 토큰 → apiKey)
- **Swagger**: `GET /v3/api-docs/apiV1` 의 `components.securitySchemes.bearerAuth`
- **실행**: bootRun(메모리 DB) → curl · Swagger UI · Postman CLI

## Out of Scope (76강 이후)

- 액세스 토큰 만료 시 apiKey 로 **새 액세스 토큰 재발급**
- accessToken payload 만으로 회원 객체 만들기(DB 조회 제거) — 75강은 `findById` 임시 코드
- 쿠키 `Secure`·`SameSite`·`Max-Age`(영구 쿠키), 비밀번호 암호화, Spring Security, 운영 시크릿 키 관리(환경 변수 등)

## Open Questions (제안 포함)

1. **강사 `AppConfig.isTest()` 가 `!matchesProfiles("test")`** — 이름과 반대로 동작한다(오타로 보임).
   → 제안: `matchesProfiles("test")` 로 바르게 구현하고 테스트로 고정, README 표에 기록. (아직 아무도 안 쓰므로 다음 구간에 영향 없음)
2. **강사 054 의 `BaseInitData`** — `modifyApiKey` 가 조건 없는 줄과 `if (isNotProd)` 줄로 **두 번** 남아 있다(admin~user3). 그대로면 운영에서도 바뀐다.
   → 제안: 조건부 한 줄만. 5명 반복은 헬퍼 메서드로.
3. **시크릿 키를 `application.yaml` 에 커밋** — 강의 방식. 운영이라면 환경 변수·비밀 저장소로 덮어써야 한다.
   → 제안: 강의대로 두고 주석·README 에 "로컬 샘플 값, 운영은 덮어쓰기" 명시.
4. **`Ut.jwt.isValid/payload` 의 `catch (Exception e)`** — 모든 예외를 삼킨다.
   → 제안: `JwtException | IllegalArgumentException`(jjwt 가 던지는 검증 실패 + null/빈 문자열)만 잡는다. 동작은 같고 버그(NPE 등)는 숨기지 않는다.
5. **`secret.getBytes()`** — 플랫폼 기본 문자셋에 의존.
   → 제안: `getBytes(StandardCharsets.UTF_8)` 명시.
