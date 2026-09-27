# domain/activity

사용자 활동 기록 도메인. ERD v1 2장의 `FAVORITES`, `RECENT_VIEWS`, `INTAKE_RECORDS`를 다룬다.

## 우선순위 — 먼저 읽을 것

이 도메인은 P0(MVP) 범위가 아니다 (`.docs/mieum_on_기능정의서_v2.md` 16장).

- **FAVORITES / RECENT_VIEWS (P1)**: 구현 완료. `FavoriteController`, `RecentViewController` 참고.
- **INTAKE_RECORDS (P2)**: Repository까지만 있다(`IntakeRecordRepository` — 탈퇴 회원 파기 배치가
  `deleteAllByChildIdIn`으로 사용 중). Service/Controller는 아직 없다. 착수 전에 기능정의서 P2
  범위를 먼저 확인한다.

## 테이블

- **FAVORITES** (P1): `id`, `user_id`(FK), `product_id`(FK), `created_at`
- **RECENT_VIEWS** (P1): `id`, `user_id`(FK), `product_id`(FK), `viewed_at`
- **INTAKE_RECORDS** (P2): `id`, `child_id`(FK), `product_id`(FK, nullable — 원재료 촬영 기반 기록도 가능), `meal_type`, `recorded_date`, `created_at`

## 참고

- `FAVORITES`/`RECENT_VIEWS`는 구조가 단순해 구현 난이도 대비 사용성이 높은 기능이다 (기능정의서 10~11장). P1 착수 시 우선순위를 높게 둘 만하다.
- `INTAKE_RECORDS`는 세 테이블 중 우선순위가 가장 낮다 (P2). "먹기 전에 확인한다"는 서비스 핵심 문제와 거리가 있다.
