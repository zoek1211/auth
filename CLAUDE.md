# 작업지침 — auth (slog 14181 「스프링부트, 인증, 인가」 학습 저장소)

이 저장소는 강의를 **구간 단위**(예: 1~17강, 18~34강, 35~52강)로 이어서 반영한다.
새 구간을 시작할 때는 아래 흐름을 **순서대로** 따른다.

## 참고 자료

- 강의 노트: https://www.slog.gg/p/14181 — 페이지가 JS 렌더링이라 원문은 `https://www.slog.gg/p/14181/raw` 를 curl 로 받는다.
- 강사 저장소: https://github.com/jhs512/p-14181-2 — 강의 번호 = 태그(`018`, `018-2`, ...).
  - **이름·패키지·API 계약(URL, 파라미터, 헤더)·resultCode·msg·DTO 필드는 강사 코드에 맞춘다.** (다음 구간을 그대로 따라가기 위해)
  - **구현은 직접 작성한다.** 줄 단위 복사 금지. 강의와 다르게 한 부분은 README "정리" 섹션에 표로 남긴다.
- 기반 코드: https://github.com/jhs512/p-14172-2 tag `068` (1구간에서 반입 완료)

## 흐름 (구간마다 반복)

1. **스펙** — `SPEC-V<n>.md` (1구간은 `SPEC.md`)
   - Objective, 최종 API 계약 표(HTTP / resultCode / msg), Commit Plan(강의·강사 태그 매핑), Boundaries,
     Success Criteria, Out of Scope, Open Questions(제안 포함)
2. **계획** — `tasks/plan-v<n>.md` (1구간은 `tasks/plan.md`): 이슈 순서, 체크포인트, 설계 결정, 위험 요소
3. **docs 커밋** — 스펙·계획은 코드와 **따로** 커밋한다.
4. **이슈** — Commit Plan 한 줄 = GitHub 이슈 하나. 제목 `[k/N] ...`, 본문에 강의·강사 태그·Acceptance criteria·Verification·Dependencies·Scope
5. **빌드** — 이슈 하나 = 커밋 하나. 아래 커밋 규칙, 코드 주석 규칙, README 규칙을 지킨다.
6. **정리 docs 커밋** — 강사 코드와 다른 점 표, 계획 체크박스, README 개요/스크린샷 갱신
7. **push** — 사용자가 요청할 때만. `git push origin main` + 새 태그 push

## 커밋 · 태그 규칙

- 메시지 첫 줄: `NNN 제목` — NNN 은 전체 일련번호(001, 002, ... 이어서). docs 커밋은 `NNN docs: ...`
- 본문: **무엇을 왜 바꿨는지 상세히** (파일별 변경점, 남은 문제), 강의 번호, `closes #N`
- 끝에 `Co-Authored-By` 트레일러
- 커밋마다 **같은 번호의 lightweight 태그** (`git tag NNN`) → `git checkout NNN`, `git diff NNN-1 NNN` 으로 단계 이동
- 각 커밋은 `./gradlew test` 통과 상태여야 한다.
- 진화 과정(문제 → 해결)은 강의처럼 단계별 커밋으로 남긴다. "남은 문제"를 테스트로 재현하면 더 좋다.

## 코드 주석 규칙 (공부용)

- 클래스/공개 메서드에 Javadoc: 무엇을 위한 것인지
- 의도가 바로 보이지 않는 줄에 **왜**(설계 선택, 프레임워크 규칙, 함정)를 적는다. 코드를 다시 말하지 않는다.
- 해당 개념이 나온 **강의 번호**를 `(18강)` 처럼 붙인다.
- 코드가 바뀌면 그 코드를 설명하는 주석도 함께 고친다.

## README 규칙

- 목차 유지, 단계 요약표에 행 추가(태그 · 내용 · 강의 · 강사 태그 · 이슈)
- 단계(태그)마다 섹션: 변경분 compare 링크 · 바꾼 점(코드 링크는 `blob/<태그>/...`) · **핵심 코드 스니펫**(주석 포함) ·
  **코드 읽기**(왜 그렇게 했는지) · 남은 문제 · 확인(테스트 수, 실행 확인)
- **스크린샷**: `./gradlew bootRun` 으로 실제 실행 → Swagger UI / H2 콘솔 / Postman 등 화면을 `docs/images/` 에 저장해 README 에 넣는다.
  (agent-browser 로 캡처. 키·비밀번호 등은 로컬 샘플 값임을 명시)
- 마지막에 "자주 헷갈리는 점" Q&A 갱신

## 명령

```bash
./gradlew test      # 전체 테스트 (H2 in-memory, test 프로필)
./gradlew bootRun   # dev 프로필, http://localhost:8080 (Swagger: /swagger-ui/index.html, H2: /h2-console, JDBC URL jdbc:h2:./db_dev)
```

## 하지 말 것

- Spring Boot/의존성 버전 변경 (최신 유지, 바꿔야 하면 먼저 묻기)
- 테스트 삭제 또는 `@Disabled` 로 통과시키기 (계약이 바뀌면 그 시점 계약에 맞게 고친다)
- `db_dev.mv.db` 등 로컬 DB 파일 커밋
- 현재 구간 범위 밖 기능을 미리 구현
