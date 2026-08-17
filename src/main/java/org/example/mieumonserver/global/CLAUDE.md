# global 패키지

특정 도메인에 속하지 않는 공통 인프라 코드를 둔다. 도메인 로직은 절대 여기 두지 않는다 (도메인 로직은 `domain/*` 참고).

## 구조

```text
global/
├── config/       JPA, Swagger/OpenAPI, CORS 등 설정 클래스
├── exception/    GlobalExceptionHandler(@RestControllerAdvice), 커스텀 예외, ErrorCode, ErrorResponse
├── common/       BaseEntity, 공통 API 응답 래퍼, 공통 유틸
├── security/     인증/인가 (JWT)
├── storage/      ImageStorage 추상화 — 로컬 개발용 LocalFileImageStorage, 운영 구현체(S3 등)는 나중에 교체
├── ocr/          OcrClient 추상화 — 벤더(CLOVA OCR/Google Vision) 미정이라 NotConfiguredOcrClient만 존재
├── ai/           AiExplanationClient 추상화 — 벤더(OpenAI 등) 미정이라 NotConfiguredAiExplanationClient만 존재
└── oauth/        OAuth2Client 추상화(카카오/구글) + OneTimeCodeStore(딥링크 교환코드/CSRF state 저장) —
                  실제 벤더 키 미확보라 NotConfiguredOAuth2Client만 존재
```

## 규칙

- **BaseEntity / BaseCreatedAtEntity**: `common/BaseEntity`(`created_at`+`updated_at` 둘 다 있는 테이블용)와 `common/BaseCreatedAtEntity`(`created_at`만 있는 테이블용)를 상속해서 중복 선언하지 않는다. 둘 다 `@EnableJpaAuditing`(`config/JpaAuditingConfig`)에 의존하므로 이 설정 클래스를 지우지 않는다. `updated_at`만 있는 테이블(`CHILD_ALLERGIES`)처럼 두 base 클래스 어디에도 안 맞는 경우는 해당 Entity에 직접 `@LastModifiedDate` 필드 + `@EntityListeners(AuditingEntityListener.class)`를 붙인다.
- **예외 응답**: 프로젝트 전역에서 동일한 에러 응답 구조(`ErrorCode` + `ErrorResponse`)를 쓴다. 도메인 서비스에서 즉흥적으로 다른 형태의 에러를 응답하지 않는다.
- **security**: 이메일-비밀번호 로그인에 더해 소셜 로그인(카카오/구글, `global/oauth` + `domain/user/service/OAuthLoginService`)도 구현되어 있다. 네이버는 아직 미구현(`OAuth2ClientConfig`에 `@Bean("NAVER")`만 추가하면 되는 구조). 이메일 자동 병합 정책은 `mieum_on_기획서_v1.md` §11.1 이슈#1 + `domain/user/CLAUDE.md` 참고 — provider가 이메일 인증을 보장하지 않으면 기존 계정에 자동 연결하지 않는다.
- 비밀번호는 반드시 해시(BCrypt 등)로 저장하고, 어떤 로그에도 access token/refresh token/password 원문을 출력하지 않는다 (루트 `CLAUDE.md` Security 규칙).

## build.gradle / 실행 환경

`spring-boot-starter-data-jpa`, PostgreSQL 드라이버, `spring-boot-starter-validation`, Lombok을 추가해뒀다. 테스트는 H2(`testRuntimeOnly`)로 컨텍스트를 띄운다 (`src/test/resources/application.yaml`).

- `src/main/resources/application.yaml`의 `spring.datasource`는 `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` 환경변수를 읽는다. 실제 값은 `.env`/배포 환경에만 두고 커밋하지 않는다.
- `spring.jpa.hibernate.ddl-auto: validate`로 안전하게 잡아뒀다 — Hibernate가 스키마를 자동으로 바꾸지 않는다. 실제 DB에는 마이그레이션 도구(Flyway/Liquibase 등)로 스키마를 만들어야 한다. **아직 마이그레이션 도구는 도입되어 있지 않다 — Entity를 실제 DB에 반영하기 전에 결정해야 한다.**
- `spring.jpa.open-in-view: false` — 트랜잭션 밖(뷰/직렬화 시점)에서 지연 로딩이 일어나지 않게 막아둔 것. 지연 로딩이 필요한 데이터는 Service 트랜잭션 안에서 미리 조회해서 DTO로 변환한다.
