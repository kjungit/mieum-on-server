# 테스트 컨벤션

루트 `CLAUDE.md`의 Testing 규칙을 이 프로젝트의 실제 도메인에 맞게 구체화한 문서다.

## 테스트 우선 원칙

- Entity/Service/Controller를 추가하는 작업에는 테스트를 **같은 작업(같은 커밋/PR) 안에** 포함한다. "일단 기능부터 만들고 테스트는 나중에"는 하지 않는다.
- 아래 영역은 특히 테스트를 먼저 작성하거나, 최소한 구현과 동시에 작성한다 (루트 `CLAUDE.md` 기준):
  - `domain/user` — 회원가입/로그인/탈퇴
  - `domain/child` — 알레르기 상태(HAS/NONE/UNKNOWN) 등록·수정
  - `domain/analysis` — 분석 엔진 규칙 평가, AI 캐시 히트/미스
  - 모든 도메인의 DB 조회/수정 로직, API Request/Response, 예외 처리

## 패키지 구조

`src/main`과 동일하게 미러링한다.

```text
src/test/java/org/example/mieumonserver/
├── batch/
├── domain/
│   ├── user/
│   ├── child/
│   ├── product/
│   ├── ingredient/
│   ├── ocr/
│   ├── analysis/
│   ├── activity/
│   └── chat/
└── global/
```

## 종류별 기준

- **Service 단위 테스트**: Repository, 외부 API(식약처, OCR, AI) 등 외부 의존성은 Mockito 등으로 목킹한다.
- **Repository/통합 테스트**: 실제 쿼리 동작(특히 N:M 조인, 유니크 제약, `barcode` nullable + `(name, manufacturer)` 유니크 같은 케이스)은 `@DataJpaTest` 등으로 실제 DB(H2 또는 테스트용 PostgreSQL)에 대해 검증한다.
- **분석 엔진(`domain/analysis`) 테스트**는 경계값을 반드시 포함한다: 나트륨/당류 임계치 근처, 알레르기 `UNKNOWN` 상태가 포함된 경우, OCR 매칭 실패(`UNMATCHED`) 원재료가 섞인 경우.

## 트랜잭션 경계를 검증하는 테스트

통합 테스트 대부분은 클래스 레벨 `@Transactional`(테스트 후 롤백)이다. 이러면 테스트가 연 쓰기 트랜잭션에 서비스가 합류해서 **서비스의 readOnly 경계, `afterCommit` 콜백, REQUIRES_NEW 분리 같은 트랜잭션 동작이 가려진다.** 이런 동작을 검증할 때는 클래스 레벨 `@Transactional` 없이 작성하고 `@AfterEach`에서 `TransactionTemplate`으로 직접 정리한다(`OAuthLoginServiceTransactionTest`, `ChildDeletionTest`, `*CacheWriterIntegrationTest`, `FoodQrImportConcurrencyTest`).
- **`NOT_SUPPORTED` 서비스를 거치는 컨트롤러 테스트도 마찬가지다.** 서비스가 테스트 트랜잭션을 일시 중단하고 새 트랜잭션으로 읽으므로, 테스트 트랜잭션 안에서 만든(커밋 안 된) 픽스처가 보이지 않는다(`AiExplanationControllerTest`, `RawIngredientScanControllerTest`, `ProductControllerTest`).
- 유니크 위반을 잡는 코드는 목 기반 테스트만으로 충분하지 않다 — 목은 트랜잭션을 흉내 내지 않아 `UnexpectedRollbackException`을 재현하지 못한다. 실제 DB에 먼저 행을 넣어두고 충돌을 일으키는 통합 테스트를 함께 둔다. readOnly 트랜잭션 안의 INSERT는 H2가 막지 않고 PostgreSQL만 거부하므로, CI(PostgreSQL)에서 확인된다.

## 지키지 않을 것

- 테스트가 실패한다고 테스트를 지우거나 assertion을 느슨하게 풀어서 통과시키지 않는다 (루트 `CLAUDE.md` Testing 규칙). 실패 원인을 고치거나, 정말 스펙이 바뀐 것이면 ERD/기획서/기능정의서부터 갱신한 뒤 테스트를 맞춘다.
