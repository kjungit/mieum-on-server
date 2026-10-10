# batch 패키지

주기적으로 도는 데이터 수명주기 작업. `domain`도 `global`도 아닌 별도 최상위 패키지인 이유는 두 가지다.

- `domain/user/CLAUDE.md`가 **"파기 배치는 이 도메인이 아니라 별도 스케줄러에서 여러 도메인을 순회하며 처리한다"** 고 못박아 뒀다.
- `global/CLAUDE.md`는 **"도메인 로직은 절대 여기 두지 않는다"** 고 못박아 뒀는데, "어떤 테이블의 무엇을 지울지"는 도메인 지식이다.

## 작업 목록

| 클래스 | 기본 주기 | 하는 일 |
|---|---|---|
| `ExpiredRefreshTokenCleanupJob` | 매일 04:10 KST | 만료된 `refresh_tokens` 행 삭제 |
| `WithdrawnUserPurgeJob` | 매일 04:30 KST | 보관기간이 지난 탈퇴 회원의 개인정보 물리 삭제 |
| `FoodQrCatalogSyncJob` | 매일 05:00 KST | 푸드QR 목록을 자체 DB와 맞춤(새 제품·바뀐 제품만 상세 조회). `foodqr.vendor=portal`일 때만 등록 |

주기는 `app.batch.*-cron`으로, 보관기간은 `app.data-retention.withdrawn-user-days`로, 푸드QR 동기화의 실행당 상세 조회 상한은 `app.foodqr-sync.max-products-per-run`으로 바꾼다.

## 규칙

- **스케줄 트리거와 트랜잭션 경계를 다른 클래스로 나눈다.** `@Scheduled` 메서드가 같은 클래스의 `@Transactional` 메서드를 호출하면 프록시를 거치지 않아 트랜잭션이 걸리지 않는다. 그래서 `...Job`(트리거)과 `...Cleaner`/`...Purger`(트랜잭션)를 분리했다.
- **대상 조회는 트랜잭션 밖에서, 삭제는 건별 트랜잭션으로.** 한 건이 실패해도 나머지가 함께 롤백되지 않아야 한다. 실패한 건은 상태가 그대로라 다음 실행에서 다시 대상이 된다.
- **로그에 개인정보를 남기지 않는다.** 실패를 기록할 때도 이메일·닉네임이 아니라 `userId`만 남긴다 (루트 `CLAUDE.md` Security 규칙).
- **FK 순서를 지켜 삭제한다.** `raw_ingredient_scans`가 `child_id`도 참조하므로 아이보다 먼저 지워야 한다. `user_oauth_accounts`도 `user_id`에 FK가 있어 `users` 행을 지우기 전에 함께 지워야 한다. 반대로 `chat_answer_cache`는 FK가 없어(V10) 안 지워도 삭제가 실패하지 않지만, 개인화 답변이 남으므로 명시적으로 지운다. 순서는 `WithdrawnUserPurger` 주석 참고.
- **DB 밖의 데이터도 함께 지우되, 트랜잭션이 커밋된 뒤에 지운다.** 업로드된 원재료 사진은 `ImageStorage.delete`로 지운다 — 행만 지우고 파일을 남기면 파기가 되지 않는다. 반대로 트랜잭션이 커밋되기 전에(즉 `WithdrawnUserPurger.purge()` 안에서) 파일부터 지우면, 그 트랜잭션이 나중에 실패해도 파일은 되돌릴 수 없다. 그래서 `purge()`는 지울 이미지 URL 목록만 반환하고, 실제 파일 삭제는 `purge()`가 예외 없이 반환된(커밋된) 뒤 `WithdrawnUserPurgeJob`이 한다.

## 다중 인스턴스 주의

Spring의 `@Scheduled`는 인스턴스마다 독립적으로 돈다. 서버를 2대 이상 띄우면 같은 배치가 중복 실행되므로, 그때는 한 대에서만 `app.batch.enabled=true`로 두거나 분산 락(ShedLock 등)을 도입해야 한다. 지금은 단일 인스턴스 전제다.

## 테스트

`@Scheduled`가 실제로 도는 걸 기다리지 않는다. 테스트 프로파일은 `app.batch.enabled=false`로 스케줄 등록 자체를 끄고, 테스트가 `purgeExpired(now)`/`deleteExpired(now)`를 직접 호출해 검증한다. 시각을 인자로 받게 설계한 이유가 이것이다.

개인정보를 되돌릴 수 없게 지우는 코드이므로, **"지워야 할 것을 지우는지"보다 "지우면 안 되는 것을 건드리지 않는지"를 더 촘촘히 검증한다** — 활성 회원, 보관기간이 아직 안 지난 탈퇴 회원, 다른 회원의 데이터.
