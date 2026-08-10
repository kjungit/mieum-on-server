# domain/ingredient

성분/분석 규칙 도메인. ERD v1 1장의 `INGREDIENTS`, `INGREDIENT_ALIASES`, `INGREDIENT_RULES`, `ANALYSIS_EVIDENCES`를 다룬다.

## 테이블

- **INGREDIENTS**: `id`, `name`(UK), `type`(ALLERGEN/ADDITIVE/NUTRIENT 등), `description`, `created_at`
- **INGREDIENT_ALIASES**: `id`, `ingredient_id`(FK), `alias_name` — 예: `MSG` = `L-글루탐산나트륨` = `글루탐산나트륨`
- **INGREDIENT_RULES**: `id`, `ingredient_id`(FK), `rule_type`(ALLERGY/AGE/SODIUM/SUGAR/CAFFEINE/ADDITIVE), `min_age_month`(nullable), `threshold_value`(nullable), `severity`(GREEN/YELLOW/RED), `description`
- **ANALYSIS_EVIDENCES**: `id`, `ingredient_rule_id`(FK), `title`, `source_org`, `source_url`, `description`

## 이 도메인의 위상

`mieum_on_기획서_v1.md` 4장·7장이 명시하듯, **성분 데이터는 제품 데이터보다 장기적인 핵심 자산**이다. 하나의 성분/규칙/근거는 여러 제품·여러 분석 요청에서 재사용된다. 도메인 로직을 만들 때 "제품 하나에 종속된 데이터"처럼 설계하지 않는다.

## 결정된 사항

- **분석 규칙 운영 방식** (§11.1 이슈#3): `INGREDIENT_RULES`는 코드 하드코딩이 아니라 DB로 관리하고, 운영자가 값을 수정할 수 있어야 한다. 규칙 변경을 위해 재배포가 필요한 구조로 만들지 않는다.
- **근거 연결**: `INGREDIENT_RULES` — `ANALYSIS_EVIDENCES`는 1:N. "왜 주의인가"에 대한 답은 항상 이 테이블에서 나와야 하고, AI가 임의로 근거를 생성하지 않는다 (기획서 3장 핵심 원칙).

## 아직 미정 — 시드 데이터 작성 시 주의

- 임계치(나트륨/당류 등)의 **실제 출처(식약처 고시, 영유아 영양섭취기준 등)는 아직 확보되지 않았다** (`mieum_on_기획서_v1.md` §11.3). 초기 시드 데이터를 넣을 때 근거 없는 임의 숫자를 프로덕션에 그대로 배포하지 않는다 — 출처 미확인 규칙은 `description`에 `TODO: 출처 확인 필요`로 명시하거나 별도 `verified` 플래그로 구분하는 것을 고려한다.

## 컨벤션

- 성분명 매칭(OCR 결과 등)은 `INGREDIENTS.name` 직접 비교가 아니라 `INGREDIENT_ALIASES`를 함께 조회해서 처리한다 — 이 매칭 로직은 `domain/ocr`에서 호출하지만 마스터 데이터 소유권은 이 도메인에 있다.
