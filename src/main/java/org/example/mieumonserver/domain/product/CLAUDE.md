# domain/product

제품 도메인. ERD v1 1장의 `PRODUCTS`, `PRODUCT_INGREDIENTS`, `NUTRITIONS`를 다룬다.

## 테이블

- **PRODUCTS**: `id`, `barcode`(nullable, UK), `name`, `manufacturer`, `brand`, `category`, `image_url`, `source`(SELF/MFDS_API), `external_id`, `recommended_age_month`(nullable), `created_at`, `updated_at`
- **PRODUCT_INGREDIENTS**: `id`, `product_id`(FK), `ingredient_id`(FK, `domain/ingredient` 소유), `display_order`
- **NUTRITIONS**: `product_id`(PK, FK, 1:1), `basis`(PER_100G/PER_SERVING/PER_TOTAL), `calories`, `carbohydrate`, `sugar`, `protein`, `fat`, `sodium`, `total_content`, `total_content_unit`

## 결정된 사항

- **바코드 없는 제품** (`mieum_on_기획서_v1.md` §11.1 이슈#7): `barcode`는 nullable + `@Column(unique = true)`로 둔다. Postgres의 UNIQUE 제약은 표준 SQL대로 NULL을 서로 다른 값으로 취급하므로 barcode가 없는(NULL) 제품이 여러 개 있어도 제약에 걸리지 않는다 — 별도 partial unique index가 필요 없다. barcode가 없는 제품은 `(name, manufacturer)` 조합으로 애플리케이션 레벨에서 식별/중복 검사한다(DB 유니크 제약은 걸지 않음 — 동일 제조사의 다른 맛/용량 제품이 실제로 같은 name+manufacturer를 가질 수 있어 하드 제약으로 걸면 오탐 가능성이 있다).
- **데이터 출처 구분**: `source`/`external_id`로 자체 등록 제품과 식약처 API로 캐싱한 제품을 구분한다. 식약처 API로 조회한 제품은 재조회를 위해 `external_id`(API 원본 ID)를 반드시 저장한다.

## 확정된 사항 (실측 완료)

- `NUTRITIONS.basis`: 푸드QR API(`ntrtnIndctCd`) 실측 결과 기준이 **"총 내용량당"**으로 내려온다. `PER_100G`/`PER_SERVING` 어디에도 해당하지 않아 `PER_TOTAL`을 추가했다. `PER_TOTAL`일 때는 `total_content`/`total_content_unit` 없이는 수치(예: "235kcal")가 해석 불가능하므로 반드시 함께 저장한다 — 이 두 컬럼은 `V9__add_nutrition_total_content.sql`에서 추가했다 — 이 브랜치의 베이스(`feature/external-api-base`)가 이미 `V5`를 쓰고 있어 원래 `V4`로는 Flyway 순서 오류가 나서 번호를 다시 매겼다.
- **실제 API 소스**: 기획서 v1 §11.3이 후보로 적어둔 data.go.kr(15143798)이 아니라, 실제 발급받은 서비스키는 **푸드QR 포털(portal.foodqr.kr, 호출은 foodqr.kr/openapi/service)** 전용이다. `global/foodqr/PortalFoodQrClient`가 이 API를 호출한다.

## 컨벤션

- 제품 상세 조회는 `PRODUCT_INGREDIENTS`(N:M)와 `NUTRITIONS`(1:1)를 함께 가져오는 경우가 많다 — N+1이 발생하기 쉬운 지점이다. fetch join이나 별도 배치 조회로 해결하고, 반복문 안에서 개별 쿼리를 날리지 않는다.
- 식약처 API로 새로 확보한 제품을 저장할 때는 캐싱 전략(자체 DB 조회 → 없음 → 외부 API → 저장)을 Service 레이어에서 명시적으로 구현한다.
