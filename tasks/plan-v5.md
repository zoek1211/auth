# Implementation Plan V5: 액세스 토큰 고속 인증·재발급 · 관리자 API · 스프링 시큐리티 도입 준비 (slog 14181 76~112강)

Source spec: [`SPEC-V5.md`](../SPEC-V5.md) · 작업 흐름: [`CLAUDE.md`](../CLAUDE.md)

Tasks tracked in GitHub Issues: https://github.com/zoek1211/auth/issues (#44 ~ #61)

## Overview

Part A(76~89강)에서 3부 「Access Token(JWT)」을 끝낸다. 유효한 액세스 토큰이면 **DB 를 전혀 거치지 않고** 인증하고,
만료되면 apiKey(리프레시 토큰 역할)로 **새 액세스 토큰을 재발급**한다.
Part B(90~112강)에서 관리자 API 로 "액션마다 인증/인가" 문제를 만들고, 스프링 시큐리티를 도입해 **커스텀 인증 필터**까지 준비한다.
시큐리티로 인가하는 것은 113강 이후.

커밋 번호는 V4 에 이어서 `055` 부터 (055 = 이 문서 커밋, 056~073 = 구현, 074 = 정리 docs).

## Architecture Decisions

Part A
- **토큰만으로 회원 객체** (84강): `new Member(id, username)` — 영속 상태가 아닌 "신분증 사본". id 만 있으면 JPA 연관관계(FK)는 저장된다.
  `BaseEntity.id` 는 `@Setter(PROTECTED)` 로 자식만 세팅 (084-2)
- **정보표현 > 쿼리 줄이기** (85~86강): 작성자 이름이 필요해서 `name` 까지 JWT 에 넣는다. 그 이상(가입일 등)은 넣지 않는다 —
  쿠키는 모든 요청에 실리므로 토큰이 커지면 모든 요청이 무거워진다 (85강)
- **최신성이 필요하면 DB** (87강): JWT 의 값은 "발급 시점" 의 값이다. 내 정보처럼 지금 값이 필요하면 `findById`
- **재발급은 백엔드가** (88강): 프론트가 401 → 재발급 API → 재시도를 매번 구현하는 대신,
  백엔드가 apiKey 로 인증한 김에 새 토큰을 `Authorization` 응답 헤더 + `accessToken` 쿠키로 준다. 쿠키 방식이면 프론트는 할 일이 없다
- **리프레시 토큰(apiKey)은 만료·갱신 없음** (79강, 강사 방식): 동시 요청에도 꼬이지 않고 구현이 쉽다

Part B
- **관리자 = username `admin`·`system`** (93강): 아직 권한 컬럼이 없다. `Member.isAdmin()` 한 곳에 규칙을 둔다
- **시큐리티는 일단 전부 허용** (97강): 의존성만 넣으면 모든 요청이 막힌다. 지금 인가는 컨트롤러가 하고 있으므로 `permitAll`,
  REST API + 쿠키 `SameSite=Lax`(브라우저 기본) 환경이라 CSRF 토큰은 끈다 (98강)
- **비밀번호는 단방향 해시** (104강): BCrypt — 같은 비밀번호도 매번 다른 해시(솔트), 비교는 `matches`
- **커스텀 필터 위치** (102·105강): 시큐리티가 "인증됐나" 를 판단하기 전(`UsernamePasswordAuthenticationFilter` 앞)에 우리 방식(JWT·apiKey)을 처리
- **필터는 신분증 확인만, 입장 여부는 나중에** (110강): 인증 정보가 없으면 그냥 통과. 로그인이 필요한지는 인가 단계가 정한다
- **필터 예외는 직접 응답** (112강): 필터는 `DispatcherServlet` 밖이라 `@RestControllerAdvice` 가 못 잡는다

## Task List

### Part A — Phase 1: DB 없이 인증 (76~84강)
- [ ] #44 accessToken 유효하면 apiKey 틀려도 글 작성 (76~81강) — S
- [ ] #45 DB 조회 없이 회원 객체 (82~84강) — M

### Part A — Phase 2: JWT 에 무엇을 넣을까 (85~87강)
- [ ] #46 글 작성 작성자 이름 findById (85강) — S
- [ ] #47 JWT name claim (86강) — M
- [ ] #48 내 정보 최신성 findById (87강) — S

### Part A — Phase 3: 재발급 (88~89강)
- [ ] #49 무효 토큰 → apiKey 로 재발급 (88강) — M
- [ ] #50 실제 만료 확인 + Postman 토큰 갱신 (89강) — S

### Checkpoint A
- [ ] `./gradlew test` 통과, curl 로 토큰 인증 SQL 0회·10초 만료 후 재발급 확인, Postman CLI 통과

### Part B — Phase 4: 관리자 API (90~95강)
- [ ] #51 관리자 회원 다건조회 + MemberWithUsernameDto (90강) — M
- [ ] #52 내 정보 응답 간소화 (91강) — S
- [ ] #53 관리자 회원 단건조회 (92강) — S
- [ ] #54 isAdmin + 403-1 (93강) — S
- [ ] #55 관리자 글 수 (94~95강) — S

### Part B — Phase 5: 스프링 시큐리티 (96~104강)
- [ ] #56 시큐리티 도입 + SecurityConfig (96~103강) — M
- [ ] #57 비밀번호 암호화 (104강) — M

### Part B — Phase 6: 커스텀 인증 필터 (105~112강)
- [ ] #58 CustomAuthenticationFilter + 로그 레벨 (105~107강) — M
- [ ] #59 필터에서 apiKey·accessToken 읽기 + 순환참조 (108~109강) — M
- [ ] #60 인증 정보 없으면 통과 (110강) — S
- [ ] #61 필터에서 인증, 실패 시 JSON 입구컷 (111~112강) — M

### Checkpoint B
- [ ] `./gradlew test` 통과, Postman CLI 전체 통과, curl 로 필터 입구컷 확인, README 정리

## Risks and Mitigations

| 위험 | 영향 | 대응 |
|---|---|---|
| 토큰으로 만든 `Member` 는 영속 상태가 아님 | 글 저장 시 `TransientObjectException`, 응답 필드 null | id 가 0 이 아니면 Hibernate 는 detached 로 보고 FK 만 쓴다 → 테스트로 확인. 빈 필드는 85~87강 흐름대로 |
| 기존 V4 테스트(t18~t22)가 `/me` 의 `name` 을 확인 | 057 에서 name 이 null 이 되어 실패 | 057 시점 계약(id 로 확인) + "남은 문제" 재현 테스트, 059·060 에서 다시 강화 |
| 시큐리티 의존성 추가 즉시 모든 요청 401 | 전체 테스트 실패 | 096+097 한 커밋 |
| 기존 `db_dev` 는 평문 비밀번호 | 104강 이후 dev 에서 로그인 실패 | README 에 `db_dev.mv.db` 삭제 안내, 캡처는 메모리 DB |
| `@Component` 필터는 서블릿 필터로도 자동 등록됨 | 같은 요청에 두 번 실행? | `OncePerRequestFilter` 가 요청당 1회 보장 → README Q&A 에 설명 |
| 필터·Rq 가 둘 다 재발급 | 같은 요청에 accessToken 쿠키 2개 | 113강 이후 정리. 테스트는 마지막 쿠키로 비교 |
| 순환참조(필터 → Rq → MemberService → SecurityConfig → 필터) | 앱 기동 실패 | `PasswordEncoder` 를 `AppConfig` 로 (108-2). 재현은 캡처로만 |
