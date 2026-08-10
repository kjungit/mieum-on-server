# global 패키지

특정 도메인에 속하지 않는 공통 인프라 코드를 둔다. 도메인 로직은 절대 여기 두지 않는다 (도메인 로직은 `domain/*` 참고).

## 구조

```text
global/
├── config/       JPA, Swagger/OpenAPI, CORS 등 설정 클래스
├── exception/    GlobalExceptionHandler(@RestControllerAdvice), 커스텀 예외, ErrorCode, ErrorResponse
├── common/       BaseEntity, 공통 API 응답 래퍼, 공통 유틸
└── security/     인증/인가 (MVP 범위 밖 — 실제 로그인 구현 시점에 추가)
```

## 규칙

- **BaseEntity**: `created_at`/`updated_at`을 갖는 테이블(`USERS`, `CHILDREN`, `PRODUCTS`, `INGREDIENTS` 등 ERD 대부분의 테이블)은 `@MappedSuperclass` 형태의 공통 상위 클래스를 상속해서 중복 선언하지 않는다.
- **예외 응답**: 프로젝트 전역에서 동일한 에러 응답 구조(`ErrorCode` + `ErrorResponse`)를 쓴다. 도메인 서비스에서 즉흥적으로 다른 형태의 에러를 응답하지 않는다.
- **security**: 현재 MVP는 일반 회원가입/이메일-비밀번호 로그인만 대상이다. 소셜 로그인(카카오/네이버/구글) 관련 코드는 지금 단계에서 미리 만들지 않는다 — `mieum_on_기획서_v1.md` §11.1 이슈#1에 정책(이메일 기준 자동 병합)만 정해져 있고 실제 구현은 Phase 2~3.
- 비밀번호는 반드시 해시(BCrypt 등)로 저장하고, 어떤 로그에도 access token/refresh token/password 원문을 출력하지 않는다 (루트 `CLAUDE.md` Security 규칙).

## build.gradle 관련 TODO

JPA 작업을 시작하기 전에 아래 의존성이 `build.gradle`에 필요하다. 아직 추가되어 있지 않으니 Entity 작성 착수 시점에 함께 추가한다.

- `spring-boot-starter-data-jpa`
- DB 드라이버 (PostgreSQL — `mieum_on_기획서_v1.md` 5장 기술스택 참고)
- `spring-boot-starter-validation` (Request DTO 검증용)
