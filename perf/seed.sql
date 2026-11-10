-- 성능 테스트용 데이터. 회원 1만 명 기준이며 각 테이블의 양과 근거는 perf/README.md에 있다.
-- 서버가 Flyway로 스키마와 성분 마스터(V5)를 만든 뒤에 실행한다. 로컬 성능 테스트 DB 전용이다.
--
--   psql -h localhost -p 55432 -U mieumon -d mieumon -f perf/seed.sql
--
-- 모든 회원의 비밀번호는 Perf1234! 이다. 이메일은 perf{n}@mieumon.test (n = 1..10000).

\set ON_ERROR_STOP on
\timing on

BEGIN;

SELECT setseed(0.42);

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ── 회원 10,000명 (2%는 탈퇴) ─────────────────────────────────────────
-- BCrypt는 일부러 느린 해시라 1만 번 계산하면 오래 걸린다 — 해시 하나를 모두가 공유한다.
INSERT INTO users (email, password, nickname, status, role, withdrawn_at, created_at, updated_at)
SELECT 'perf' || g || '@mieumon.test',
       h.v,
       '보호자' || g,
       CASE WHEN g % 50 = 0 THEN 'WITHDRAWN' ELSE 'ACTIVE' END,
       'USER',
       CASE WHEN g % 50 = 0 THEN now() - interval '30 days' END,
       now() - (random() * 365) * interval '1 day',
       now()
FROM generate_series(1, 10000) g,
     (SELECT crypt('Perf1234!', gen_salt('bf', 10)) AS v) h;

CREATE TEMP TABLE perf_users AS
SELECT id, row_number() OVER (ORDER BY id) AS n
FROM users WHERE email LIKE 'perf%@mieumon.test' AND status = 'ACTIVE';

-- ── 아이: 회원당 1명 50%, 2명 40%, 3명 10% (평균 1.6명) ──────────────────
INSERT INTO children (user_id, name, birth_date, gender, created_at, updated_at)
SELECT u.id,
       '아이' || k,
       current_date - (60 + floor(random() * 2100))::int,
       CASE WHEN random() < 0.5 THEN 'MALE' ELSE 'FEMALE' END,
       now(), now()
FROM perf_users u
CROSS JOIN LATERAL generate_series(1, CASE WHEN u.n % 10 < 5 THEN 1 WHEN u.n % 10 < 9 THEN 2 ELSE 3 END) k;

-- 아이의 30%가 알레르기 1~3종, 20%가 직접 지정한 주의 성분 1~2종
INSERT INTO child_allergies (child_id, ingredient_id, status, updated_at)
SELECT c.id, a.id, 'HAS', now()
FROM children c
CROSS JOIN LATERAL (
    SELECT id FROM ingredients WHERE type = 'ALLERGEN' AND c.id IS NOT NULL
    ORDER BY random() LIMIT 1 + (c.id % 3)
) a
WHERE c.id % 10 < 3;

INSERT INTO child_caution_ingredients (child_id, ingredient_id, created_at)
SELECT c.id, a.id, now()
FROM children c
CROSS JOIN LATERAL (
    SELECT id FROM ingredients WHERE type = 'ADDITIVE' AND c.id IS NOT NULL
    ORDER BY random() LIMIT 1 + (c.id % 2)
) a
WHERE c.id % 10 >= 8;

-- ── 제품 20,000개 ───────────────────────────────────────────────────
-- 제품 수는 회원 수와 무관한 카탈로그 크기다. 푸드QR로 영유아·어린이 식품을 꾸준히 가져온
-- 상태를 가정했다. 이름은 "브랜드 + 맛 + 종류"라 '사과', '쌀과자' 같은 검색어가 수백~천 건에 걸린다.
CREATE TEMP TABLE perf_vocab AS
SELECT
    ARRAY['미음베베','새싹키즈','꼬마셰프','아기곰','햇살맘','보리밭','초록숲','하늘별','꿈나무','도담도담',
          '토닥토닥','방긋','아이누리','봄날','바른먹거리','순한아이','튼튼이','쑥쑥','포근','다온',
          '이음','온새미로','해밀','라온','가온','나린','미리내','다솜','한별','늘봄'] AS brands,
    ARRAY['사과','배','바나나','딸기','블루베리','단호박','고구마','당근','시금치','브로콜리',
          '한우','닭가슴살','연어','현미','귀리','흑미','우유','치즈','요거트','망고'] AS flavors,
    ARRAY['쌀미음','소고기죽','채소죽','진밥','쌀과자','떡뻥','퍼프','쿠키','젤리','스틱',
          '주스','보리차','유산균음료','요거트','치즈','우유','과일퓨레','고구마퓨레','김','소스'] AS types,
    ARRAY['이유식','이유식','이유식','이유식','간식','간식','간식','간식','간식','간식',
          '음료','음료','음료','유제품','유제품','유제품','퓨레','퓨레','반찬','반찬'] AS categories,
    ARRAY['(주)미음푸드','새싹식품','꼬마식품(주)','곰돌이푸드','햇살식품','보리농산','초록식품','하늘푸드',
          '꿈나무식품','도담푸드','토닥식품','방긋푸드'] AS manufacturers;

INSERT INTO products (barcode, name, manufacturer, brand, category, image_url, source, external_id,
                      recommended_age_month, created_at, updated_at)
SELECT '880' || lpad(g::text, 10, '0'),
       v.brands[1 + (g % 30)] || ' ' || v.flavors[1 + ((g / 30) % 20)] || ' ' || v.types[1 + ((g / 600) % 20)]
           || CASE WHEN g > 12000 THEN ' ' || (1 + g % 3) || '단계' ELSE '' END,
       v.manufacturers[1 + (g % 12)],
       v.brands[1 + (g % 30)],
       v.categories[1 + ((g / 600) % 20)],
       NULL,
       CASE WHEN g % 3 = 0 THEN 'SELF' ELSE 'MFDS_API' END,
       CASE WHEN g % 3 = 0 THEN NULL ELSE 'FQ' || g END,
       (ARRAY[6, 9, 12, 18, 24, 36])[1 + (g % 6)],
       now() - (random() * 365) * interval '1 day',
       now()
FROM generate_series(1, 20000) g, perf_vocab v;

-- 제품당 원재료 8~16개 (평균 12개) — 성분 마스터 224개 중 무작위
INSERT INTO product_ingredients (product_id, ingredient_id, display_order)
SELECT p.id, i.id, i.ord
FROM products p
CROSS JOIN LATERAL (
    SELECT id, row_number() OVER () AS ord
    FROM (SELECT id FROM ingredients WHERE p.id IS NOT NULL ORDER BY random() LIMIT 8 + (p.id % 9)) s
) i;

INSERT INTO nutritions (product_id, basis, calories, carbohydrate, sugar, protein, fat, sodium,
                        total_content, total_content_unit)
SELECT id, 'PER_100G',
       50 + floor(random() * 450)::int,
       round((random() * 80)::numeric, 2),
       round((random() * 30)::numeric, 2),
       round((random() * 15)::numeric, 2),
       round((random() * 20)::numeric, 2),
       round((random() * 400)::numeric, 2),
       (ARRAY[20, 50, 100, 120, 200])[1 + (id % 5)], 'g'
FROM products;

CREATE TEMP TABLE perf_products AS
SELECT id, row_number() OVER (ORDER BY id) - 1 AS idx FROM products;
CREATE UNIQUE INDEX ON perf_products (idx);

-- ── 회원 활동 ──────────────────────────────────────────────────────
-- 인기 제품에 몰리도록 random()^2로 앞쪽 제품을 더 자주 고른다.

-- 즐겨찾기: 회원당 0~15개 (평균 약 7.5개)
INSERT INTO favorites (user_id, product_id, created_at)
SELECT u.id, pp.id, now() - (random() * 180) * interval '1 day'
FROM perf_users u
CROSS JOIN LATERAL (
    SELECT floor(power(random(), 2) * 20000)::int AS idx FROM generate_series(1, u.n % 16)
) k
JOIN perf_products pp ON pp.idx = k.idx
ON CONFLICT DO NOTHING;

-- 최근 본 제품: 회원당 0~79개 (평균 약 40개). 화면은 20개만 보여주지만 테이블에서 지우지 않아 계속 쌓인다.
INSERT INTO recent_views (user_id, product_id, viewed_at)
SELECT u.id, pp.id, now() - (random() * 90) * interval '1 day'
FROM perf_users u
CROSS JOIN LATERAL (
    SELECT floor(power(random(), 2) * 20000)::int AS idx FROM generate_series(1, u.n % 80)
) k
JOIN perf_products pp ON pp.idx = k.idx
ON CONFLICT DO NOTHING;

-- 원재료 촬영: 회원당 0~6건 (평균 3건), 촬영 1건당 인식된 원재료 10~20개
INSERT INTO raw_ingredient_scans (user_id, child_id, image_url, ocr_raw_text, matched_product_id, created_at)
SELECT u.id,
       (SELECT c.id FROM children c WHERE c.user_id = u.id ORDER BY c.id LIMIT 1),
       '/uploads/perf/' || u.id || '-' || k || '.jpg',
       '원재료명: 쌀가루, 사과퓨레, 바나나, 정제수, 비타민C',
       CASE WHEN random() < 0.2 THEN (SELECT pp.id FROM perf_products pp WHERE pp.idx = (u.n * 31 + k) % 20000) END,
       now() - (random() * 120) * interval '1 day'
FROM perf_users u
CROSS JOIN LATERAL generate_series(1, u.n % 7) k;

INSERT INTO raw_ingredient_scan_items (raw_ingredient_scan_id, raw_text, ingredient_id, match_status, display_order)
SELECT s.id,
       COALESCE(i.name, '알수없는원재료'),
       CASE WHEN random() < 0.9 THEN i.id END,
       'MATCHED',
       i.ord
FROM raw_ingredient_scans s
CROSS JOIN LATERAL (
    SELECT id, name, row_number() OVER () AS ord
    FROM (SELECT id, name FROM ingredients WHERE s.id IS NOT NULL ORDER BY random() LIMIT 10 + (s.id % 11)) x
) i;
UPDATE raw_ingredient_scan_items SET match_status = 'UNMATCHED' WHERE ingredient_id IS NULL;

-- 로그인 세션: 활성 회원당 refresh 토큰 1개
INSERT INTO refresh_tokens (user_id, token_hash, expires_at, created_at)
SELECT id, encode(digest('perf-refresh-' || id, 'sha256'), 'hex'), now() + interval '14 days', now()
FROM perf_users;

COMMIT;

ANALYZE;

SELECT 'users' AS t, count(*) FROM users
UNION ALL SELECT 'children', count(*) FROM children
UNION ALL SELECT 'child_allergies', count(*) FROM child_allergies
UNION ALL SELECT 'child_caution_ingredients', count(*) FROM child_caution_ingredients
UNION ALL SELECT 'products', count(*) FROM products
UNION ALL SELECT 'product_ingredients', count(*) FROM product_ingredients
UNION ALL SELECT 'nutritions', count(*) FROM nutritions
UNION ALL SELECT 'favorites', count(*) FROM favorites
UNION ALL SELECT 'recent_views', count(*) FROM recent_views
UNION ALL SELECT 'raw_ingredient_scans', count(*) FROM raw_ingredient_scans
UNION ALL SELECT 'raw_ingredient_scan_items', count(*) FROM raw_ingredient_scan_items
UNION ALL SELECT 'refresh_tokens', count(*) FROM refresh_tokens;
