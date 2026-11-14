# domain/ingredient

성분/분석 규칙 도메인. ERD v1 1장의 `INGREDIENTS`, `INGREDIENT_ALIASES`, `INGREDIENT_RULES`, `ANALYSIS_EVIDENCES`와 `NUTRITION_THRESHOLDS`를 다룬다.

## 테이블

- **INGREDIENTS**: `id`, `name`(UK), `type`(ALLERGEN/ADDITIVE/NUTRIENT 등), `description`, `created_at`
- **INGREDIENT_ALIASES**: `id`, `ingredient_id`(FK), `alias_name` — 예: `MSG` = `L-글루탐산나트륨` = `글루탐산나트륨`
- **INGREDIENT_RULES**: `id`, `ingredient_id`(FK), `rule_type`(ALLERGY/AGE/SODIUM/SUGAR/CAFFEINE/ADDITIVE), `min_age_month`(nullable), `threshold_value`(nullable), `severity`(GREEN/YELLOW/RED), `description`
- **ANALYSIS_EVIDENCES**: `id`, `ingredient_rule_id`(FK), `title`, `source_org`, `source_url`, `description`
- **NUTRITION_THRESHOLDS**: `id`, `nutrient`(SODIUM/SUGAR), `basis`(PER_100KCAL/PER_100G/PER_SERVING), `min_age_month`, `max_age_month`(nullable), `threshold_value`, `severity`, `source_org`, `source_title`, `source_url`(nullable), `description`

## 이 도메인의 위상

`.docs/mieum_on_기획서_v1.md` 4장·7장이 명시하듯, **성분 데이터는 제품 데이터보다 장기적인 핵심 자산**이다. 하나의 성분/규칙/근거는 여러 제품·여러 분석 요청에서 재사용된다. 도메인 로직을 만들 때 "제품 하나에 종속된 데이터"처럼 설계하지 않는다.

## 결정된 사항

- **분석 규칙 운영 방식** (§11.1 이슈#3): `INGREDIENT_RULES`는 코드 하드코딩이 아니라 DB로 관리하고, 운영자가 값을 수정할 수 있어야 한다. 규칙 변경을 위해 재배포가 필요한 구조로 만들지 않는다.
- **근거 연결**: `INGREDIENT_RULES` — `ANALYSIS_EVIDENCES`는 1:N. "왜 주의인가"에 대한 답은 항상 이 테이블에서 나와야 하고, AI가 임의로 근거를 생성하지 않는다 (기획서 3장 핵심 원칙).
- **영양 임계치는 `INGREDIENT_RULES`에 넣지 않는다**: `INGREDIENT_RULES.ingredient_id`는 NOT NULL이라 반드시 특정 성분에 매달려야 하는데, "이 제품의 나트륨이 기준을 넘는다"는 판정은 원재료 목록이 아니라 제품의 `NUTRITIONS` 수치를 보고 내리는 것이라 걸어둘 성분이 없다. 그래서 `NUTRITION_THRESHOLDS`를 따로 둔다.
- **임계치의 분모(`basis`)를 반드시 맞춘다**: 제품 영양정보(`NUTRITIONS.basis`)가 100g 기준인지 1회 제공량 기준인지에 따라 같은 숫자의 의미가 달라진다. 분모가 맞지 않는 임계치는 비교하지 않고 건너뛴다. 푸드QR로 임포트한 제품은 `PER_TOTAL`(총 내용량당)이라 `PER_100G`/`PER_SERVING` 임계치가 걸리지 않고 `PER_100KCAL`(영양성분/열량 비율, 분모와 무관)만 적용된다.
- **출처 컬럼은 NOT NULL**: 근거를 함께 보여줄 수 없는 임계치는 애초에 넣지 않는다는 방침을 스키마로 강제한다.

## 임계치 출처

나트륨/당류 임계치의 출처는 확보했고 `V13__add_nutrition_thresholds.sql`에 들어 있다.

| 적용 연령 | 영양소 | 기준 | 출처 |
|---|---|---|---|
| 0~36개월 | 나트륨 | 100kcal당 50mg, 100g당 50mg | WHO 유럽지역사무소, *Ending inappropriate promotion of commercially available complementary foods for infants and young children between 6 and 36 months in Europe* (2019) |
| 0~36개월 | 당류 | 100kcal당 3.75g (= 총당류가 전체 열량의 15%) | 같은 문서 |
| 36개월~ | 당류 | 1회 제공량당 17g | 식품의약품안전처 「고열량·저영양 식품 영양성분 기준」(간식용) |
| 36개월~ | 나트륨 | 1회 제공량당 600mg | 같은 고시(식사대용) |

- WHO 모델은 6~36개월 이유보충식이 대상이다. 6개월 미만은 이유보충식 자체를 권장하지 않는 구간이라 별도 기준이 없어 같은 값을 그대로 적용했다.
- severity는 전부 `YELLOW`다. 이 수치들은 "홍보에 부적합"/"고열량·저영양" 분류 기준이지 안전 상한이 아니므로 알레르기·연령 경고(`RED`)와 같은 무게로 다루지 않는다.
- **새 임계치를 추가할 때도 근거 없는 숫자를 넣지 않는다.** 출처 컬럼이 NOT NULL이라 스키마가 막아주지만, 출처가 있어도 그 문서가 실제로 그 연령·그 분모에 대해 정한 값인지 확인하고 넣는다.

## 컨벤션

- 다른 도메인(child/product/ocr)은 성분 존재 확인·이름 조회를 `IngredientRepository` 직접 주입이 아니라 `IngredientService`의 공개 메서드로 한다 — `getSummary(id)`(없으면 `ENTITY_NOT_FOUND`), `getNamesByIds(ids)`(id→이름 맵, 없는 id는 빠짐), `ingredientIdLookup()`(이름/별칭→id, OCR·푸드QR 매칭용). 예외: 분석 엔진(`domain/analysis`)과 챗봇 색인(`domain/chat`)은 규칙·근거를 배치로 읽는 소비자라 ingredient Repository를 직접 쓴다.

- 성분명 매칭(OCR 결과 등)은 `INGREDIENTS.name` 직접 비교가 아니라 `INGREDIENT_ALIASES`를 함께 조회해서 처리한다 — 이 매칭 로직은 `domain/ocr`에서 호출하지만 마스터 데이터 소유권은 이 도메인에 있다.

- **영양 임계치의 연령 구간** (`NUTRITION_THRESHOLDS`): 0~36개월은 WHO 유럽 이유보충식 기준, 36~216개월(18세 미만)은 식약처 어린이 고열량·저영양 기준, 216개월 이상(성인)은 영국 보건부 신호등 영양표시의 "높음" 경계다(`V13`, `V18`). 어린이 식생활안전관리 특별법의 "어린이"가 18세 미만이라 경계를 216개월로 뒀다. 성인용 식품을 "높음"으로 분류하는 식약처 고시가 없어 영국 기준을 썼다 — 더 적절한 국내 근거가 생기면 교체한다.
