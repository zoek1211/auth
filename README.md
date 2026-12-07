# auth — 스프링부트 인증/인가 학습 저장소

[slog 14181 「스프링부트, 인증, 인가」](https://www.slog.gg/p/14181) 1부(API KEY) **1~17강**을 반영한 저장소입니다.
기반 코드는 [jhs512/p-14172-2 `068`](https://github.com/jhs512/p-14172-2/tree/068),
비교 기준은 강사 저장소 [jhs512/p-14181-2](https://github.com/jhs512/p-14181-2) 입니다.

인증 수단이 **username → username+password → apiKey** 로 진화하는 과정을 커밋 하나하나로 남겼습니다.

## 목차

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

**최소공개원칙** — 4번 댓글 응답

```json
{ "id": 4, "createDate": "...", "modifyDate": "...",
  "authorId": 5, "authorName": "유저3", "postId": 2, "content": "댓글 2-1" }
```

엔티티를 통째로 넣으면 `author`(→ password 등) · `post`(→ 글 작성자 → ...)까지 줄줄이 노출되고,
엔티티가 바뀔 때마다 API 스펙도 바뀝니다.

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

> **남은 문제: 사칭이 가능하다.** user2 가 `?username=user1` 로 보내면 user1 의 글이 됩니다.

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

> **남은 문제 (17강)**: apiKey 는 username/password 와 달리 사람이 외워서 쓰기 어렵습니다.
> 후속 강의에서 username/password 로 **로그인**하면 apiKey 를 받는 구조로 개선합니다.

**확인**
- `./gradlew test` — 25개 통과
- 실제 서버(`bootRun`) + curl 로 400·401 응답 확인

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

