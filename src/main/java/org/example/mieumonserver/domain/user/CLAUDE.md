# domain/user

회원 도메인. ERD v1 1장의 `USERS`, 2장의 `USER_OAUTH_ACCOUNTS`와 ERD에는 없는 `REFRESH_TOKENS`를 다룬다.

## 테이블

- **USERS**: `id`, `email`(UK), `password`(nullable — OAuth 전용 계정은 없음), `nickname`, `status`(ACTIVE/WITHDRAWN), `role`(USER/ADMIN), `created_at`, `updated_at`, `withdrawn_at`(nullable)
- **USER_OAUTH_ACCOUNTS**: `id`, `user_id`(FK), `provider`(KAKAO/GOOGLE 흐름 구현됨 — 실제 벤더 클라이언트는 키 미확보로 `NotConfiguredOAuth2Client`, NAVER 미구현), `provider_user_id`, `linked_at`
- **REFRESH_TOKENS**: `id`, `user_id`(FK), `token_hash`(UK), `expires_at`, `created_at` — ERD v1에는 없는 신규 테이블(`V12`). 원문이 아니라 해시를 저장한다

## 결정된 사항 (`.docs/mieum_on_기획서_v1.md` §11.1)

- **탈퇴 처리 (이슈#2)**: 물리 삭제 금지. 탈퇴 시 `status = WITHDRAWN`, `withdrawn_at`을 기록하는 소프트 삭제(행은 남기되 이메일 등은 바로 비식별화 — 이슈#13). 연관된 `CHILDREN`/`CHILD_ALLERGIES`/`INTAKE_RECORDS` 등은 보관기간(기본 365일, `app.data-retention.withdrawn-user-days`) 경과 후 배치로 파기한다 — 파기 배치는 이 도메인이 아니라 최상위 `batch` 패키지(`WithdrawnUserPurgeJob`)가 여러 도메인을 순회하며 처리한다. 보관기간을 설정값으로 뺀 이유는 기획서가 최종 기간을 법률 검토 대상으로 남겨뒀기 때문이다.
- **탈퇴 즉시 비식별화·재가입 허용 (이슈#13)**: 탈퇴하는 순간 `email`을 `withdrawn:{id}`로, `nickname`을 `탈퇴회원`으로 바꾸고 `password`를 지우며(`User.withdraw()`), `USER_OAUTH_ACCOUNTS`를 지운다(`UserService.withdraw()`). 그래서 같은 이메일·소셜 계정으로 바로 다시 가입할 수 있고, 새 계정은 이전 기록과 이어지지 않는다. 대체 이메일에는 `@`가 없어 회원가입 검증(`@Email`)을 통과할 수 없으므로 실제 이메일과 UNIQUE 충돌이 나지 않는다. 이 결정 전에 탈퇴한 계정은 `V15`가 같은 상태로 맞췄다.
- **만료 refresh 토큰**: 로그아웃하지 않은 사용자의 토큰은 만료돼도 남아 `REFRESH_TOKENS`가 계속 커진다. `batch`의 `ExpiredRefreshTokenCleanupJob`이 주기적으로 지운다.
- **소셜 로그인 계정 통합 (이슈#1, 구현됨)**: `OAuthLoginService`가 담당. provider가 이메일 인증됨을 보장하면(`OAuthUserInfo.emailVerified`) 기존 `USERS.email`과 같은 사람에 자동 연결(`USER_OAUTH_ACCOUNTS`에 row 추가), 없으면 신규 생성. 이메일 인증이 안 됐는데 같은 이메일의 기존 계정이 있으면 계정 탈취 방지를 위해 자동 연결하지 않고 거절한다(`DUPLICATE_EMAIL`).
- **웹뷰 기반 OAuth 흐름**: 프론트가 웹뷰로 provider 로그인 페이지를 띄우는 구조라, 서버는 Authorization Code 흐름 + 최종 딥링크 리다이렉트로 응답한다. JWT를 리다이렉트 URL에 직접 싣지 않고(웹뷰 네비게이션 히스토리에 남는 위험 회피), `global/oauth/OneTimeCodeStore`로 발급한 일회용 교환코드만 담아 앱이 `POST /api/auth/oauth/exchange`로 실제 토큰을 받는다. 자세한 흐름은 `AuthController`/`OAuthLoginService` 주석 참고.

## 인증 API

| Method | Path | 인증 | 비고 |
|---|---|---|---|
| POST | `/api/auth/signup` | 불필요 | |
| POST | `/api/auth/login` | 불필요 | refresh 토큰을 저장소에 기록한다 |
| POST | `/api/auth/reissue` | 불필요 | 유효한 refresh 토큰 자체가 자격 증명. 재발급 시 **회전**(쓰던 토큰 즉시 폐기) |
| POST | `/api/auth/logout` | 불필요 | 저장소에서 삭제. 이미 없는 토큰이어도 성공(멱등) |
| GET | `/api/auth/oauth/{provider}/authorize-url` | 불필요 | provider 인가 URL + CSRF state 발급 |
| GET | `/api/auth/oauth/{provider}/callback` | 불필요 | state 검증 → 계정 연결/생성 → 일회용 교환코드를 담아 앱 딥링크로 리다이렉트 |
| POST | `/api/auth/oauth/exchange` | 불필요 | 교환코드로 JWT 발급(`AuthService.issueTokens` 재사용 — refresh 토큰 저장 포함) |
| GET | `/api/users/me` | 필요 | 내 정보(`hasPassword`, 연동된 소셜 provider 포함). 비밀번호 해시는 내려주지 않는다 |
| PATCH | `/api/users/me` | 필요 | 닉네임 변경 |
| PATCH | `/api/users/me/password` | 필요 | 현재 비밀번호 확인 후 변경. 해당 사용자의 refresh 토큰을 전부 폐기하고 **이 기기에는 새 토큰을 발급**해 돌려준다. 소셜 전용 계정은 `PASSWORD_NOT_SET`(400) |
| DELETE | `/api/users/me` | 필요 | 소프트 삭제 + 이메일·닉네임·비밀번호 비식별화 + 해당 사용자의 refresh 토큰과 소셜 연동 전부 삭제 |

- `/api/users/me*`는 탈퇴한 계정이면 `WITHDRAWN_USER`(403)다 — 탈퇴해도 이미 나간 access 토큰은 만료까지 유효하기 때문이다.
- **현재 비밀번호 불일치는 401이 아니라 400(`INVALID_CURRENT_PASSWORD`, U007)이다.** 웹 클라이언트(`mieum-on-web/src/lib/api.ts`)는 401을 세션 만료로 보고 강제 로그아웃시킨다. 인증된 사용자의 입력 오류에 401을 쓰지 않는다.

access 토큰에는 역할이 담긴다. 인가 판단에 요청마다 DB를 조회하지 않기 위해서이며, **역할을 바꿔도 access 토큰이 만료돼야 반영된다.**

## 관리자 계정

첫 관리자는 마이그레이션에 이메일을 박지 않고 운영 DB에서 직접 승격한다.

```sql
UPDATE users SET role = 'ADMIN' WHERE email = '<운영자 이메일>';
```

승격 후 **다시 로그인해야** 새 역할이 담긴 토큰을 받는다. ADMIN 전용 API 목록은 `global/security/SecurityConfig`를 참고한다.

## 컨벤션

- **트랜잭션**: Service 클래스 레벨이 `@Transactional(readOnly = true)`다. 다른 빈의 쓰기 메서드(`AuthService.issueTokens` 등)를 호출하는 메서드는 **호출하는 쪽에서** `@Transactional`을 붙여야 한다 — 안 그러면 기본 전파(REQUIRED)로 readOnly 트랜잭션에 합류해 PostgreSQL이 INSERT를 거부한다(H2는 거부하지 않아 테스트에서 안 보일 수 있다).
- 비밀번호는 `PasswordEncoder`(BCrypt)로 해시 후 저장. 평문 저장/평문 비교 금지. OAuth 전용 계정은 `password`가 `null`이므로 `AuthService.login()`은 이 경우를 명시적으로 `INVALID_CREDENTIALS`로 막는다.
- `email`은 회원가입 시점에 유니크 검증(존재 여부 조회) 후 저장 — DB 유니크 제약과 애플리케이션 검증 둘 다 유지한다.
- **회원가입은 생년월일을 받는다(`SignUpRequest.birthDate`)** — 두 가지 용도다. (1) 가입과 함께 본인(`SELF`) 프로필을 만든다(`domain/child`). 이름은 닉네임이고 나중에 프로필에서 고친다. 아이가 없는 사용자도 가입 직후 바로 분석을 받게 하려는 것이다. (2) 만 14세 미만은 가입을 거부한다(개인정보 보호법 제22조의2 — 법정대리인 동의 절차가 없다). `USERS`에는 생년월일을 저장하지 않는다 — 프로필이 가진다.
- 회원가입/로그인/탈퇴는 루트 `CLAUDE.md`가 테스트를 우선하라고 명시한 핵심 영역이다. Service 로직 작성 시 단위 테스트를 함께 작성한다 (성공 케이스뿐 아니라 이메일 중복, 탈퇴 계정 재로그인 시도 등 예외 케이스 포함).
