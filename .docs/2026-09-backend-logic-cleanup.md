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
| #33 | `feature/analysis-gaps` | 분석 기능 보완 (스캔 분석 API 등) | 머지 |
| #34 | `feature/user-profile-api` | 회원정보 API, 바코드 없는 제품 중복 확인 | 머지 |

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

## PR #33 — 분석 기능 보완 (기능정의서대로)

API는 **추가만** 했다(새 엔드포인트 1개, 응답 필드 추가). 기존 필드·URL은 그대로다.

| 기능정의서 | 문제 | 수정 |
|---|---|---|
| §6.1 알레르기 | ALLERGY 규칙이 있는 성분만 봐서, 법정 알레르기 유발 성분 밖의 성분(예: 복숭아)에 보호자가 알레르기를 등록해도 경고가 누락됐다 | 판정 기준을 "제품 성분 ∩ 아이 알레르기(HAS/UNKNOWN)"로 바꿨다. 규칙은 근거 문서를 붙이는 데만 쓴다 |
| §4.3, §6.4 주의 성분 | 보호자가 등록한 주의 성분이 저장만 되고 분석에 안 쓰였다 | `parentCautionFindings` 필드를 추가했다. 들어 있으면 종합등급 최소 YELLOW (근거 없는 보호자 판단이라 RED로는 안 올림) |
| §8, §17 원재료 촬영 | OCR로 성분 매칭만 하고 아이 기준 분석을 안 했다 | `GET /api/analysis/scans/{scanId}?childId=` 추가. 매칭 실패 원재료가 있으면 `needsReview=true` |
| §7 분석 근거 | 근거 요약(`description`)이 응답에서 빠져 있었다 | `EvidenceResponse.description` 추가(챗봇 인용은 null) |

구현 메모:
- `AnalysisService`의 원재료 기반 판정(알레르기·연령 규칙·주의 규칙·보호자 주의)을 `evaluateIngredients`로 묶어 제품 분석과 스캔 분석이 함께 쓴다. 스캔은 기존 `RawIngredientScanService.getScan`(소유권 확인 포함)을 그대로 재사용해 ocr 도메인에 새 API를 만들지 않았다.
- **AI 설명·챗봇 캐시 키 호환**: `AnalysisHasher`에 보호자 주의 성분을 넣되, 비어 있으면 세그먼트를 붙이지 않는다. 그래서 해당 없는 분석 결과는 예전과 같은 해시가 나와 기존 캐시가 그대로 유효하다(기존 정규화 문자열을 고정한 테스트로 검증).
- 알레르기 판정 기준이 넓어지고 주의 성분이 반영되면서, **같은 제품이라도 종합등급이 예전보다 높게(YELLOW/RED) 나올 수 있다.** 기능정의서가 요구한 동작이다.

코드리뷰 반영:
- **원재료가 하나도 분리되지 않은 스캔이 "GREEN, 확인 필요 없음"으로 나왔다**(높은 심각도). 흐릿한 사진처럼 OCR이
  아무것도 못 읽으면 판정할 원재료도, 매칭 실패 원재료도 없어서 안전해 보였다. 항목이 없으면 `needsReview=true`로 바꿨다.
- **스캔 항목 순서가 라벨 순서와 달라질 수 있었다.** 항목 조회에 정렬이 없어 PostgreSQL이 순서를 보장하지 않았다.
  `display_order`로 정렬해 조회한다(스캔 조회 API `GET /api/ocr/scans/{id}`도 함께 바로잡힘).

프론트(`../mieum-on-web`) 후속 작업 — 서버는 필드를 추가하기만 해서 기존 화면은 깨지지 않는다. **→ 모두 반영 완료(아래 "프론트 반영" 절)**:
- 스캔 분석 화면: `GET /api/analysis/scans/{scanId}?childId=` 연동, `unmatchedTexts`를 "확인 필요"로 노출
- `AnalysisResponse` 타입에 `parentCautionFindings` 추가(보호자 지정 주의 성분 표시)와 기존에 누락된 `nutritionFindings` 표시
- `EvidenceResponse` 타입에 `description` 추가(근거 보기)
- `AiExplanationResponse.id`는 캐시 저장에 실패한 드문 경우 null일 수 있다(PR #32) — 현재 화면은 `explanationText`만 써서 영향 없음

## PR #34 — 회원정보 API + 바코드 없는 제품 중복 확인 (기능정의서대로)

| 기능정의서/기획서 | 문제 | 수정 |
|---|---|---|
| §3.3 회원 관리 | 탈퇴 API만 있고 내 정보 조회·수정이 없었다 | `GET /api/users/me`, `PATCH /api/users/me`(닉네임), `PATCH /api/users/me/password` 추가 |
| 기획서 §11.1 이슈#7 | "바코드 없는 제품은 (name, manufacturer)로 식별"으로 결정돼 있었는데 코드에 확인이 없었다 | `ProductService.create`/`update`에서 바코드 없으면 (name, manufacturer) 중복 시 409 |

결정 사항:
- **현재 비밀번호 불일치는 400(U007)** 이다. 웹 클라이언트가 401을 받으면 세션 만료로 보고 강제 로그아웃시키기
  때문이다(`mieum-on-web/src/lib/api.ts`). 소셜 전용 계정의 비밀번호 변경은 400(U008).
- **비밀번호 변경 시** 해당 사용자의 refresh 토큰을 전부 폐기해 다른 기기 세션을 끊고, 요청한 기기에는 새 토큰을 발급해 돌려준다.
- 탈퇴한 계정은 남아 있는 access 토큰으로 `/api/users/me*`를 쓸 수 없다(403).
- 제품 중복 확인은 DB 유니크 제약 없이 애플리케이션에서만 한다 — 기존 데이터에 중복이 있으면 마이그레이션이 실패하고,
  같은 제조사의 다른 맛·용량이 실제로 같은 이름을 쓸 수 있다. 바코드가 있는 제품은 바코드로만 식별한다.

코드리뷰 반영(모두 제품 중복 확인):
- 중복 비교에 바코드 있는 제품까지 섞여, 바코드 있는 제품과 이름·제조사가 같은 "바코드 없는" 제품(소분·재포장 등)을 등록할
  수 없었다 → 바코드 없는 제품끼리만 비교(`...AndBarcodeIsNull`).
- `update`가 매번 중복을 확인해, 이미 중복으로 들어와 있는 옛 데이터는 카테고리 하나 고치는 것도 409였다 → 이름·제조사가
  바뀌거나 바코드를 지울 때만 확인.
- 빈 문자열 바코드(`""`)가 실제 바코드로 저장돼 중복 확인을 건너뛰었다 → 빈 문자열은 null로 정규화.

테스트 조정: 기존 `ProductServiceTest.바코드가_없으면_중복_검사를_하지_않는다`는 기획서 결정과 반대인 옛 동작을 기록한 테스트였다.
원래 보던 것("바코드 중복 조회는 하지 않는다")은 유지하고, 기획서대로 (name, manufacturer) 확인을 추가했다. `AnalysisControllerTest`의
"서로 다른 두 제품 비교"는 이름·제조사가 똑같은 제품 두 개를 만들고 있어, 이름을 다르게 바꿨다(검증 내용은 그대로).

프론트 후속 작업 **→ 모두 반영 완료(아래 "프론트 반영" 절)**:
- 웹 마이페이지: 내 정보·닉네임 변경·비밀번호 변경 UI(`hasPassword`가 false면 비밀번호 메뉴 숨김), 비밀번호 변경 응답의 새 토큰으로 교체
- 앱(`mieum-on-app`): `signOut`이 로컬 토큰만 지우고 `POST /api/auth/logout`을 호출하지 않는다. `src/lib/session.tsx`
  주석의 "서버에 로그아웃 API가 없다"는 사실과 다르다. `POST /api/auth/reissue`도 쓰지 않아 access 토큰이 만료되면 매번 재로그인한다.

## 프론트 반영 (2026-09-28)

서버 변경을 앱·웹에 반영했다. 프론트 저장소에는 커밋하지 않은 작업이 있어서, 그 폴더에서 브랜치를 바꾸지 않고
`origin/dev` 기준 git worktree에서 작업했다.

| 저장소 | PR | 내용 |
|---|---|---|
| app | #2 | 로그아웃 시 서버 refresh 토큰 폐기, 401(`AUTH_EXPIRED`) 시 재발급. 동시 재발급은 한 번만 하고, 5xx·네트워크 오류로는 로그아웃하지 않으며, 재발급 중 로그아웃하면 결과를 버린다 |
| web | #2 | 401을 받으면 네이티브가 재발급한 토큰으로 자동 재시도(최대 2회, 10초 타임아웃) |
| app·web | #3 | `TOKEN_REFRESH_FAILED` — 재발급 실패를 알려 웹이 타임아웃까지 기다리지 않게 한다 |
| app | #4 | `SESSION_UPDATED` — 웹이 받은 새 토큰 쌍(비밀번호 변경)을 저장한다. 같은 origin에서 온 메시지만 받고, 새 세션을 채택하는 중에 진행되던 재발급은 새 토큰을 돌려준다 |
| web | #4 | 작업자의 로컬 디자인 개편(온보딩, 비교함, 근거 바텀시트, 등급 토큰)을 **내용 그대로** 커밋 |
| web | #5 | 디자인 개편 코드리뷰 지적 11건 수정. 가장 중요한 건 연령 규칙 미반영 문제다: 종합등급은 RED인데 이유가 안 보였다 |
| web | #6 | 백엔드 변경 반영: 스캔 분석, 보호자 주의·영양 판정 행, 근거 요약, `PER_TOTAL`, 회원정보·비밀번호 변경·탈퇴, 카테고리 탐색 |
| app | #5 | 작업자의 로컬 로그인·회원가입 디자인 개편을 **내용 그대로** 커밋. `.env`가 gitignore 대상이 아니어서 제외하고 `.gitignore`에 추가 |
| app | #6 | #5 리뷰 반영: 웹 빌드에서 Noto Sans KR이 적용되지 않던 문제와 웹의 합성 굵기 문제를 고치고, 회원가입 입력 제약을 서버와 맞춤 |
| server | #36 | `AnalysisResponse.evaluatedNutrients` 추가(웹 #6 리뷰에서 발견). 이 필드가 없을 때는 `nutritionFindings`가 비어 있으면 "기준 이하"인지 "평가 못 함"(값 없음·분모 불일치·열량 0·월령에 맞는 기준 없음)인지 알 수 없어서, 웹이 평가하지 못한 제품을 "기준 이하"로 표시했다 |

- 브릿지 계약(앱 `native-message.ts` ↔ 웹 `types/bridge.ts`)과 프론트 작업 수칙은 루트 `CLAUDE.md`에 정리했다.
- `.docs/mieum_on_기획서_v1.md` 182행은 프론트를 "Next.js (별도 저장소 ../mieum-on-app)"라고 적고 있지만, 실제 Next.js
  저장소는 `mieum-on-web`이다. 기획서는 기준 문서라 고치지 않았다.
- 검증은 `tsc`·`eslint`·`next build`까지만 했다. 실제 서버와 기기로 화면을 확인하지는 않았다.
- 프론트 두 저장소의 로컬 checkout은 모두 `dev`로 옮겼다. 옮기기 전의 로컬 작업은 `dev`에 반영된 스냅샷과 같은지 파일
  단위로 확인한 뒤, 각 저장소의 `git stash`(`stash@{0}`, "backup: …")에 백업해 뒀다.
- 앱 `app.json`에 `android.permission.RECORD_AUDIO`(사진 촬영만 하는 앱에는 불필요)가 들어 있고, 번들 식별자가
  `com.anonymous.mieumonapp`이다. 둘 다 스토어 배포 전에 정리해야 한다.
- 배포 순서: 웹 #6은 서버 #36의 `evaluatedNutrients`를 쓴다. 이 필드가 없는 옛 서버 응답이면 "평가 못 함"으로
  처리해 안전한 쪽으로 동작하지만, 서버를 먼저 배포해야 "기준 이하"가 정상적으로 표시된다.

## 이번 작업에서 다루지 않은 항목 (정책 결정 또는 API 계약 변경 필요)

- 탈퇴 시 이메일/닉네임 비식별화, 키워드 검색 푸드QR 폴백, 외부 연동 실패 502/503 구분, 목록 API 페이징:
  2026-10-09에 정책을 정했다 → 기획서 v1 §11.1 이슈#13~16.
- Gemini API 키를 쿼리스트링 대신 헤더로 보내는 것.
- `NotConfigured*` 클라이언트 중복 정리: 2026-10-11에 처리했다. 예외 생성을 `BusinessException.notConfigured()`로 모았고, 테스트 6개를 `NotConfiguredClientsTest` 하나로 합쳤다.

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
