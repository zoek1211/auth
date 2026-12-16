# Spec: 시큐리티 마무리 — Principal 로 회원 복원 · Jackson · @WithUserDetails · 쿠키 · CORS (slog 14181 123~132강) — V7

> V1(1~17강)은 [`SPEC.md`](SPEC.md), V2(18~34강)는 [`SPEC-V2.md`](SPEC-V2.md), V3(35~52강)는 [`SPEC-V3.md`](SPEC-V3.md),
> V4(53~75강)는 [`SPEC-V4.md`](SPEC-V4.md), V5(76~112강)는 [`SPEC-V5.md`](SPEC-V5.md), V6(113~122강)는 [`SPEC-V6.md`](SPEC-V6.md).
> 작업 흐름은 [`CLAUDE.md`](CLAUDE.md).

## Objective

V6 끝(122강)에서 남은 문제:
1. 인증 결과가 **두 군데**에 있다 — 시큐리티(`SecurityContextHolder` 의 `SecurityUser`)와 `Rq.actor`. 그래서 `Rq` 는 `@RequestScope` 여야 하고,
   필터는 같은 회원을 두 번 적는다.
2. JSON 오류 응답을 **문자열 템플릿**으로 직접 쓰는 곳이 셋(필터, EntryPoint, AccessDeniedHandler) — 이스케이프 위험, 컨트롤러 오류 응답과 모양이 다르다(`data` 없음).
3. 테스트마다 "회원 조회 → apiKey → `Authorization` 헤더" 보일러플레이트가 반복된다.
4. 쓰지 않는 시큐리티 기능(폼 로그인·로그아웃·HTTP Basic·세션 관리)이 켜진 채라 설정만 보고 동작을 알기 어렵다.
5. 쿠키는 세션 쿠키(브라우저를 닫으면 사라짐)이고 `Secure`·`SameSite` 가 없다. CORS 는 MVC 설정(`WebMvcConfig`)에 있어 시큐리티보다 늦게 동작한다.

V7 에서 하는 일:
- `Rq.getActor()` 가 `SecurityContextHolder` 의 `SecurityUser` 로부터 `Member` 를 **복원** → `Rq.actor` 필드·`@RequestScope` 제거 (123강). 124강(SecurityContext 수명)은 설명 → README
- 오류 JSON 을 Jackson(`ObjectMapper`)으로 (125강) → `Ut.json.toString` (126강) → 스프링 부트가 만든 `ObjectMapper` 를 쓰도록 (127강)
- 모든 액션의 `@Operation`·`@Transactional` 점검 (128강)
- REST API 에서 쓰지 않는 시큐리티 기능 명시적으로 끄기 (129강)
- `UserDetailsService` 구현체 + `@WithUserDetails` 로 테스트 보일러플레이트 제거 (130강)
- 쿠키 `Domain=localhost`, `Secure`, `SameSite=Strict`, `Max-Age=1년` (131강)
- CORS 를 시큐리티 설정으로 옮기고 `WebMvcConfig` 삭제 (132강)

- 사용자: 이 저장소로 강의를 따라가는 학습자(본인)
- 참고: 강의 노트 123~132강, 강사 저장소 tags `123`~`132`

### 최종 API 계약 (V7 완료 시점 = 132강)

URL·resultCode·msg 는 V6 와 같다. 바뀌는 것:

| 항목 | V6 | V7 |
|---|---|---|
| 필터·EntryPoint·AccessDeniedHandler 의 오류 JSON | `{"resultCode", "msg"}` (문자열 템플릿) | `{"resultCode", "msg", "data": null}` — 컨트롤러 오류 응답과 같은 모양 (Jackson, 125강) |
| 로그인·재발급 쿠키 (`apiKey`, `accessToken`) | `Path=/; HttpOnly` (세션 쿠키) | `Path=/; Domain=localhost; Max-Age=31536000; Secure; HttpOnly; SameSite=Strict` (131강) |
| 로그아웃 쿠키 삭제 | `Max-Age=0` 계열 | 같은 속성 + 수명 0 (이름·Path·Domain 이 만들 때와 같아야 지워진다) |
| CORS (`/api/**`, 오리진 `https://cdpn.io`, `http://localhost:3000`) | MVC `WebMvcConfig` | 시큐리티 `cors(...)` + `CorsConfigurationSource` 빈. 메서드에 `OPTIONS` 포함 (132강) |
| 시큐리티 기능 | 기본값 | `formLogin`·`logout`·`httpBasic`·`sessionManagement` disable (129강) |

- `Rq.getActor()` 의 결과는 V6 와 같다(인증됐으면 id·username·name 을 가진 `Member`, 아니면 null). 다만 출처가 `Rq.actor` 필드 → `SecurityContextHolder` 로 바뀐다
- `UserDetailsService`(`CustomUserDetailsService`)는 **테스트의 `@WithUserDetails` 용**이다. 실제 요청의 인증은 여전히 `CustomAuthenticationFilter`(apiKey·JWT)

## Commit Plan

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 090 | docs: V7 스펙·계획 | | |
| 091 | [1/12] `Rq.getActor()` 는 시큐리티 Principal 로부터 회원 복원, `@RequestScope` 제거 | 123~124 | `123` |
| 092 | [2/12] 필터의 오류 JSON 을 Jackson 으로 (`ObjectMapper` 주입) | 125 | `125`, `125-2` |
| 093 | [3/12] 시큐리티 401/403 JSON 도 Jackson 으로 | 125 | `125-3` |
| 094 | [4/12] `Ut.json.toString` — 어디서든 JSON 화 | 126 | `126` |
| 095 | [5/12] `Ut.json` 이 스프링 부트의 `ObjectMapper` 를 쓴다 (`AppConfig` 를 바라보는 구조) | 127 | `127` |
| 096 | [6/12] `Ut` 가 `AppConfig` 를 모르게 (`AppConfig` 가 넣어 준다) | 127 | `127-2` |
| 097 | [7/12] 액션 `@Operation`·`@Transactional` 점검을 테스트로 | 128 | `128` |
| 098 | [8/12] REST API 에서 안 쓰는 시큐리티 기능 끄기 | 129 | `129` |
| 099 | [9/12] `CustomUserDetailsService` + `@WithUserDetails` (관리자 테스트) | 130 | `130`, `130-2` |
| 100 | [10/12] 나머지 테스트에도 `@WithUserDetails` | 130 | `130-3` |
| 101 | [11/12] 쿠키 `Secure`·`SameSite=Strict`·`Max-Age=1년` | 131 | `131` |
| 102 | [12/12] CORS 를 시큐리티로, `WebMvcConfig` 삭제 | 132 | `132` |
| 103 | docs: V7 정리 | | |

- 강사 `125` 는 "Bearer 형식 아님" 테스트 추가뿐 — 이 저장소에는 V5(071~072)부터 같은 테스트가 있으므로 `125-2` 와 한 커밋으로.
- 강사 `130` 은 `UserDetailsService` 가 없어 **테스트가 실패하는** 커밋이다. 이 저장소는 커밋마다 테스트가 통과해야 하므로
  `130`+`130-2` 를 한 커밋(099)으로 하고, 실패 상태는 실행해서 캡처한 로그를 README 에 남긴다 (V6 의 121강 실험과 같은 방식).
- 128강: 이 저장소는 이미 모든 액션에 `@Operation`·맞는 `@Transactional` 이 있다(강사 코드에서 빠진 곳을 처음부터 채웠다).
  그래서 코드 변경 대신 강의의 "주기적으로 점검" 을 **리플렉션 테스트**로 만든다 — 다음에 빠뜨리면 테스트가 알려 준다.

## Boundaries

- **Always**: 강사 코드의 이름(`Ut.json.toString`, `CustomUserDetailsService`, `Member.getAuthorities`, `corsConfigurationSource`)·URL·resultCode·msg·쿠키 속성,
  커밋마다 테스트 통과·태그, 주석에 강의 번호
- **Ask first**: Spring Boot 버전 변경, 의존성 추가 (V7 은 추가 없음 — `spring-security-test` 는 이미 있다)
- **Never**: 132강 이후 기능 미리 구현, 테스트 삭제·`@Disabled`, `db_dev.mv.db` 커밋

## Success Criteria

- [x] 각 커밋 `./gradlew test` 통과, 태그 `090`~`103`
- [x] `Rq` 에 요청별 필드가 없고 싱글톤이다. `getActor()` 는 `SecurityContextHolder` 로부터 복원 (테스트)
- [x] 필터·EntryPoint·AccessDeniedHandler 의 오류 JSON 이 Jackson 으로 만들어지고 `data: null` 을 포함 (테스트)
- [x] `Ut.json` 이 쓰는 `ObjectMapper` 가 스프링 빈과 **같은 객체** (테스트), `standard` 패키지에 스프링 import 없음
  - 확인 방법 조정(097·101): 테스트 컨텍스트가 2개라 static 필드엔 마지막 컨텍스트의 빈이 남는다 → "부트 모듈 등록 + `AppConfig.getObjectMapper()` 와 같은 객체" 로 검증 (`UtTest` t4)
- [x] 모든 액션에 `@Operation`, GET 액션의 `@Transactional` 은 `readOnly` (테스트)
- [x] 인증 정보 보일러플레이트 대신 `@WithUserDetails` — 인증 방식 자체를 검증하는 테스트는 헤더·쿠키 그대로
- [x] 로그인 쿠키에 `Secure`·`SameSite=Strict`·`Max-Age=31536000`·`Domain=localhost` (테스트 + curl)
- [x] CORS preflight 가 시큐리티에서 처리된다 (테스트 + curl)
- [x] Postman CLI 전체 통과
- [x] README: 단계별 섹션 · 스크린샷 · 강의 코드와 다른 점 · Q&A · 한눈에 보기 갱신

## Testing Strategy

- **Rq 단위**: `SecurityContextHolder` 에 `SecurityUser` 를 직접 넣고 `getActor()` 결과 확인, Rq 가 싱글톤인지
- **MockMvc**: 오류 JSON 의 `data` 키, 쿠키 속성(`Secure`, `SameSite`, `Max-Age`, `Domain`), CORS preflight(`OPTIONS` + `Origin` + `Access-Control-Request-Method`)
- **리플렉션**: 128강 규칙(액션 메서드의 어노테이션)
- **`@WithUserDetails`**: `CustomUserDetailsService` 가 없으면 실패하는 것을 실행해서 확인(캡처), 만든 뒤 통과
- **실행**: bootRun(8081, 메모리 DB) → curl 로 쿠키 속성·CORS·오류 JSON, Postman CLI

## Out of Scope

- 권한 컬럼(지금도 관리자 = username `admin`·`system`, 93강), `@PreAuthorize`
- 운영용 쿠키 도메인 설정(지금은 강사 코드대로 `localhost` 고정), CORS 오리진의 설정 파일화

## Open Questions (제안 포함)

1. **`Ut.json.toString` 의 예외 처리** — 강사 코드는 `catch (Exception e)` 로 모든 예외를 삼키고 기본값(null)을 돌려준다.
   `ObjectMapper` 가 아직 주입되지 않은 경우(NPE)까지 null 로 숨겨져, 응답 본문이 비는 원인을 찾기 어렵다.
   → 제안: V4 의 `Ut.jwt` 처럼 **직렬화 실패(`JacksonException`)만** 기본값으로 바꾸고, 그 밖의 예외는 그대로 드러낸다. README 다른 점 표에.
2. **129강 `sessionManagement` disable 후에도 JSESSIONID 가 생기나?** (V6 에서 익명 401 응답에 JSESSIONID 가 생기는 것을 확인 — `RequestCache`)
   → 제안: 실행해서 확인하고 결과를 테스트로 고정. 남으면 "남은 문제" 로 기록(강사 코드 범위를 넘는 `requestCache` 설정은 하지 않음).
3. **132강 이전 CORS 의 문제를 재현할 수 있나?** — MVC CORS 는 시큐리티 필터 **뒤**에서 동작한다.
   → 제안: 102 에서 "로그인 필요 API 의 preflight" 를 테스트로 만들어 101 상태에서 실행해 보고, 결과(막히는지)를 README 에 캡처.
4. **131강 `Secure` 쿠키를 `http://localhost` 에서 쓸 수 있나?** — 브라우저·curl·Postman 이 `localhost` 를 보안 출처로 취급하는지.
   → 제안: curl·Postman CLI 로 실제로 쿠키 인증이 되는지 확인하고 README 에 결과를 적는다.
