-- 영양(나트륨·당류) 임계치.
--
-- ingredient_rules에 넣지 않고 별도 테이블로 둔다. ingredient_rules는 ingredient_id가 NOT NULL이라
-- 반드시 특정 성분에 매달려야 하는데, "이 제품의 나트륨이 기준을 넘는다"는 판정은 원재료 목록이
-- 아니라 제품의 영양성분(nutritions)을 보고 내리는 것이라 걸 성분이 없다.
--
-- V5 주석에 "출처를 확보하면 별도 마이그레이션으로 추가한다"고 적어둔 그 마이그레이션이다.
-- 모든 행은 출처(source_org/source_title/source_url)를 필수로 가진다 — 근거를 함께 보여줄 수 없는
-- 임계치는 넣지 않는다(domain/ingredient/CLAUDE.md).
--
-- basis는 임계치의 분모다. 제품 영양정보(nutritions.basis)가 PER_100G일 수도 PER_SERVING일 수도
-- 있어서, 분모가 맞지 않는 임계치는 비교 자체를 건너뛴다. PER_100KCAL은 nutrient/calories 비율이라
-- 제품이 어느 basis든 계산할 수 있다.

CREATE TABLE nutrition_thresholds (
    id BIGSERIAL PRIMARY KEY,
    nutrient VARCHAR(20) NOT NULL,
    basis VARCHAR(20) NOT NULL,
    min_age_month INTEGER NOT NULL,
    max_age_month INTEGER,
    threshold_value NUMERIC(8, 2) NOT NULL,
    severity VARCHAR(10) NOT NULL,
    source_org VARCHAR(255) NOT NULL,
    source_title VARCHAR(255) NOT NULL,
    source_url VARCHAR(500),
    description TEXT NOT NULL
);

-- 적용 연령은 [min_age_month, max_age_month) 반개구간이다. max_age_month가 NULL이면 상한이 없다.
CREATE INDEX idx_nutrition_thresholds_age ON nutrition_thresholds(min_age_month, max_age_month);

-- ── 36개월 미만: WHO 유럽 이유보충식 영양 프로파일 모델(2019) ────────────────
--
-- 이 모델은 6~36개월 이유보충식(commercially produced complementary foods)을 대상으로 한다.
-- 6개월 미만은 이유보충식 자체를 권장하지 않는 구간이라 별도 기준이 없어, 같은 값을 그대로
-- 적용한다(더 느슨하게 둘 이유가 없다). severity는 전부 YELLOW다 — 이 수치는 "홍보에 부적합"
-- 판정 기준이지 안전 상한이 아니므로 RED(알레르기·연령)와 같은 무게로 다루지 않는다.

INSERT INTO nutrition_thresholds
    (nutrient, basis, min_age_month, max_age_month, threshold_value, severity, source_org, source_title, source_url, description)
VALUES
    ('SODIUM', 'PER_100KCAL', 0, 36, 50.00, 'YELLOW',
     'WHO Regional Office for Europe',
     'Ending inappropriate promotion of commercially available complementary foods for infants and young children between 6 and 36 months in Europe (2019)',
     'https://www.who.int/europe/publications/i/item/WHO-EURO-2019-3596-43355-60849',
     '열량 100kcal당 나트륨 50mg을 넘습니다. 36개월 미만 아이가 먹는 이유보충식에 권장되는 상한입니다.'),

    ('SODIUM', 'PER_100G', 0, 36, 50.00, 'YELLOW',
     'WHO Regional Office for Europe',
     'Ending inappropriate promotion of commercially available complementary foods for infants and young children between 6 and 36 months in Europe (2019)',
     'https://www.who.int/europe/publications/i/item/WHO-EURO-2019-3596-43355-60849',
     '100g당 나트륨 50mg을 넘습니다. 36개월 미만 아이가 먹는 이유보충식에 권장되는 상한입니다.'),

    -- 원문 기준은 "총당류에서 오는 열량이 전체 열량의 15% 이상". 당류 1g = 4kcal이므로
    -- 100kcal의 15%인 15kcal는 당류 3.75g에 해당한다. 비교식을 하나로 유지하려고 환산해서 넣는다.
    ('SUGAR', 'PER_100KCAL', 0, 36, 3.75, 'YELLOW',
     'WHO Regional Office for Europe',
     'Ending inappropriate promotion of commercially available complementary foods for infants and young children between 6 and 36 months in Europe (2019)',
     'https://www.who.int/europe/publications/i/item/WHO-EURO-2019-3596-43355-60849',
     '총당류가 전체 열량의 15%(100kcal당 3.75g)를 넘습니다. 36개월 미만에는 첨가당을 피하도록 권고합니다.'),

-- ── 36개월 이상: 식약처 고열량·저영양 식품 영양성분 기준 ─────────────────────
--
-- 「어린이 식생활안전관리 특별법」 제8조에 따른 식약처 고시. 1회 제공량 기준이라 제품 영양정보가
-- PER_SERVING일 때만 비교한다. 고시는 간식용/식사대용을 나눠 기준이 다른데 제품 데이터에
-- 그 구분이 없어, 각 영양소마다 해당 구분이 실제로 정하고 있는 값을 쓴다(당류는 간식용,
-- 나트륨은 식사대용 — 고시가 그쪽에만 값을 두고 있다). description에 그 사실을 적어 사용자가
-- 어떤 기준과 비교됐는지 알 수 있게 한다.

    ('SUGAR', 'PER_SERVING', 36, NULL, 17.00, 'YELLOW',
     '식품의약품안전처',
     '고열량·저영양 식품 영양성분 기준 (간식용 식품)',
     'https://www.foodsafetykorea.go.kr/hilow/content/view.do?contentKey=1',
     '1회 제공량당 당류가 17g을 넘습니다. 식약처가 간식용 식품을 고열량·저영양으로 분류하는 기준입니다.'),

    ('SODIUM', 'PER_SERVING', 36, NULL, 600.00, 'YELLOW',
     '식품의약품안전처',
     '고열량·저영양 식품 영양성분 기준 (식사대용 식품)',
     'https://www.foodsafetykorea.go.kr/hilow/content/view.do?contentKey=1',
     '1회 제공량당 나트륨이 600mg을 넘습니다. 식약처가 식사대용 식품을 고열량·저영양으로 분류하는 기준입니다.');
