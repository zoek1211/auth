# Implementation Plan V4: 개발 편의 · 로그아웃 · Swagger 인증 · JWT 액세스 토큰 (slog 14181 53~75강)

Source spec: [`SPEC-V4.md`](../SPEC-V4.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#31 ~ #43)

## Overview

2부(HTTP ONLY 쿠키)를 마무리하고(Part A, 53~59강), 3부에서 **JWT 액세스 토큰**을 도입한다(Part B, 60~75강).
인증 요청마다 실행되던 `SELECT ... WHERE api_key = ?` 를 줄이는 것이 목표다. (75강은 아직 `findById` 를 하므로 실제로 줄어드는 것은 76강 이후)

커밋 번호는 V3 에 이어서 `040` 부터 (040 = 이 문서 커밋, 041~053 = 구현, 054 = 정리 docs).

## Architecture Decisions

Part A
- **샘플 apiKey = username** (53강): 개발 중 Postman·curl 에 `Bearer user1` 만 쓰면 된다. 가입 API 로 만든 회원은 여전히 UUID.
- **운영 모드에서는 하지 않는다** (54강): 운영 DB 의 apiKey 가 추측 가능한 값이면 곧바로 사칭 가능 → `AppConfig.isNotProd()`
- **`AppConfig` 는 static 메서드** (54강): `if (AppConfig.isNotProd())` 처럼 어디서든 주입 없이. static 필드는 롬복 생성자 주입이 안 되므로
  `@Autowired` **세터**(static 아님)로 채운다 (054-2 방식)
- **로그아웃 = 서버가 쿠키 삭제** (55강): HttpOnly 쿠키는 JS 로 못 지운다 → 같은 이름·같은 Path 의 쿠키를 `Max-Age=0` 으로 내려 덮어쓴다
- **Swagger `bearerAuth`** (57강): `@SecurityScheme`(문서 전체에 "인증 방식" 정의) + `@SecurityRequirement`(이 컨트롤러는 그 방식을 쓴다)
- **`setCookie(name, "")` = 삭제** (59강): 쿠키 생성 규칙(Path, HttpOnly)을 한 곳에만 둔다

Part B
- **apiKey = 리프레시 토큰 역할, accessToken = JWT** (60강): apiKey 는 DB 조회가 필요(일련번호 조회)하지만 폐기 가능,
  JWT 는 시크릿 키만으로 검증(위조지폐 감정)하지만 발급 후 폐기 불가 → 수명을 짧게(20분)
- **레이어** (65강): `MemberService` → `AuthTokenService` → `Ut.jwt` → jjwt. 서비스는 jjwt 를 모른다.
  `AuthTokenService` 는 `MemberService` 만 쓴다(074-2 에서 package-private)
- **payload = `{id, username}`** (67~68강): 회원을 특정할 최소 정보. 비밀번호 등 민감 정보는 넣지 않는다 (JWT 는 인코딩이지 암호화가 아니다, 65강)
- **시크릿·만료는 설정 파일** (73강): 코드에서 빼야 환경별로 바꿀 수 있다
- **accessToken 우선, apiKey 필수** (75강): 유효한 accessToken → 그 회원. 무효(만료·위조) → apiKey 로 인증(리프레시 토큰처럼)
- **헤더 형식** `Bearer {apiKey} {accessToken}` (75강): 쿠키와 같은 정보를 헤더 하나로

## Task List

### Part A — Phase 1: 개발 편의 (53~54강)
- [ ] #31 샘플 회원 apiKey = username (53강) — S
- [ ] #32 AppConfig.isNotProd — 운영 모드 제외 (54강) — S

### Part A — Phase 2: 로그아웃 · Swagger (55~59강)
- [ ] #33 로그아웃 DELETE /api/v1/members/logout (55~56강) — S
- [ ] #34 Swagger @SecurityScheme / @SecurityRequirement (57~58강) — S
- [ ] #35 쿠키 삭제 리팩토링 (59강) — S

### Checkpoint A
- [ ] `./gradlew test` 통과, Swagger UI 에서 Authorize(`user1`) → 글 작성 201, 로그아웃 → 쿠키 삭제

### Part B — Phase 3: JWT 만들기 (60~68강)
- [ ] #36 jjwt + AuthTokenService + JWT 생성 테스트 (60~65강) — S
- [ ] #37 Ut.jwt.toString (66강) — S
- [ ] #38 AuthTokenService.genAccessToken (67~68강) — S

### Part B — Phase 4: JWT 읽기 (69~73강)
- [ ] #39 Ut.jwt.isValid / payload (69~71강) — M
- [ ] #40 AuthTokenService.payload (72강) — S
- [ ] #41 시크릿 키·만료기간 설정 파일로 (73강) — S

### Part B — Phase 5: 인증에 적용 (74~75강)
- [ ] #42 로그인 시 accessToken 발급, 로그아웃 시 삭제 (74강) — M
- [ ] #43 getActor: accessToken 우선, apiKey 필수 (75강) — M

### Checkpoint B
- [ ] `./gradlew test` 통과, Postman CLI 전체 통과, curl 로 accessToken 우선 확인, README 정리

## Risks and Mitigations

| 위험 | 영향 | 대응 |
|---|---|---|
| 053 이후 test 프로필 apiKey 가 `user1` 등으로 바뀜 | apiKey 를 UUID 로 가정한 테스트 실패 | 테스트는 `member.getApiKey()` 로 읽는다. 깨지면 그 시점 계약에 맞게 수정 |
| 기존 `db_dev` 파일 DB 는 회원이 이미 있어 `work1` 이 건너뜀 | dev 에서 apiKey 가 계속 UUID | README 에 안내(파일 삭제 또는 메모리 DB 로 실행). 스크린샷은 `--spring.datasource.url=jdbc:h2:mem:...` 로 |
| HS 시크릿 키가 짧으면 jjwt `WeakKeyException` | 앱 기동 실패 | 64바이트 이상 키, 테스트로 확인 |
| JWT payload 의 숫자가 `Integer` 로 돌아옴 | `(long)` 캐스팅 시 `ClassCastException` | `id` 를 처음부터 `int` 로 넣고 꺼낸다(엔티티 id 가 int) |
| 만료 테스트가 시간에 의존 | 불안정 | 만료시간 음수(`-1`초)로 "이미 만료된" 토큰을 만들어 sleep 없이 |
| Postman 쿠키 저장소에 accessToken 이 남음 | "인증 없음" 요청이 통과 | V3 처럼 Pre-request 에서 쿠키 삭제, 로그아웃 요청으로 확인 |
