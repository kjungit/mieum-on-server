# domain/child

아이 프로필 도메인. ERD v1 1장의 `CHILDREN`, `CHILD_ALLERGIES`, 2장의 `CHILD_CAUTION_INGREDIENTS`를 다룬다.

## 테이블

- **CHILDREN**: `id`, `user_id`(FK), `name`, `birth_date`, `created_at`, `updated_at`
- **CHILD_ALLERGIES**: `id`, `child_id`(FK), `ingredient_id`(FK, `domain/ingredient` 소유), `status`(HAS/NONE/UNKNOWN), `updated_at`
- **CHILD_CAUTION_INGREDIENTS**: `id`, `child_id`(FK), `ingredient_id`(FK), `created_at` — P1~P2, MVP 구현 우선순위 낮음

## 결정된 사항

- **성별(gender) 필드 없음** (`mieum_on_기획서_v1.md` §11.1 이슈#8) — MVP 분석 로직에서 사용하지 않으므로 `CHILDREN` 엔티티에 넣지 않는다. 개인화 확장(Phase 4) 논의 없이 임의로 추가하지 않는다.
- **월령은 저장하지 않는다** (기능정의서 v2 4.1) — `birth_date`만 저장하고, 월령은 요청 시점마다 계산한다. `age_month` 같은 컬럼을 만들지 않는다. 계산 로직은 Service(또는 도메인 유틸)에 둔다.
- **알레르기는 3단계** — `CHILD_ALLERGIES.status`를 `boolean`으로 단순화하지 않는다. `HAS`/`NONE`/`UNKNOWN` 구분이 분석 결과(6장 분석 엔진)에 그대로 쓰인다.

## 컨벤션

- `CHILDREN.user_id` FK의 삭제 정책은 `domain/user`의 탈퇴 정책(소프트 삭제 + 1년 후 파기)을 따른다. `ON DELETE CASCADE`로 즉시 물리 삭제되게 걸지 않는다.
- 알레르기 등록/수정 API는 회원가입만큼은 아니지만 분석 결과에 직접 영향을 주는 핵심 로직이다 — Service 테스트에 `UNKNOWN` 상태가 분석 결과에 미치는 영향까지 포함해 작성한다.
