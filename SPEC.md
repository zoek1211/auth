# Spec: API KEY 인증 (slog 14181 1부 1~17강) — V1

## Objective

기반 프로젝트(jhs512/p-14172-2 `068` 태그)의 게시글/댓글 REST API에 **회원(Member)** 개념을 도입하고,
**글 작성 시 `apiKey` 파라미터로 요청자를 인증**하도록 만든다.

인증 수단이 username → username+password → apiKey 로 진화하는 과정(9~15강의 "문제 발생 → 해결" 흐름)을
**의미 단위 커밋**으로 히스토리에 남긴다.

- 사용자: 이 저장소로 slog 14181 강의를 따라가는 학습자(본인). 18강 이후 강의도 이 코드 위에서 이어간다.
- 참고 자료
  - 강의 노트: https://www.slog.gg/p/14181 (raw: `/p/14181/raw`)
  - 기반 코드: https://github.com/jhs512/p-14172-2 tag `068`
  - 강사 코드: https://github.com/jhs512/p-14181-2 tags `002`~`015` — 이름·패키지·API 계약·resultCode·DTO 필드를 맞추는 기준.
    구현은 줄 단위 복사가 아니라 직접 작성하고, 강의와 의미 있게 다른 부분은 완료 시 정리해서 보고한다.

### 최종 API 계약 (V1 완료 시점)

`POST /api/v1/posts?apiKey={apiKey}`

```json
{ "title": "제목", "content": "내용" }
```

| 상황 | HTTP | resultCode | msg |
|---|---|---|---|
| 성공 | 201 | `201-1` | `{id}번 글이 작성되었습니다.` (068 기존 메시지 유지) |
| apiKey 누락/형식 오류 (`@NotBlank @Size(min=30,max=50)`) | 400 | `400-1` | `apiKey-NotBlank-...` 형식 (ConstraintViolation 메시지) |
| 존재하지 않는 apiKey | 401 | `401-1` | `존재하지 않는 apiKey 입니다.` |

응답 바디는 기존 `RsData` 형식(`resultCode`, `msg`, `data`)을 유지하고, HTTP 상태코드는 resultCode 앞자리와 일치한다.

조회 응답 DTO 변경:
- `PostDto`: `authorId`, `authorName` 추가
- `PostCommentDto`: `authorId`, `authorName`, `postId` 추가 (그 외 엔티티 통째 노출 금지 — 최소공개원칙)

## Tech Stack

- Java 25 (toolchain), Spring Boot **4.2.0** (현재 저장소 버전 유지 — 068의 4.1.2로 내리지 않음)
- Gradle Wrapper: 현재 저장소 것 유지 (gradle 9.9.3)
- Spring Data JPA, Validation, WebMVC, H2, springdoc-openapi, Lombok (068 의존성 그대로)

## Commands

```
Build: ./gradlew build
Test:  ./gradlew test
Run:   ./gradlew bootRun        # dev 프로필, http://localhost:8080 , Swagger UI 제공
```

## Project Structure

```
src/main/java/com/back/
  BackApplication.java                    ← 068 것 사용 (AuthApplication 제거)
  domain/member/member/{entity,repository,service}   ← 신규
  domain/post/post/{controller,dto,entity,repository,service}
  domain/post/postComment/{controller,dto,entity}
  global/exception/ServiceException.java  ← 신규
  global/globalExceptionHandler/          ← ConstraintViolation, ServiceException 처리 추가
  global/initData/BaseInitData.java       ← 샘플 회원 5명 + 작성자 지정
  global/rsData/RsData.java
src/test/java/com/back/domain/...          ← MockMvc 통합 테스트
SPEC.md                                    ← 이 문서
```

## Code Style

068 기반 코드 스타일을 따른다: Lombok(`@Getter`, `@NoArgsConstructor`, `@RequiredArgsConstructor`),
요청 바디는 컨트롤러 내부 `record`, 응답은 `RsData`, 연관관계는 `@ManyToOne(fetch = LAZY)`.

```java
@PostMapping
@Transactional
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) String apiKey
) {
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

    Post post = postService.write(actor, reqBody.title(), reqBody.content());
    ...
}
```

- 회원 표시 이름은 `Member#getName()` (= nickname)
- 샘플 회원: `system`, `admin`, `user1`, `user2`, `user3` (비밀번호 `1234`, 닉네임 `시스템/관리자/유저1/유저2/유저3`)
- apiKey는 회원 생성 시 `UUID.randomUUID().toString()` 로 발급, `username`·`apiKey` 는 unique

## Testing Strategy

- JUnit 5 + `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Transactional` (068 방식 유지, H2 in-memory)
- 기존 068 테스트는 모두 계속 통과해야 한다 (DTO 필드 추가분은 기대값에 반영)
- 글 작성 인증 테스트 (강의보다 한 걸음 더: 실패 케이스도 커버)
  - 유효한 apiKey → 201, 작성자 = 해당 회원
  - 존재하지 않는 apiKey → 401 / `401-1`
  - apiKey 누락 → 400 / `400-1`
- 진화 단계별(username / password) 커밋에서도 그 시점의 계약에 맞는 테스트가 통과해야 한다

## Commit Plan (진화 과정, 의미 단위)

| # | 커밋 | 강의 | 강사 태그 |
|---|---|---|---|
| 1 | 068 기반 코드 가져오기 (Boot 4.2.0·Wrapper 유지, AuthApplication → BackApplication) | 1~2강 | `002` |
| 2 | Member 엔티티/리포지터리/서비스 + 샘플 회원 5명 | 4강 | `004` |
| 3 | 글·댓글 작성자 연관관계 + DTO(authorId/authorName/postId) + 테스트 반영 (작성자는 임시로 user1) | 5~8강 | `005`~`007` |
| 4 | 글 작성 시 `username` 파라미터로 작성자 식별 + ConstraintViolationException 응답 처리 | 9강 | `009`, `009-2` |
| 5 | `password` 까지 검증해 사칭 방지 | 10강 | `010` |
| 6 | `ServiceException` 도입, GlobalExceptionHandler 처리, HTTP 상태코드를 resultCode에 맞춤 | 11~12강 | `011`~`011-3` |
| 7 | Member에 `apiKey`(unique) 추가, 글 작성 인증을 apiKey로 전환 + 실패 케이스 테스트 | 14~15강 | `014`, `015` |

3·13·16·17강은 개념 설명(코드 변경 없음).
각 커밋은 `./gradlew test` 통과 상태여야 하며, 커밋 메시지 끝에 해당 강의 번호를 적는다.

## Boundaries

- **Always**
  - 커밋 전 `./gradlew test` 통과 확인
  - 강사 코드의 이름·패키지·API 계약·resultCode·DTO 필드와 호환 유지
  - 한 커밋 = 한 가지 의미
- **Ask first**
  - Spring Boot / 의존성 버전 변경
  - 강의 계약(파라미터 이름, resultCode, 메시지)과 다르게 가야 할 이유가 생겼을 때
  - push, 브랜치 전략 변경
- **Never**
  - 테스트를 지우거나 `@Disabled` 로 통과시키기
  - 로컬 DB 파일(`db_dev.mv.db`) 커밋
  - 18강 이후 범위 기능을 미리 구현

## Success Criteria

1. `./gradlew test` 전체 통과 (Spring Boot 4.2.0)
2. `POST /api/v1/posts?apiKey=<user1 apiKey>` → 201, 응답 `data.authorId`/`data.authorName` 이 user1
3. 존재하지 않는 apiKey → HTTP 401, `resultCode = "401-1"`
4. apiKey 누락 → HTTP 400, `resultCode = "400-1"`
5. 글/댓글 조회 응답에 `authorId`, `authorName`(댓글은 `postId` 포함)이 있고, 엔티티 중첩 노출 없음
6. 앱 기동 시 샘플 회원 5명과 작성자가 지정된 샘플 글 3개·댓글 5개 생성
7. git 히스토리에 위 Commit Plan 의 7개 단계가 순서대로 남아 있음
8. 강의 코드와 다르게 구현한 지점 목록이 완료 보고에 포함됨

## Out of Scope (Deferred)

- 회원가입/로그인 API — 18강 이후
- 댓글 작성의 apiKey 인증 — 강의 15강 시점에도 댓글 작성자는 user1 고정 (후속 강의)
- 글/댓글 수정·삭제 권한 체크(인가) — 후속 강의
- HTTP ONLY 쿠키, JWT, Spring Security — 2~4부
- 비밀번호 암호화 — 후속 강의
- 원격 push — 요청 시 별도 진행

## Open Questions

1. **패키지/애플리케이션 클래스**: 현재 `com.back.AuthApplication` 이 있다. 강의처럼 068의 `BackApplication` 으로 교체하고 `AuthApplicationTests` 를 지울 예정 — 괜찮은가?
2. **`description`**: 강의는 `build.gradle.kts` description 을 저장소 이름으로 맞춘다. `"auth"` 로 유지할 예정.
3. **커밋 방식**: 강의는 068을 `--allow-unrelated-histories` 병합 후 `--squash` 로 한 커밋(`002`)을 만든다. 같은 방식으로 기반 히스토리 없이 단일 커밋으로 가져올 예정.
4. **이슈 단위**: 위 Commit Plan 7개 = GitHub 이슈 7개로 만들 예정.
