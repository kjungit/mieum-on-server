# domain/user

회원 도메인. ERD v1 1장의 `USERS`, 2장의 `USER_OAUTH_ACCOUNTS`와 ERD에는 없는 `REFRESH_TOKENS`를 다룬다.

## 테이블

- **USERS**: `id`, `email`(UK), `password`, `nickname`, `status`(ACTIVE/WITHDRAWN), `role`(USER/ADMIN), `created_at`, `updated_at`, `withdrawn_at`(nullable)
- **USER_OAUTH_ACCOUNTS**: `id`, `user_id`(FK), `provider`(KAKAO/NAVER/GOOGLE), `provider_user_id`, `linked_at` — MVP 범위 밖, Phase 2~3에 실제 구현
- **REFRESH_TOKENS**: `id`, `user_id`(FK), `token_hash`(UK), `expires_at`, `created_at` — ERD v1에는 없는 신규 테이블(`V7`). 원문이 아니라 해시를 저장한다

## 결정된 사항 (`mieum_on_기획서_v1.md` §11.1)

- **탈퇴 처리 (이슈#2)**: 물리 삭제 금지. 탈퇴 시 `status = WITHDRAWN`, `withdrawn_at`만 기록하는 소프트 삭제. 연관된 `CHILDREN`/`CHILD_ALLERGIES`/`INTAKE_RECORDS` 등은 보관기간(기본 365일, `app.data-retention.withdrawn-user-days`) 경과 후 배치로 파기한다 — 파기 배치는 이 도메인이 아니라 최상위 `batch` 패키지(`WithdrawnUserPurgeJob`)가 여러 도메인을 순회하며 처리한다. 보관기간을 설정값으로 뺀 이유는 기획서가 최종 기간을 법률 검토 대상으로 남겨뒀기 때문이다.
- **만료 refresh 토큰**: 로그아웃하지 않은 사용자의 토큰은 만료돼도 남아 `REFRESH_TOKENS`가 계속 커진다. `batch`의 `ExpiredRefreshTokenCleanupJob`이 주기적으로 지운다.
- **소셜 로그인 계정 통합 (이슈#1)**: 소셜 로그인 이메일이 기존 `USERS.email`과 같으면 자동으로 같은 계정에 연결(`USER_OAUTH_ACCOUNTS`에 row 추가), 새 계정을 만들지 않는다. 실제 OAuth 연동 로직 작성 시 provider의 이메일 인증 여부를 함께 확인한다.

## 인증 API

| Method | Path | 인증 | 비고 |
|---|---|---|---|
| POST | `/api/auth/signup` | 불필요 | |
| POST | `/api/auth/login` | 불필요 | refresh 토큰을 저장소에 기록한다 |
| POST | `/api/auth/reissue` | 불필요 | 유효한 refresh 토큰 자체가 자격 증명. 재발급 시 **회전**(쓰던 토큰 즉시 폐기) |
| POST | `/api/auth/logout` | 불필요 | 저장소에서 삭제. 이미 없는 토큰이어도 성공(멱등) |
| DELETE | `/api/users/me` | 필요 | 소프트 삭제 + 해당 사용자의 refresh 토큰 전부 폐기 |

access 토큰에는 역할이 담긴다. 인가 판단에 요청마다 DB를 조회하지 않기 위해서이며, **역할을 바꿔도 access 토큰이 만료돼야 반영된다.**

## 관리자 계정

첫 관리자는 마이그레이션에 이메일을 박지 않고 운영 DB에서 직접 승격한다.

```sql
UPDATE users SET role = 'ADMIN' WHERE email = '<운영자 이메일>';
```

승격 후 **다시 로그인해야** 새 역할이 담긴 토큰을 받는다. ADMIN 전용 API 목록은 `global/security/SecurityConfig`를 참고한다.

## 컨벤션

- 비밀번호는 `PasswordEncoder`(BCrypt)로 해시 후 저장. 평문 저장/평문 비교 금지.
- `email`은 회원가입 시점에 유니크 검증(존재 여부 조회) 후 저장 — DB 유니크 제약과 애플리케이션 검증 둘 다 유지한다.
- 회원가입/로그인/탈퇴는 루트 `CLAUDE.md`가 테스트를 우선하라고 명시한 핵심 영역이다. Service 로직 작성 시 단위 테스트를 함께 작성한다 (성공 케이스뿐 아니라 이메일 중복, 탈퇴 계정 재로그인 시도 등 예외 케이스 포함).
