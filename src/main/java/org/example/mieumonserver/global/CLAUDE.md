# global 패키지

특정 도메인에 속하지 않는 공통 인프라 코드를 둔다. 도메인 로직은 절대 여기 두지 않는다 (도메인 로직은 `domain/*` 참고).

## 구조

```text
global/
├── config/       JPA(JpaAuditingConfig), CORS(CorsConfig), 정적 리소스(WebConfig), 스케줄링(SchedulingConfig), 캐시(CacheConfig) 설정 클래스
├── exception/    GlobalExceptionHandler(@RestControllerAdvice), 커스텀 예외, ErrorCode, ErrorResponse
├── common/       BaseEntity, 공통 API 응답 래퍼, 공통 유틸(Sha256 — 캐시 키·refresh 토큰 해시 공용)
├── security/     인증/인가 (JWT)
├── storage/      ImageStorage 추상화(upload/delete) — 로컬 개발용 LocalFileImageStorage, 운영 구현체(S3 등)는 나중에 교체
├── foodqr/       FoodQrClient 추상화 — foodqr.vendor=portal이면 PortalFoodQrClient, none(기본값)이면 NotConfiguredFoodQrClient
├── ocr/          OcrClient 추상화 — ocr.vendor=clova면 ClovaOcrClient, none(기본값)이면 NotConfiguredOcrClient
├── ai/           AiExplanationClient/ChatCompletionClient/EmbeddingClient 추상화 — ai.vendor=openai면 OpenAi* 구현체, none(기본값)이면 NotConfigured*
└── oauth/        OAuth2Client 추상화(카카오/구글) + OneTimeCodeStore(딥링크 교환코드/CSRF state 저장) —
                  실제 벤더 키 미확보라 NotConfiguredOAuth2Client만 존재
```

## 규칙

- **BaseEntity / BaseCreatedAtEntity**: `common/BaseEntity`(`created_at`+`updated_at` 둘 다 있는 테이블용)와 `common/BaseCreatedAtEntity`(`created_at`만 있는 테이블용)를 상속해서 중복 선언하지 않는다. 둘 다 `@EnableJpaAuditing`(`config/JpaAuditingConfig`)에 의존하므로 이 설정 클래스를 지우지 않는다. `updated_at`만 있는 테이블(`CHILD_ALLERGIES`)처럼 두 base 클래스 어디에도 안 맞는 경우는 해당 Entity에 직접 `@LastModifiedDate` 필드 + `@EntityListeners(AuditingEntityListener.class)`를 붙인다.
- **예외 응답**: 프로젝트 전역에서 동일한 에러 응답 구조(`ErrorCode` + `ErrorResponse`)를 쓴다. 도메인 서비스에서 즉흥적으로 다른 형태의 에러를 응답하지 않는다.
- **늘어나는 목록의 페이징 (기획서 v1 §11.1 이슈#16)**: 제품 검색(`/api/products`), 즐겨찾기(`/api/favorites`), 원재료 스캔 이력(`/api/ocr/scans`)은 `common/SliceResponse`(`{items, hasNext}`)로 응답한다. 파라미터는 `page`(0부터)·`size`(기본 20, 최대 100 — 넘으면 줄임, 음수면 400)이고 `SliceResponse.pageable()`로 만든다. COUNT 쿼리를 돌리지 않는 slice 방식이다. 페이지를 넘겨도 같은 행이 두 번 나오거나 빠지지 않게 정렬에 `id`를 함께 건다. 개수가 정해진 목록(아이·알레르기·규칙 등)은 그대로 `List`다. "이 제품을 즐겨찾기했는지"는 페이지 밖까지 알아야 해서 `/api/favorites/product-ids`가 ID 전체를 따로 준다.
- **외부 연동 실패 (기획서 v1 §11.1 이슈#15)**: 외부 API 클라이언트는 `INTERNAL_SERVER_ERROR`를 쓰지 않는다. `RestClientException`은 `BusinessException.externalApiFailure()`로 감싼다. 이 메서드는 연결 실패·타임아웃(`ResourceAccessException`)이면 `EXTERNAL_API_UNAVAILABLE`(503, E002), 그 밖의 실패면 `EXTERNAL_API_ERROR`(502, E001)를 고른다. 응답이 비었거나 벤더가 실패 결과를 준 경우는 `EXTERNAL_API_ERROR`, `NotConfigured*` 클라이언트는 `BusinessException.notConfigured(기능명)`으로 `EXTERNAL_API_UNAVAILABLE`을 던진다. 이미지 읽기·저장처럼 우리 쪽 실패는 그대로 500이다. E0xx 응답의 `message`는 커스텀 메시지가 아니라 `ErrorCode`의 안내 문구다 — 앱·웹이 그대로 화면에 띄우기 때문이다. 자세한 원인은 `GlobalExceptionHandler`가 5xx일 때 스택트레이스와 함께 로그에 남긴다.
- **security**: 이메일-비밀번호 로그인에 더해 소셜 로그인(카카오/구글) **흐름**(`domain/user/service/OAuthLoginService`: state 발급 → 콜백 → 계정 연결/생성 → 교환코드 → JWT)은 구현되어 있다. 단, 실제 벤더 키가 없어 `OAuth2ClientConfig`는 카카오/구글 모두 `NotConfiguredOAuth2Client`를 등록한다 — 키가 생기면 해당 `@Bean` 메서드만 실제 구현체로 바꾼다. 네이버는 아직 미구현(`@Bean("NAVER")`만 추가하면 되는 구조). 역할 기반 인가(USER/ADMIN)는 `SecurityConfig`에 있다. 이메일 자동 병합 정책은 `.docs/mieum_on_기획서_v1.md` §11.1 이슈#1 + `domain/user/CLAUDE.md` 참고 — provider가 이메일 인증을 보장하지 않으면 기존 계정에 자동 연결하지 않는다.
- 비밀번호는 반드시 해시(BCrypt 등)로 저장하고, 어떤 로그에도 access token/refresh token/password 원문을 출력하지 않는다 (루트 `CLAUDE.md` Security 규칙).
- **storage**: `ImageStorage.delete`는 이미 없는 파일이어도 예외를 던지지 않는다 — 개인정보 파기 배치가 한 건 때문에 멈추면 나머지 사용자의 파기가 밀린다. 구현체를 새로 만들 때 이 계약을 지킨다.
- **트랜잭션과 외부 호출** (프로젝트 전역 규칙): 외부 API(OCR, AI, 푸드QR)나 파일 업로드처럼 수 초가 걸릴 수 있는 호출은 DB 트랜잭션 안에서 하지 않는다 — 그동안 커넥션 풀이 묶인다. 진입 메서드를 `@Transactional(propagation = NOT_SUPPORTED)`로 두고 외부 호출을 먼저 끝낸 뒤, DB 쓰기만 별도 `...Writer` 빈의 `@Transactional` 메서드로 묶는다(같은 클래스 안 호출은 프록시를 안 거쳐 트랜잭션이 안 걸리므로 빈을 나눈다). 예: `RawIngredientScanWriter`, `FoodQrProductWriter`, `AiExplanationCacheWriter`, `ChatAnswerCacheWriter`. **`NOT_SUPPORTED`는 호출자의 트랜잭션을 일시 중단할 뿐 커넥션을 반납하지 않는다** — 외부 호출 경로의 호출자 체인 전체가 트랜잭션 없이 돌아야 효과가 있다(예: `ProductService.list` → `FoodQrImportService`).
- **유니크 위반을 잡아서 넘기는 코드**: `DataIntegrityViolationException`은 **트랜잭션 밖에서** 잡는다. 트랜잭션 안에서 `save()`가 유니크 위반을 내면 그 트랜잭션이 rollback-only로 표시되고, 예외를 잡아도 커밋 시점에 `UnexpectedRollbackException`이 새어 나와 500이 된다(PostgreSQL에서 재현됨). 저장 메서드를 `NOT_SUPPORTED`로 두고 `save()`가 자기 트랜잭션을 열게 하거나(`AiExplanationCacheWriter`), 쓰기 트랜잭션을 가진 writer를 호출하는 바깥(트랜잭션 없는 쪽)에서 잡는다(`FoodQrImportService`).
- **캐시 (`config/CacheConfig`)**: Caffeine 인메모리 캐시이며 캐시 이름은 `CacheConfig`의 상수로만 등록한다. `PRODUCT_CATEGORIES`(`GET /api/products/categories`, TTL 10분 — 홈 화면마다 제품 전체를 GROUP BY하는 쿼리라 부하 테스트에서 DB 시간 2위였다)와 `PRODUCT_SEARCH`(키워드·카테고리 검색의 앞 3페이지, 키 `(keyword, category, page, size)`, TTL 5분, 최대 2,000항목 — `domain/product/service/ProductSearchReader`; 바코드 검색은 캐시하지 않는다) 둘이다. 제품을 바꾸는 메서드(`ProductService.create`/`update`, `FoodQrProductWriter.save`/`refresh`)에 두 캐시 모두 `@CacheEvict(allEntries = true)`를 건다 — 검색은 어떤 검색어에 걸릴지 알 수 없어 항목 단위로 못 비운다. 제품의 이름·카테고리·이미지 등 목록 응답 필드를 바꾸는 경로를 새로 만들면 거기에도 건다(원재료·영양정보만 바꾸는 건 해당 없음). `CacheManager`는 `TransactionAwareCacheManagerProxy`로 감싸 **비우기를 커밋 뒤로 미룬다** — 그래서 캐시를 검증하는 테스트에 클래스 레벨 `@Transactional`을 달면 롤백과 함께 비우기도 사라진다(`ProductCategoryCacheTest`·`ProductSearchCacheTest` 참고). 즐겨찾기·최근 본 제품처럼 사용자 행동 직후 반영돼야 하는 목록은 캐시하지 않는다. 인스턴스를 2대 이상 띄우면 비운 캐시가 다른 인스턴스에 TTL 동안 남으므로 그때는 Redis 같은 공유 캐시로 바꾼다.
- **업로드 이미지 캐시 헤더**: `/uploads/**`는 `Cache-Control: max-age=1년, public, immutable`로 내려간다(`WebConfig`). 파일명이 UUID라 같은 URL의 내용이 바뀌는 일이 없기 때문이다. 스토리지를 S3 등으로 바꾸면 거기서도 같은 헤더를 붙인다.
- **스케줄링**: `@Scheduled` 작업은 이 패키지가 아니라 최상위 `batch` 패키지에 둔다(도메인 로직이기 때문). 여기에는 `@EnableScheduling` 설정만 있다.

## build.gradle / 실행 환경

주요 의존성: `spring-boot-starter-web`/`-restclient`/`-data-jpa`/`-validation`/`-security`/`-cache`(+Caffeine), jjwt, Flyway(+PostgreSQL 모듈), PostgreSQL 드라이버, Lombok, Jacoco. 테스트는 H2(`testRuntimeOnly`)로 컨텍스트를 띄운다 (`src/test/resources/application.yaml`) — CI는 환경변수로 datasource를 덮어써 같은 테스트를 PostgreSQL에 대해 돌린다(`.github/workflows/ci.yml`).

- `src/main/resources/application.yaml`의 `spring.datasource`는 `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` 환경변수를 읽는다. 실제 값은 `.env`/배포 환경에만 두고 커밋하지 않는다.
- `spring.jpa.hibernate.ddl-auto: validate`로 안전하게 잡아뒀다 — Hibernate가 스키마를 자동으로 바꾸지 않는다. 실제 스키마는 **Flyway 마이그레이션**(`src/main/resources/db/migration`)으로 만든다. Entity를 바꾸면 마이그레이션도 함께 추가한다. 단, 테스트는 H2 + `flyway.enabled=false`라 마이그레이션이 실행되지 않으므로, 마이그레이션 자체는 PostgreSQL에 직접 적용해 확인해야 한다.
- `spring.jpa.open-in-view: false` — 트랜잭션 밖(뷰/직렬화 시점)에서 지연 로딩이 일어나지 않게 막아둔 것. 지연 로딩이 필요한 데이터는 Service 트랜잭션 안에서 미리 조회해서 DTO로 변환한다.
