# domain/user

회원 도메인. ERD v1 1장의 `USERS`, 2장의 `USER_OAUTH_ACCOUNTS`를 다룬다.

## 테이블

- **USERS**: `id`, `email`(UK), `password`(nullable — OAuth 전용 계정은 없음), `nickname`, `status`(ACTIVE/WITHDRAWN), `created_at`, `updated_at`, `withdrawn_at`(nullable)
- **USER_OAUTH_ACCOUNTS**: `id`, `user_id`(FK), `provider`(KAKAO/GOOGLE 구현됨, NAVER 미구현), `provider_user_id`, `linked_at`

## 결정된 사항 (`mieum_on_기획서_v1.md` §11.1)

- **탈퇴 처리 (이슈#2)**: 물리 삭제 금지. 탈퇴 시 `status = WITHDRAWN`, `withdrawn_at`만 기록하는 소프트 삭제. 연관된 `CHILDREN`/`CHILD_ALLERGIES`/`INTAKE_RECORDS` 등도 1년간 비식별 보관 후 배치로 파기 — 파기 배치는 이 도메인이 아니라 별도 스케줄러에서 여러 도메인을 순회하며 처리한다.
- **소셜 로그인 계정 통합 (이슈#1, 구현됨)**: `OAuthLoginService`가 담당. provider가 이메일 인증됨을 보장하면(`OAuthUserInfo.emailVerified`) 기존 `USERS.email`과 같은 사람에 자동 연결(`USER_OAUTH_ACCOUNTS`에 row 추가), 없으면 신규 생성. 이메일 인증이 안 됐는데 같은 이메일의 기존 계정이 있으면 계정 탈취 방지를 위해 자동 연결하지 않고 거절한다(`DUPLICATE_EMAIL`).
- **웹뷰 기반 OAuth 흐름**: 프론트가 웹뷰로 provider 로그인 페이지를 띄우는 구조라, 서버는 Authorization Code 흐름 + 최종 딥링크 리다이렉트로 응답한다. JWT를 리다이렉트 URL에 직접 싣지 않고(웹뷰 네비게이션 히스토리에 남는 위험 회피), `global/oauth/OneTimeCodeStore`로 발급한 일회용 교환코드만 담아 앱이 `POST /api/auth/oauth/exchange`로 실제 토큰을 받는다. 자세한 흐름은 `AuthController`/`OAuthLoginService` 주석 참고.

## 컨벤션

- 비밀번호는 `PasswordEncoder`(BCrypt)로 해시 후 저장. 평문 저장/평문 비교 금지. OAuth 전용 계정은 `password`가 `null`이므로 `AuthService.login()`은 이 경우를 명시적으로 `INVALID_CREDENTIALS`로 막는다.
- `email`은 회원가입 시점에 유니크 검증(존재 여부 조회) 후 저장 — DB 유니크 제약과 애플리케이션 검증 둘 다 유지한다.
- 로그인/회원가입/탈퇴는 루트 `CLAUDE.md`가 테스트를 우선하라고 명시한 핵심 영역이다. Service 로직 작성 시 단위 테스트를 함께 작성한다 (성공 케이스뿐 아니라 이메일 중복, 탈퇴 계정 재로그인 시도 등 예외 케이스 포함).
