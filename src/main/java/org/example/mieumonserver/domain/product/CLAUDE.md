# domain/product

제품 도메인. ERD v1 1장의 `PRODUCTS`, `PRODUCT_INGREDIENTS`, `NUTRITIONS`를 다룬다.

## 테이블

- **PRODUCTS**: `id`, `barcode`(nullable, UK), `name`, `manufacturer`, `brand`, `category`, `image_url`, `source`(SELF/MFDS_API), `external_id`, `recommended_age_month`(nullable), `created_at`, `updated_at`
- **PRODUCT_INGREDIENTS**: `id`, `product_id`(FK), `ingredient_id`(FK, `domain/ingredient` 소유), `display_order`
- **NUTRITIONS**: `product_id`(PK, FK, 1:1), `basis`(PER_100G/PER_SERVING), `calories`, `carbohydrate`, `sugar`, `protein`, `fat`, `sodium`

## 결정된 사항

- **바코드 없는 제품** (`mieum_on_기획서_v1.md` §11.1 이슈#7): `barcode`는 nullable + `@Column(unique = true)`로 둔다. Postgres의 UNIQUE 제약은 표준 SQL대로 NULL을 서로 다른 값으로 취급하므로 barcode가 없는(NULL) 제품이 여러 개 있어도 제약에 걸리지 않는다 — 별도 partial unique index가 필요 없다. barcode가 없는 제품은 `(name, manufacturer)` 조합으로 애플리케이션 레벨에서 식별/중복 검사한다(DB 유니크 제약은 걸지 않음 — 동일 제조사의 다른 맛/용량 제품이 실제로 같은 name+manufacturer를 가질 수 있어 하드 제약으로 걸면 오탐 가능성이 있다).
- **데이터 출처 구분**: `source`/`external_id`로 자체 등록 제품과 식약처 API로 캐싱한 제품을 구분한다. 식약처 API로 조회한 제품은 재조회를 위해 `external_id`(API 원본 ID)를 반드시 저장한다.

## 아직 미정 — 확인 후 채울 것

- `NUTRITIONS.basis` 실제 값은 식약처 Open API 데이터를 확인하기 전까지 확정하지 않는다 (`mieum_on_기획서_v1.md` §11.2, §11.3 — 푸드QR API 서비스키 발급 후 검증 예정). 그 전까지 Entity/DTO를 만들 때 `basis` 컬럼 자체는 두되, 하드코딩된 가정값을 프로덕션 로직에 박아 넣지 않는다.

## 컨벤션

- 제품 상세 조회는 `PRODUCT_INGREDIENTS`(N:M)와 `NUTRITIONS`(1:1)를 함께 가져오는 경우가 많다 — N+1이 발생하기 쉬운 지점이다. fetch join이나 별도 배치 조회로 해결하고, 반복문 안에서 개별 쿼리를 날리지 않는다.
- 식약처 API로 새로 확보한 제품을 저장할 때는 캐싱 전략(자체 DB 조회 → 없음 → 외부 API → 저장)을 Service 레이어에서 명시적으로 구현한다.
