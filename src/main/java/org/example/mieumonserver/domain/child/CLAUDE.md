# domain/child

아이 프로필 도메인. ERD v1 1장의 `CHILDREN`, `CHILD_ALLERGIES`, 2장의 `CHILD_CAUTION_INGREDIENTS`를 다룬다.

## 테이블

- **CHILDREN**: `id`, `user_id`(FK), `name`, `birth_date`, `gender`(nullable, `MALE`/`FEMALE`, 선택 입력), `created_at`, `updated_at`
- **CHILD_ALLERGIES**: `id`, `child_id`(FK), `ingredient_id`(FK, `domain/ingredient` 소유), `status`(HAS/NONE/UNKNOWN), `updated_at`
- **CHILD_CAUTION_INGREDIENTS**: `id`, `child_id`(FK), `ingredient_id`(FK), `created_at` — 등록/조회/삭제 API 구현됨(`ChildController`). 분석에 반영된다 — 제품/스캔에 들어 있으면 `parentCautionFindings` + 종합등급 최소 YELLOW(`domain/analysis/CLAUDE.md`)

## 결정된 사항

- **성별(gender) 필드 포함(선택 입력)** (`.docs/mieum_on_기획서_v1.md` §11.1 이슈#8, 결정 변경) — 최초에는 MVP 분석 로직에서 쓰지 않는다는 이유로 제외했으나 결정을 뒤집어 다시 포함했다. 분석 로직에는 여전히 사용하지 않으며 nullable로 데이터만 수집한다. 개인화 확장(Phase 4)에서 실제 활용 여부는 별도 논의 필요.
- **월령은 저장하지 않는다** (기능정의서 v2 4.1) — `birth_date`만 저장하고, 월령은 요청 시점마다 계산한다. `age_month` 같은 컬럼을 만들지 않는다. 계산 로직은 Service(또는 도메인 유틸)에 둔다.
- **알레르기는 3단계** — `CHILD_ALLERGIES.status`를 `boolean`으로 단순화하지 않는다. `HAS`/`NONE`/`UNKNOWN` 구분이 분석 결과(6장 분석 엔진)에 그대로 쓰인다.

## 컨벤션

- **아이 삭제(`ChildService.delete`)**: 아이를 참조하는 행을 FK 순서대로 먼저 지운다 — 스캔 항목 → 스캔(`raw_ingredient_scans.child_id`) → 섭취기록 → 챗봇 답변 캐시 → 알레르기/주의성분 → 아이. 스캔 이미지 파일은 트랜잭션 **커밋 후** 지운다(`batch`의 파기 원칙과 동일). ocr/activity/chat의 Service가 아니라 Repository를 직접 쓰는 이유는 `RawIngredientScanService → ChildService` 순환 의존을 피하기 위해서다.
- `CHILDREN.user_id` FK의 삭제 정책은 `domain/user`의 탈퇴 정책(소프트 삭제 + 1년 후 파기)을 따른다. `ON DELETE CASCADE`로 즉시 물리 삭제되게 걸지 않는다.
- 알레르기 등록/수정 API는 회원가입만큼은 아니지만 분석 결과에 직접 영향을 주는 핵심 로직이다 — Service 테스트에 `UNKNOWN` 상태가 분석 결과에 미치는 영향까지 포함해 작성한다.
