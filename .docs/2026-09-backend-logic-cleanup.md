# 2026-09 백엔드 로직 정리

2026-09-27 세션에서 시작한 "정리 안 된 백엔드 로직 정리" 작업 기록이다. 직전 작업 기록은
`2026-09-pr-stack-review-and-merge.md`(PR 스택 #19~#30 리뷰·병합)이다.

## 배경과 원칙

PR 스택을 모두 `dev`에 병합한 뒤 코드 전체를 점검하니 정리가 안 된 부분이 세 종류로 나왔다.

1. 실제 버그와 코드와 어긋난 문서
2. 흩어진 로직 — 중복 코드, N+1 쿼리, 트랜잭션 안의 외부 호출, 캐시 저장 레이스
3. 기능정의서에는 있는데 반쯤만 구현된 기능 — OCR 스캔 미분석, 부모 지정 주의 성분 미반영,
   ALLERGY 규칙 없는 성분의 알레르기 누락, 회원정보 조회/수정 API 부재

정한 원칙:

- **기능정의서·기획서는 기준 문서라 바꾸지 않고, 코드를 그에 맞춘다.** CLAUDE.md와 ERD는 현재
  상태를 기록하는 문서라 코드에 맞춰 고친다.
- 기존 API의 URL·Method·필드는 바꾸지 않고 **추가만** 한다.
- PR 4개로 나누고, 각 PR은 앞 PR이 머지된 뒤 최신 `dev`에서 새로 딴다 — 지난번처럼 스택형 브랜치가
  서로 충돌하는 일을 피하기 위해서다.
- 각 PR은 `/code-review` → 지적 사항 반영 → CI(PostgreSQL) 통과 → 머지 순서로 처리한다.
- 트랜잭션이 얽힌 버그는 **로컬 PostgreSQL에서 수정 전 실패를 재현한 뒤** 고친다. 테스트 기본 DB인
  H2와 클래스 레벨 `@Transactional` 테스트가 여러 버그를 가리고 있었다.

| PR | 브랜치 | 내용 | 상태 |
|---|---|---|---|
| #31 | `fix/child-delete-and-oauth-tx` | 버그 2건 + 문서/ERD 동기화 | 머지 |
| #32 | `refactor/backend-logic-cleanup` | 로직 구조 정리 (API 변화 없음) + 잠복 버그 2건 | 머지 |
| — | `feature/analysis-gaps` | 분석 기능 보완 (스캔 분석 API 등) | 예정 |
| — | `feature/user-profile-api` | 회원정보 API, 바코드 없는 제품 중복 확인 | 예정 |

## PR #31 — 버그 수정 + 문서 동기화

### OAuth 교환코드 → 토큰 발급 실패
`OAuthLoginService.exchangeCode()`가 클래스 레벨 `readOnly` 트랜잭션에서 실행되고,
`AuthService.issueTokens()`가 기본 전파(REQUIRED)로 거기에 합류해 PostgreSQL이 refresh 토큰
INSERT를 거부했다(`cannot execute INSERT in a read-only transaction`). `issueTokens()`의
`@Transactional`은 호출자에게 트랜잭션이 없을 때만 효과가 있다. `exchangeCode()`에
`@Transactional`을 붙여 해결했다.

### 스캔/섭취기록이 있는 아이 삭제 시 500
`raw_ingredient_scans.child_id`, `intake_records.child_id` FK 때문에 삭제가 실패했다. 스캔 항목 →
스캔 → 섭취기록 → 챗봇 캐시 → 알레르기/주의성분 → 아이 순서로 지우고, 스캔 이미지는 커밋 후
지운다. FK가 없어 남던 `chat_answer_cache` 개인화 답변도 아이 삭제·탈퇴 파기 때 지운다.

### 문서
오래된 CLAUDE.md 설명(재색인 권한 없음, 소셜 로그인 미구현 등)을 정정하고, ERD를 마이그레이션
V9~V14 기준으로 동기화했다(`role`, nullable `password`, `PER_TOTAL`, 유니크 제약, `refresh_tokens`·
`knowledge_chunks`·`chat_answer_cache`).

## PR #32 — 로직 구조 정리

계획한 정리 6건을 하다가, 같은 패턴의 **잠복 버그 2건**을 PostgreSQL에서 재현하고 함께 고쳤다.

### 계획한 정리
| # | 내용 | 핵심 변경 |
|---|---|---|
| S1 | 성분 ID→이름 맵 중복 5곳 | `IngredientService.getNamesByIds`/`getSummary` 추가. child·product·ocr 서비스가 `IngredientRepository`를 직접 주입하지 않게 됨 |
| S2 | SHA-256 hex 헬퍼 3벌 | `global/common/Sha256`로 통합. 기존 캐시 키·토큰 해시와 호환(테스트 벡터로 고정) |
| S3 | 스캔 목록 N+1 | `RawIngredientScanItemRepository.countByScans` 집계 쿼리 1회 |
| S4 | compare/alternatives 쿼리 폭증 | `AnalysisService`가 아이 컨텍스트(프로필·알레르기·영양 임계치)를 요청당 한 번만 읽음 |
| S5 | AI 설명 캐시 레이스 + LLM 호출 중 커넥션 점유 | `explain`을 `NOT_SUPPORTED`로, 저장은 `AiExplanationCacheWriter`. 경쟁에서 지면 먼저 저장된 설명을 반환 |
| S6 | OCR·업로드가 트랜잭션 안 | OCR → 업로드는 트랜잭션 밖, 저장만 `RawIngredientScanWriter`. 저장 실패 시 업로드 파일 삭제 |

### 새로 발견한 잠복 버그: "트랜잭션 안에서 잡은 유니크 위반"
S5에서 `ChatAnswerCacheWriter` 패턴을 그대로 가져오려다, 그 패턴이 목 기반 테스트로만 검증돼 있다는
걸 알게 됐다. 실제 DB로 확인해 보니:

- `REQUIRES_NEW` 트랜잭션 안에서 `save()`가 유니크 위반을 내면, `save()`의 트랜잭션 인터셉터가 참여 중인
  트랜잭션을 **rollback-only**로 표시한다.
- 예외를 `catch`로 삼켜도 메서드가 끝나며 커밋할 때 `UnexpectedRollbackException`이 새어 나온다.
- 결과: "동시 요청이면 조용히 무시한다"고 문서화된 코드가 실제로는 500을 낸다.

같은 패턴이 두 곳에 있었다.

| 위치 | 증상 | 수정 |
|---|---|---|
| `ChatAnswerCacheWriter` | 같은 질문 동시 요청 시 챗봇 500 | `NOT_SUPPORTED`로 바꿔 `save()`가 자기 트랜잭션을 열고 스스로 롤백하게 함 |
| `FoodQrImportService.importByBarcode` | 같은 바코드 동시 임포트 시 제품 검색 500("빈 리스트로 폴백" 계약 위반) | 외부 API 호출은 트랜잭션 밖, 저장은 `FoodQrProductWriter`, 예외는 트랜잭션 밖에서 잡음 |

둘 다 PostgreSQL에서 수정 전 실패(`UnexpectedRollbackException`)를 재현하는 통합 테스트를 먼저 쓰고
고쳤다(`ChatAnswerCacheWriterIntegrationTest`, `FoodQrImportConcurrencyTest`). 이 규칙은
`global/CLAUDE.md`에 프로젝트 전역 규칙으로 남겼다.

### 테스트 격리 변경
`NOT_SUPPORTED` 서비스는 테스트 트랜잭션을 일시 중단하고 새 트랜잭션으로 읽기 때문에, 테스트 안에서
만든(커밋 안 된) 픽스처를 볼 수 없다. `AiExplanationControllerTest`, `RawIngredientScanControllerTest`를
클래스 레벨 `@Transactional` 없이 바꾸고 `@AfterEach`에서 만든 데이터를 직접 지우게 했다. 기존
테스트의 assertion은 하나도 느슨하게 바꾸지 않았다.
(예: `AnalysisServiceTest`의 "영양정보 없는 제품은 임계치를 조회하지 않는다"를 지키려고 임계치를 지연 로딩으로 구현했다.)

### 코드리뷰 반영
- **`NOT_SUPPORTED`는 커넥션을 반납하지 않는다**: `FoodQrImportService`를 `NOT_SUPPORTED`로 바꿨지만, 호출자
  `ProductService.list`가 클래스 레벨 readOnly 트랜잭션을 열고 있어 푸드QR HTTP 호출 내내 커넥션을 붙잡고
  저장용 커넥션을 하나 더 요구했다(동시 임포트가 풀 크기만큼 몰리면 교착). `list`도 `NOT_SUPPORTED`로
  바꿨다 — 응답 변환은 지연 로딩 없는 기본 컬럼만 써서 트랜잭션이 필요 없다. 이에 따라
  `ProductControllerTest`도 비트랜잭션 테스트로 바꿨다.
- **AI 설명 저장 실패 시 `NoSuchElementException`**: writer는 모든 무결성 위반을 삼키는데, 호출자는 유니크
  위반만 가정하고 재조회 결과에 `orElseThrow()`를 걸었다. LLM 호출 중 제품이 삭제되는 식의 FK 위반이면
  500이 났다. 저장된 행이 없으면 방금 만든 설명을 캐시 없이(`id=null`) 돌려준다 — 웹은
  `explanationText`만 쓴다.

### 검증
- `./gradlew build` — H2 통과, 로컬 PostgreSQL 16에서 전체 348개 통과

## 반복해서 배운 것

- **H2와 클래스 레벨 `@Transactional` 테스트는 트랜잭션 버그를 가린다.** readOnly 트랜잭션의 INSERT,
  rollback-only 커밋, afterCommit 콜백, 커밋 안 된 데이터 가시성 — 전부 PostgreSQL + 비트랜잭션
  테스트에서만 드러났다. 트랜잭션 경계를 건드리는 변경은 로컬 PostgreSQL 컨테이너로 먼저 재현한다:

  ```bash
  docker run -d --rm --name mieumon-verify-pg -e POSTGRES_DB=mieumon -e POSTGRES_USER=mieumon \
    -e POSTGRES_PASSWORD=mieumon -p 55499:5432 postgres:16
  SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:55499/mieumon SPRING_DATASOURCE_USERNAME=mieumon \
    SPRING_DATASOURCE_PASSWORD=mieumon SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver \
    ./gradlew test --tests "..."
  ```
- **목 기반 테스트는 "예외를 삼킨다"는 것만 증명한다.** 트랜잭션 경계 밖으로 무엇이 새어 나오는지는
  실제 DB 통합 테스트로만 확인할 수 있다.
