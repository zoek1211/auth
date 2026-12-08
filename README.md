# auth — 스프링부트 인증/인가 학습 저장소

[slog 14181 「스프링부트, 인증, 인가」](https://www.slog.gg/p/14181) 1부(API KEY) **1~17강**을 반영한 저장소입니다.
기반 코드는 [jhs512/p-14172-2 `068`](https://github.com/jhs512/p-14172-2/tree/068),
비교 기준은 강사 저장소 [jhs512/p-14181-2](https://github.com/jhs512/p-14181-2) 입니다.

인증 수단이 **username → username+password → apiKey** 로 진화하는 과정을 커밋 하나하나로 남겼습니다.
각 단계마다 **핵심 코드 · 코드 읽기 · 남은 문제**를 정리해서, README 만 따라 읽어도 흐름이 잡히도록 했습니다.

## 목차

- [한눈에 보기](#한눈에-보기)
  - [인증 수단의 진화](#인증-수단의-진화)
  - [글 작성 요청 한 번의 흐름](#글-작성-요청-한-번의-흐름)
  - [응답 양식: RsData 와 resultCode](#응답-양식-rsdata-와-resultcode)
- [직접 실행해 보기](#직접-실행해-보기)
  - [1. 실행](#1-실행)
  - [2. 회원의 apiKey 확인 (H2 콘솔)](#2-회원의-apikey-확인-h2-콘솔)
  - [3. Swagger UI 로 글 작성](#3-swagger-ui-로-글-작성)
  - [4. Postman 으로 글 작성](#4-postman-으로-글-작성)
  - [5. curl 로 실패 케이스 확인](#5-curl-로-실패-케이스-확인)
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
| [008](#008--apikey-인증) | `?apiKey=3f2b8c1e-...` | apiKey 로 회원 조회 | apiKey 를 사람이 외우기 어려움 → 로그인(18강~) |

### 글 작성 요청 한 번의 흐름

최종 단계(008)에서 `POST /api/v1/posts?apiKey=...` 가 처리되는 과정입니다.

```mermaid
sequenceDiagram
    autonumber
    participant C as 클라이언트<br/>(Postman/Swagger)
    participant V as 검증<br/>(@Valid / @Validated)
    participant Ctrl as ApiV1PostController.write
    participant MS as MemberService
    participant PS as PostService
    participant A as ResponseAspect
    participant H as GlobalExceptionHandler

    C->>V: POST /api/v1/posts?apiKey=...<br/>{"title","content"}
    alt body 검증 실패 (title 누락 등)
        V-->>H: MethodArgumentNotValidException
        H-->>C: 400 · 400-1 "title-NotBlank-..."
    else apiKey 누락/길이 오류
        V-->>H: ConstraintViolationException
        H-->>C: 400 · 400-1 "apiKey-NotBlank-..."
    end
    V->>Ctrl: 검증 통과
    Ctrl->>MS: findByApiKey(apiKey)
    alt 없는 apiKey
        Ctrl-->>H: throw ServiceException("401-1", ...)
        H-->>C: 401 · 401-1 "존재하지 않는 apiKey 입니다."
    end
    MS-->>Ctrl: Member(actor)
    Ctrl->>PS: write(actor, title, content)
    PS-->>Ctrl: Post
    Ctrl->>A: return RsData("201-1", ..., PostDto)
    A-->>C: 201 · 201-1 "N번 글이 작성되었습니다."
```

포인트는 **성공과 실패가 서로 다른 길로 상태코드를 정한다**는 것입니다.

- **성공**: 컨트롤러가 `RsData` 를 *반환* → [`ResponseAspect`](src/main/java/com/back/global/aspect/ResponseAspect.java) 가 resultCode 앞자리로 상태코드를 설정
- **실패**: 컨트롤러가 예외를 *던짐* → 반환값이 없으니 Aspect 는 동작하지 않음 → [`GlobalExceptionHandler`](src/main/java/com/back/global/globalExceptionHandler/GlobalExceptionHandler.java) 가 직접 설정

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
| `201-1` | 201 | 글 작성 성공 |
| `400-1` | 400 | 요청 형식/검증 오류 (body, 파라미터) |
| `401-1` | 401 | 인증 실패 — 존재하지 않는 apiKey |
| `404-1` | 404 | 데이터 없음 (없는 글 번호 등) |

---

## 직접 실행해 보기

### 1. 실행

```bash
./gradlew bootRun    # dev 프로필, 포트 8080
```

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- H2 콘솔: http://localhost:8080/h2-console

처음 실행할 때 [`BaseInitData`](src/main/java/com/back/global/initData/BaseInitData.java) 가 샘플 회원 5명과 글/댓글을 만듭니다.

| id | username | nickname | password |
|---|---|---|---|
| 1 | system | 시스템 | 1234 |
| 2 | admin | 관리자 | 1234 |
| 3 | user1 | 유저1 | 1234 |
| 4 | user2 | 유저2 | 1234 |
| 5 | user3 | 유저3 | 1234 |

### 2. 회원의 apiKey 확인 (H2 콘솔)

apiKey 는 회원이 만들어질 때 `UUID.randomUUID()` 로 **랜덤 발급**됩니다. 아직 로그인 API 가 없으므로(18강~)
지금은 DB 에서 직접 확인합니다.

**① 접속** — JDBC URL `jdbc:h2:./db_dev`, User Name `sa`, Password 비움 → **Connect**

![H2 콘솔 로그인 화면](docs/images/h2-login.png)

**② 조회**

```sql
SELECT ID, USERNAME, NICKNAME, API_KEY FROM MEMBER;
```

![H2 콘솔에서 회원별 apiKey 조회](docs/images/h2-member-apikey.png)

> - dev 프로필은 **파일 DB**(`./db_dev.mv.db`)를 씁니다. 샘플 데이터는 회원이 없을 때만 만들어지므로 재시작해도 apiKey 는 그대로입니다.
> - `db_dev.mv.db` 를 지우고 다시 실행하면 **새 apiKey** 가 발급됩니다. (스크린샷의 키는 제 로컬 값이라 여러분과 다릅니다)
> - 프로젝트를 여러 위치(IDE, 다른 폴더)에서 실행하면 `./db_dev` 도 위치마다 따로 생깁니다. 키가 안 맞으면 실행 위치를 확인하세요.

### 3. Swagger UI 로 글 작성

`POST /api/v1/posts` → **Try it out** → `apiKey` 에 user1 의 키, body 에 JSON → **Execute**

![Swagger UI: apiKey 파라미터와 요청 본문 입력](docs/images/swagger-write-request.png)

**성공 (201)** — `authorId: 3`, `authorName: "유저1"`. apiKey 의 주인이 작성자가 됩니다.

![Swagger UI: 201 응답](docs/images/swagger-write-201.png)

**없는 apiKey (401)** — `00000000-0000-0000-0000-000000000000` 처럼 형식은 맞지만 DB 에 없는 키

![Swagger UI: 401 응답](docs/images/swagger-write-401.png)

> Swagger UI 는 `@Size(min = 30, max = 50)` 를 OpenAPI 의 `minLength/maxLength` 로 읽어서
> **브라우저에서 먼저 막습니다.** 그래서 짧은 키(400)는 Swagger 로는 서버까지 가지 않습니다 → curl/Postman 으로 확인하세요.

### 4. Postman 으로 글 작성

1. 오른쪽 위 **No Environment** → **Environments** → **+** → 이름 `local`
2. 변수 추가 후 저장, 오른쪽 위에서 `local` 선택

   | Variable | Value |
   |---|---|
   | `baseURL` | `http://localhost:8080` |
   | `user1ApiKey` | H2 콘솔에서 확인한 user1 의 API_KEY |
   | `user2ApiKey` | user2 의 API_KEY |

3. 요청 만들기
   - `POST {{baseURL}}/api/v1/posts`
   - **Params** 탭: `apiKey` = `{{user1ApiKey}}` (URL 에 `?apiKey=...` 가 자동으로 붙음)
   - **Body** → raw → JSON: `{ "title": "제목", "content": "내용" }`
4. **Send** → `201`, `authorName: "유저1"`
5. `{{user2ApiKey}}` 로 바꿔 보내면 `authorName: "유저2"` — **같은 API, 다른 신분증 → 다른 작성자**

**Tests** 탭에 붙여 두면 매번 눈으로 확인하지 않아도 됩니다.

```js
// 응답 상태코드와 RsData 양식을 자동으로 검증한다.
pm.test("201 Created", () => pm.response.to.have.status(201));
pm.test("resultCode 201-1", () => pm.expect(pm.response.json().resultCode).to.eql("201-1"));
pm.test("작성자 = apiKey 주인", () => pm.expect(pm.response.json().data.authorName).to.eql("유저1"));
```

> 컬렉션의 "작성 - without title" 같은 **body 오류 테스트에도 apiKey 를 넣어야** 합니다.
> 빠지면 body 오류보다 apiKey 누락(400 `apiKey-NotBlank-...`)이 먼저 걸립니다.

### 5. curl 로 실패 케이스 확인

```bash
# apiKey 누락 → 400
curl -s -X POST 'http://localhost:8080/api/v1/posts' \
  -H 'Content-Type: application/json' -d '{"title":"제목","content":"내용"}'
# {"resultCode":"400-1","msg":"apiKey-NotBlank-must not be blank","data":null}

# 너무 짧은 apiKey → 400 (DB 조회 전에 @Size 에서 걸러짐)
curl -s -X POST 'http://localhost:8080/api/v1/posts?apiKey=abc' \
  -H 'Content-Type: application/json' -d '{"title":"제목","content":"내용"}'
# {"resultCode":"400-1","msg":"apiKey-Size-size must be between 30 and 50","data":null}

# 형식은 맞지만 없는 apiKey → 401
curl -s -X POST 'http://localhost:8080/api/v1/posts?apiKey=00000000-0000-0000-0000-000000000000' \
  -H 'Content-Type: application/json' -d '{"title":"제목","content":"내용"}'
# {"resultCode":"401-1","msg":"존재하지 않는 apiKey 입니다.","data":null}
```

| 상황 | HTTP | resultCode | 어디서 걸리나 |
|---|---|---|---|
| 성공 | 201 | `201-1` | 컨트롤러 반환 → `ResponseAspect` |
| apiKey 누락 | 400 | `400-1` | `@NotBlank` → `ConstraintViolationException` |
| apiKey 길이 오류 | 400 | `400-1` | `@Size` → `ConstraintViolationException` |
| 없는 apiKey | 401 | `401-1` | `ServiceException` → `GlobalExceptionHandler` |
| title 누락 | 400 | `400-1` | `@Valid` body → `MethodArgumentNotValidException` |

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

| 태그 | 내용 | 강의 | 강사 태그 | 이슈 |
|---|---|---|---|---|
| [`001`](https://github.com/zoek1211/auth/tree/001) | 스펙과 구현 계획 문서 | - | - | - |
| [`002`](https://github.com/zoek1211/auth/tree/002) | 068 기반 코드 가져오기 (Spring Boot 4.2.0 유지) | 1~2강 | [`002`](https://github.com/jhs512/p-14181-2/tree/002) | [#1](https://github.com/zoek1211/auth/issues/1) |
| [`003`](https://github.com/zoek1211/auth/tree/003) | Member 엔티티 + 샘플 회원 5명 | 4강 | [`004`](https://github.com/jhs512/p-14181-2/tree/004) | [#2](https://github.com/zoek1211/auth/issues/2) |
| [`004`](https://github.com/zoek1211/auth/tree/004) | 글·댓글 작성자 연관관계 + DTO(authorId/authorName/postId) | 5~8강 | [`005`](https://github.com/jhs512/p-14181-2/tree/005), [`006`](https://github.com/jhs512/p-14181-2/tree/006), [`006-2`](https://github.com/jhs512/p-14181-2/tree/006-2), [`007`](https://github.com/jhs512/p-14181-2/tree/007) | [#3](https://github.com/zoek1211/auth/issues/3) |
| [`005`](https://github.com/zoek1211/auth/tree/005) | 글 작성 시 username 파라미터로 작성자 식별 | 9강 | [`009`](https://github.com/jhs512/p-14181-2/tree/009), [`009-2`](https://github.com/jhs512/p-14181-2/tree/009-2) | [#4](https://github.com/zoek1211/auth/issues/4) |
| [`006`](https://github.com/zoek1211/auth/tree/006) | password 검증으로 사칭 방지 | 10강 | [`010`](https://github.com/jhs512/p-14181-2/tree/010) | [#5](https://github.com/zoek1211/auth/issues/5) |
| [`007`](https://github.com/zoek1211/auth/tree/007) | ServiceException 으로 인증 실패 응답 통일 (401) | 11~12강 | [`011`](https://github.com/jhs512/p-14181-2/tree/011), [`011-2`](https://github.com/jhs512/p-14181-2/tree/011-2), [`011-3`](https://github.com/jhs512/p-14181-2/tree/011-3) | [#6](https://github.com/zoek1211/auth/issues/6) |
| [`008`](https://github.com/zoek1211/auth/tree/008) | apiKey 인증으로 전환 | 14~15강 (13·16·17강) | [`014`](https://github.com/jhs512/p-14181-2/tree/014), [`015`](https://github.com/jhs512/p-14181-2/tree/015) | [#7](https://github.com/zoek1211/auth/issues/7) |
| [`009`](https://github.com/zoek1211/auth/tree/009) | 정리: 강의 코드와 다른 점, 계획 체크 | - | - | - |
| [`010`](https://github.com/zoek1211/auth/tree/010) | README 코드 설명 · 스니펫 · 스크린샷 | - | - | - |
| [`011`](https://github.com/zoek1211/auth/tree/011) | 작업지침(CLAUDE.md), V2 스펙(18~24강), 구현 계획 | - | - | - |
| [`012`](https://github.com/zoek1211/auth/tree/012) | 회원가입 API + MemberDto | 18강 | [`018`](https://github.com/jhs512/p-14181-2/tree/018), [`018-2`](https://github.com/jhs512/p-14181-2/tree/018-2) | [#8](https://github.com/zoek1211/auth/issues/8) |
| [`013`](https://github.com/zoek1211/auth/tree/013) | username 중복 체크를 서비스로 이동 (리팩토링) | 19강 | [`019`](https://github.com/jhs512/p-14181-2/tree/019) | [#9](https://github.com/zoek1211/auth/issues/9) |
| [`014`](https://github.com/zoek1211/auth/tree/014) | 로그인 API, 성공 시 apiKey 반환 | 20강 | [`020`](https://github.com/jhs512/p-14181-2/tree/020), [`020-2`](https://github.com/jhs512/p-14181-2/tree/020-2) | [#10](https://github.com/zoek1211/auth/issues/10) |
| [`015`](https://github.com/zoek1211/auth/tree/015) | Postman 컬렉션: 콜렉션 변수 apiKey, 로그인 시 자동 갱신 | 21~22강 | - | [#11](https://github.com/zoek1211/auth/issues/11) |
| [`016`](https://github.com/zoek1211/auth/tree/016) | apiKey 를 Authorization: Bearer 헤더로 + Postman Bearer Token | 23~24강 | [`023`](https://github.com/jhs512/p-14181-2/tree/023) | [#12](https://github.com/zoek1211/auth/issues/12) |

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

실행 화면은 [직접 실행해 보기](#직접-실행해-보기)에 있습니다.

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
학습 단계의 단순화입니다. 실무에서는 URL 이 서버 로그·브라우저 기록에 남기 때문에 보통 **헤더**(`Authorization`, `X-API-KEY`)나 쿠키로 보냅니다.
이 저장소 범위 밖(쿠키·JWT 는 후속 강의)입니다.

**Q. 회원의 apiKey 가 Postman 에 적어둔 것과 다르게 바뀌었어요.**
`db_dev.mv.db` 를 지웠거나, 다른 폴더에서 실행해 다른 DB 파일을 쓰고 있는 경우입니다. [H2 콘솔](#2-회원의-apikey-확인-h2-콘솔)에서 다시 확인하세요.
