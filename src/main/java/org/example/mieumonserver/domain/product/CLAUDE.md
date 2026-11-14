# domain/product

제품 도메인. ERD v1 1장의 `PRODUCTS`, `PRODUCT_INGREDIENTS`, `NUTRITIONS`를 다룬다.

## 테이블

- **PRODUCTS**: `id`, `barcode`(nullable, UK), `name`, `manufacturer`, `brand`, `category`, `image_url`, `source`(SELF/MFDS_API), `external_id`, `external_modified_on`(nullable, 푸드QR 최종 수정일), `recommended_age_month`(nullable), `created_at`, `updated_at`
- **PRODUCT_INGREDIENTS**: `id`, `product_id`(FK), `ingredient_id`(FK, `domain/ingredient` 소유), `display_order`
- **NUTRITIONS**: `product_id`(PK, FK, 1:1), `basis`(PER_100G/PER_SERVING/PER_TOTAL), `calories`, `carbohydrate`, `sugar`, `protein`, `fat`, `sodium`, `total_content`, `total_content_unit`

## 결정된 사항

- **바코드 없는 제품** (`.docs/mieum_on_기획서_v1.md` §11.1 이슈#7): `barcode`는 nullable + `@Column(unique = true)`로 둔다. Postgres의 UNIQUE 제약은 표준 SQL대로 NULL을 서로 다른 값으로 취급하므로 barcode가 없는(NULL) 제품이 여러 개 있어도 제약에 걸리지 않는다 — 별도 partial unique index가 필요 없다. barcode가 없는 제품은 `(name, manufacturer)` 조합으로 애플리케이션 레벨에서 식별/중복 검사한다(`ProductService.create`/`update` — 대소문자·공백까지 정확히 같은 경우만 중복으로 본다). 비교 대상은 **바코드 없는 제품끼리만**이다(바코드 있는 제품은 바코드로 식별). `update`는 이름·제조사가 바뀌거나 바코드를 지울 때만 확인한다 — 이미 중복으로 들어온 옛 데이터도 다른 필드는 고칠 수 있어야 한다. 빈 문자열 바코드는 null로 본다(DB 유니크 제약은 걸지 않음 — 동일 제조사의 다른 맛/용량 제품이 실제로 같은 name+manufacturer를 가질 수 있어 하드 제약으로 걸면 오탐 가능성이 있다).
- **푸드QR 알레르기 정보 저장**: 알레르기 전용 컬럼/테이블이 없으므로, 푸드QR이 내려주는 알레르기 유발 성분도 원재료 목록에 합쳐(중복 제외) 원재료와 똑같이 `ingredients`/`ingredient_aliases` 마스터에 매칭한 뒤 `PRODUCT_INGREDIENTS`에 저장한다(`FoodQrImportService.saveIngredients`). 매칭되지 않은 이름은 저장되지 않는다. 그래야 분석 엔진이 원재료와 같은 경로로 알레르기를 판정한다.
- **푸드QR 임포트의 트랜잭션**: 제품 목록 조회(`ProductService.list`)와 `FoodQrImportService.importByBarcode`는 둘 다 트랜잭션 없이(`NOT_SUPPORTED`) 돈다 — `NOT_SUPPORTED`는 호출자의 트랜잭션을 일시 중단할 뿐 커넥션을 반납하지 않아서, 호출자가 트랜잭션을 열고 있으면 외부 호출 내내 커넥션을 붙잡은 채 저장용 커넥션을 하나 더 요구한다(동시 임포트가 몰리면 풀 고갈). 외부 API를 트랜잭션 없이 호출하고, 저장만 `FoodQrProductWriter`의 트랜잭션으로 한다. 같은 바코드 동시 임포트로 barcode UNIQUE 위반이 나면 writer 트랜잭션이 롤백된 뒤 **바깥에서** 잡아 빈 결과로 폴백한다(`global/CLAUDE.md`의 유니크 위반 규칙).
- **푸드QR 카탈로그 동기화 (기획서 v1 §11.1 이슈#14)**: 푸드QR은 제품명이 정확히 같을 때만 찾아줘서, 목록 전체를 매일 자체 DB와 맞춰 두고 제품명 검색은 자체 DB에서 부분 일치로 한다(`FoodQrCatalogSyncService`, 트리거는 `batch/FoodQrCatalogSyncJob`). 자체 DB에 없거나 `external_modified_on`보다 푸드QR 수정일이 새로운 제품만 상세를 다시 받고, 원재료·영양정보는 지우고 새로 넣는다(`FoodQrProductWriter.refresh`). `SELF` 제품은 덮어쓰지 않고, 목록에서 빠진 제품은 지우지 않는다(즐겨찾기 등이 가리킬 수 있다). 관리자가 푸드QR 제품의 원재료를 손으로 고쳐도 푸드QR 쪽이 바뀌면 덮어써진다.
- **바코드 형태 통일**: 숫자 바코드는 앞의 0을 뗀 형태로 저장·조회한다(`Product.normalizeBarcode` — 빌더·`update`·`ProductService.list`가 거친다). 푸드QR은 GTIN-14로 0을 채워 주고 스캐너는 EAN-13을 줘서, 맞추지 않으면 같은 제품이 두 행으로 들어간다. 기존 행은 `V16`이 맞췄다(맞춘 값이 다른 행과 겹치면 그대로 둠).
- **검색 쿼리의 null 파라미터**: `ProductRepository.search`는 파라미터를 `CAST(:x AS String)`으로 감싼다. 감싸지 않으면 null을 넘길 때 PostgreSQL이 bytea로 추론해 `lower(bytea)`로 실패한다(H2는 통과해 테스트에서 안 보였다).
- **데이터 출처 구분**: `source`/`external_id`로 자체 등록 제품과 식약처 API로 캐싱한 제품을 구분한다. 식약처 API로 조회한 제품은 재조회를 위해 `external_id`(API 원본 ID)를 반드시 저장한다.

## 확정된 사항 (실측 완료)

- `NUTRITIONS.basis`: 푸드QR API(`ntrtnIndctCd`) 실측 결과 기준이 **"총 내용량당"**으로 내려온다. `PER_100G`/`PER_SERVING` 어디에도 해당하지 않아 `PER_TOTAL`을 추가했다. `PER_TOTAL`일 때는 `total_content`/`total_content_unit` 없이는 수치(예: "235kcal")가 해석 불가능하므로 반드시 함께 저장한다 — 이 두 컬럼은 `V9__add_nutrition_total_content.sql`에서 추가했다.
- **실제 API 소스**: 기획서 v1 §11.3이 후보로 적어둔 data.go.kr(15143798)이 아니라, 실제 발급받은 서비스키는 **푸드QR 포털(portal.foodqr.kr, 호출은 foodqr.kr/openapi/service)** 전용이다. `global/foodqr/PortalFoodQrClient`가 이 API를 호출한다.

## 탐색 API

| Method | Path | 비고 |
|---|---|---|
| GET | `/api/products` | `keyword`·`barcode`·`category` 모두 선택. 바코드는 제품을 하나로 특정하므로 우선하고, 나머지 둘은 함께 걸 수 있다. 응답은 `{items, hasNext}`(`page`·`size`, 이름순). 바코드 검색은 페이지를 나누지 않는다. 키워드·카테고리 검색의 0~2페이지는 5분 캐시된다(`ProductSearchReader`, `global/config/CacheConfig`) |
| GET | `/api/products/categories` | 카테고리와 그 안의 제품 수 (기능정의서 v2 §2 "카테고리 조회") |

- `category`는 코드가 아니라 자유 문자열이다(`PRODUCTS.category`). 별도 카테고리 마스터 테이블이 없으므로 목록은 실제 등록된 제품에서 `GROUP BY`로 만든다 — 제품이 하나도 없는 카테고리는 애초에 존재하지 않는다.
- 목록은 `global/config/CacheConfig`의 `PRODUCT_CATEGORIES`에 10분 캐시된다. 검색 앞 페이지(`PRODUCT_SEARCH`)와 함께 제품을 추가·수정하는 메서드(`ProductService.create`/`update`, `FoodQrProductWriter.save`/`refresh`)가 커밋 뒤에 비우므로, 제품의 카테고리·이름 등을 바꾸는 경로를 새로 만들면 거기에도 두 캐시의 `@CacheEvict`를 건다. 검색 캐시는 `ProductSearchReader`라는 별도 빈에 있다 — `ProductService` 안에서 자기 메서드를 부르면 프록시를 안 거쳐 `@Cacheable`이 안 걸린다.
- 카테고리가 비어 있는 제품은 목록에서 제외한다. 푸드QR로 임포트한 제품은 카테고리가 없을 수 있는데, 이름 없는 카테고리를 화면에 노출할 이유가 없다.
- 빈 문자열 파라미터(`?category=`)는 조건을 걸지 않은 것으로 본다. 프론트가 입력값을 비웠을 때 결과가 0건이 되면 안 된다.
- `/api/products/categories`는 `/api/products/{productId}`와 같은 자리에 있지만, 매핑 우선순위는 선언 순서가 아니라 패턴의 구체성으로 정해져 리터럴 경로가 먼저 매칭된다. 이 경로 아래에 리터럴 세그먼트를 더 추가할 때도 같은 규칙이 적용된다.

## 컨벤션

- 제품 상세 조회는 `PRODUCT_INGREDIENTS`(N:M)와 `NUTRITIONS`(1:1)를 함께 가져오는 경우가 많다 — N+1이 발생하기 쉬운 지점이다. fetch join이나 별도 배치 조회로 해결하고, 반복문 안에서 개별 쿼리를 날리지 않는다.
- 식약처 API로 새로 확보한 제품을 저장할 때는 캐싱 전략(자체 DB 조회 → 없음 → 외부 API → 저장)을 Service 레이어에서 명시적으로 구현한다.
