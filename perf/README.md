# 로컬 성능 테스트

회원 1만 명 규모의 데이터를 넣고, 앱 사용 흐름을 흉내 내는 부하를 걸어 응답 시간과 병목을 확인한다.
운영의 소형 인스턴스를 가정해 서버와 DB를 각각 CPU 2개, 메모리 2GB로 제한한다.

## 실행

준비물: Docker, [k6](https://k6.io) (`brew install k6`), Python 3.

```bash
cd perf
docker compose up -d --build --wait          # DB + 서버. 서버가 기동하며 Flyway 마이그레이션 적용
until curl -sf localhost:18080/actuator/health; do sleep 2; done
docker compose exec -T db psql -U mieumon -d mieumon -f - < seed.sql   # 약 20초
cd ..

k6 run -e PROFILE=smoke perf/k6/load.js                       # 1명, 30초 — 흐름이 끝까지 도는지 확인
k6 run --summary-export perf-results/summary.json perf/k6/load.js   # 본 테스트, 약 8분 30초
python3 perf/summarize.py perf-results/summary.json           # 단계×엔드포인트 표

# 어떤 쿼리가 시간을 썼는지 (테스트 전에 SELECT pg_stat_statements_reset(); 로 초기화)
docker compose -f perf/docker-compose.yml exec db psql -U mieumon -d mieumon -c \
  "CREATE EXTENSION IF NOT EXISTS pg_stat_statements;
   SELECT calls, round(total_exec_time) total_ms, round(mean_exec_time::numeric, 2) mean_ms, left(query, 120)
   FROM pg_stat_statements ORDER BY total_exec_time DESC LIMIT 15;"

docker compose -f perf/docker-compose.yml down -v              # 정리 (데이터까지 삭제)
```

시드를 다시 넣으려면 `down -v`로 DB를 지우고 처음부터 실행한다. `seed.sql`은 빈 DB를 가정한다.

## 데이터 (seed.sql)

회원 1만 명에서 출발해 서비스 특성상 그럴듯한 비율로 나머지를 정했다. 실제 사용 데이터가 쌓이면 비율을 바꾼다.

| 테이블 | 행 수 | 근거 |
| --- | --- | --- |
| users | 10,000 | 2%(200명)는 탈퇴 상태 |
| children | 약 15,700 | 회원당 1명 50%, 2명 40%, 3명 10% |
| child_allergies | 약 9,400 | 아이의 30%가 알레르기 1~3종 |
| child_caution_ingredients | 약 4,700 | 아이의 20%가 주의 성분 1~2종 지정 |
| products | 20,000 | 회원 수와 무관한 카탈로그. 푸드QR로 영유아·어린이 식품을 꾸준히 가져온 상태 가정 |
| product_ingredients | 약 240,000 | 제품당 원재료 8~16개 |
| nutritions | 20,000 | 제품당 1개 |
| favorites | 약 73,000 | 회원당 0~15개, 인기 제품 쏠림 |
| recent_views | 약 385,000 | 회원당 0~79개. 화면은 20개만 보여주지만 지우지 않아 계속 쌓임 |
| raw_ingredient_scans | 약 29,000 | 회원당 0~6건 |
| raw_ingredient_scan_items | 약 440,000 | 촬영 1건당 원재료 10~20개 |
| refresh_tokens | 약 9,800 | 활성 회원당 1개 |

- 로그인: `perf{n}@mieumon.test` / `Perf1234!` (n = 1..10000, 50의 배수는 탈퇴 회원)
- 제품 이름은 "브랜드 + 맛 + 종류"(예: `아기곰 사과 쌀과자`)라서 `사과`, `쌀과자` 같은 검색어가 수백~천여 건에 걸린다.
- 넣지 않은 것: 섭취 기록(조회 API 없음), AI 설명·챗봇 데이터(외부 키 필요), 소셜 로그인 계정.

## 시나리오 (k6/load.js)

가상 사용자 한 명이 한 번 반복할 때 앱을 한 번 열어 쓰는 흐름을 따라간다. 단계 사이에 1~3초 쉰다.

1. 로그인(가상 사용자마다 최초 1회, 토큰 재사용)
2. 홈: 내 정보, 아이 목록, 카테고리, 최근 본 제품
3. 검색: 80%는 키워드, 20%는 카테고리
4. 결과 상위 20개 중 하나 선택 → 제품 상세, 분석, 최근 본 제품 기록
5. 30% 대체 제품 추천, 20% 제품 3개 비교, 10% 즐겨찾기 추가·삭제
6. 30% 즐겨찾기 목록, 20% 원재료 촬영 목록 → 촬영 결과 분석

부하 단계는 동시 사용자 50 → 100 → 200명이고 각 단계를 2분 유지한다. 회원 1만 명 중 하루 30%가 쓰고, 그중 5~7%가 같은 순간에 앱을 보고 있다고 가정하면 평시 약 150~200명이다. 집계는 각 단계의 유지 구간만 한다.

합격 기준: 실패율 1% 미만, 단계별 전체 p95 800ms 미만.

외부 API(푸드QR, OCR, OpenAI)는 꺼진 상태로 실행한다. 사진 업로드와 AI 설명은 측정하지 않는다.

## 결과 (2026-11-03, MacBook Pro / Docker, 서버·DB 각 CPU 2개·메모리 2GB)

> 측정 당시 `dev`에는 slice 페이징(#42)이 없었다. 아래 권고는 이후 모두 반영됐다 — #42와 마이그레이션 V17(`COLLATE "C"` + `(name, id)` 인덱스)이 2026-11-04 `dev`에 머지됐고, 카테고리 목록 캐시(#50)와 검색 앞 3페이지 캐시(#51)도 들어갔다. 지금 `dev`는 "#42 + 마이그레이션" 열과 같거나 더 좋다고 보면 된다. 재측정은 같은 절차로 한다.

### 요약

- 지금 `dev`(+ 검색 버그 수정 #47)는 **동시 사용자 400명까지 p95 20ms 수준**이다. 예상 평시 부하(150~200명)의 약 2배 여유가 있다.
- 800명에서는 DB CPU가 2코어를 다 쓰면서(약 200%) 모든 API가 함께 느려진다(전체 p95 982ms). 원인은 페이징 없는 제품 검색이다. 검색 한 번에 평균 1,300행을 읽고 반환하며, DB 시간의 약 68%를 쓴다.
- **slice 페이징 PR(#42)을 그대로 머지하면 오히려 크게 느려진다.** 400명에서 p95가 2.3초다. `ORDER BY name, id LIMIT 21`이 인덱스 없이 한글 이름을 DB 로캘(en_US) 규칙으로 정렬하기 때문이다.
- #42에 아래 마이그레이션을 더하면 **800명 p95 12ms, 1,200명 p95 610ms**까지 버틴다.

```sql
-- V17__add_products_name_index.sql로 머지됨 (2026-11-04)
-- 한글 음절은 유니코드에서 가나다순이라 "C" 정렬로도 한글 순서는 같다. 영문은 대문자가 앞에 온다.
ALTER TABLE products ALTER COLUMN name TYPE VARCHAR(255) COLLATE "C";
CREATE INDEX idx_products_name_id ON products (name, id);
```

### 단계별 전체 p95 (ms)

| 동시 사용자 | dev | #42 그대로 | #42 + 마이그레이션 |
| --- | --- | --- | --- |
| 50 | 22 | - | - |
| 100 | 20 | - | - |
| 200 | 20 | - | - |
| 400 | 20 | 2,344 | 13 |
| 800 | 982 | 6,715 | 12 |
| 1,200 | 2,105 | 7,490 | 610 |

모든 실행에서 예상치 못한 응답(에러)은 0건이었다. 로그인은 가상 사용자가 늘어나는 순간에만 몰려서 표본이 적다(BCrypt 한 번 약 80ms).

### dev에서 확인한 것

- 검색 응답 크기: `사과` 1,019건(193KB), `간식` 카테고리 7,200건(1.36MB), 조건 없이 호출하면 2만 건(3.8MB). 모바일 데이터와 화면 렌더링에도 부담이다.
- 카테고리 집계(`GET /api/products/categories`)는 홈 화면마다 제품 전체를 GROUP BY한다. 부하가 걸리면 호출당 약 7ms가 걸리고, #42 + 마이그레이션 이후에는 DB 시간의 두 번째로 큰 비중이다. 값이 거의 바뀌지 않으니 캐시 대상이다. → #50에서 10분 인메모리 캐시로 반영했다(`CacheConfig`).
- 대체 제품 추천은 후보 최대 20개를 하나씩 상세 조회한다(제품마다 원재료·영양 쿼리, N+1). 쿼리 하나는 0.01ms라 지금은 문제가 아니지만, 후보 수를 늘리면 먼저 커진다.
- 키워드 검색은 `LIKE '%키워드%'`라서 #42 이후에도 전체 스캔이다(부하 상태에서 호출당 약 19ms). #51에서 앞 3페이지를 5분 캐시해 반복 검색은 DB를 타지 않는다. 제품이 10만 건을 넘으면 검색 전용 인덱스(pg_trgm 등)나 검색 엔진을 검토한다. pg_trgm은 3글자 미만 검색어(`사과`)에는 인덱스를 쓰지 못한다.
- 서버 메모리는 1,200명에서도 약 860MB로 2GB 제한 안이다. 병목은 계속 DB CPU였다.
