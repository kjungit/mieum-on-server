-- 서비스 대상을 "영유아 부모"에서 "본인·가족이 먹는 것을 확인하려는 모든 사용자"로 넓힌다(기획서 v1 §1 변경).
--
-- 1) children.relation_type — 프로필이 계정 주인과 어떤 관계인지(SELF/CHILD/FAMILY). 기존 행은 모두 아이다.
--    분석 규칙은 이 값이 아니라 생년월일로 갈린다. 본인(SELF) 프로필은 회원당 하나다.
--    컬럼명을 relation이 아니라 relation_type으로 둔 건 SQL 예약어와의 충돌을 피하려는 것이다.
ALTER TABLE children ADD COLUMN relation_type VARCHAR(10) NOT NULL DEFAULT 'CHILD';
ALTER TABLE children ALTER COLUMN relation_type DROP DEFAULT;
CREATE UNIQUE INDEX uk_children_user_self ON children (user_id) WHERE relation_type = 'SELF';

-- 2) 성인 영양 임계치.
--
-- V13의 36개월 이상 행은 「어린이 식생활안전관리 특별법」의 고열량·저영양 기준이다. 이 법의 "어린이"는
-- 18세 미만이라(제2조) 상한을 216개월로 닫고, 18세 이상에는 성인 대상 기준을 따로 둔다.
--
-- 성인 기준은 영국 보건부의 신호등 영양표시(front-of-pack) 기준을 쓴다. 식약처는 성인용 식품을 "높음"으로
-- 분류하는 수치를 고시하지 않고(1일 기준치만 있다), 영국 기준은 정부 고시로 100g당·1회 제공량당 수치가
-- 모두 있어 이 테이블 구조에 그대로 맞는다. 신호등의 '빨강(높음)' 경계를 YELLOW로 넣는다 — V13과 같은 이유로
-- 영양 임계치는 안전 상한이 아니라 "많다"는 안내라 RED를 쓰지 않는다. 소금 수치는 나트륨으로 환산했다
-- (소금 1g = 나트륨 0.4g). 영국 기준의 1회 제공량 수치는 원래 100g이 넘는 제공량에만 쓰지만, 제품 영양정보가
-- 1회 제공량 기준으로만 있는 경우가 많아 그대로 적용한다.
UPDATE nutrition_thresholds SET max_age_month = 216 WHERE min_age_month = 36 AND max_age_month IS NULL;

INSERT INTO nutrition_thresholds
    (nutrient, basis, min_age_month, max_age_month, threshold_value, severity, source_org, source_title, source_url, description)
VALUES
    ('SUGAR', 'PER_100G', 216, NULL, 22.50, 'YELLOW',
     'UK Department of Health',
     'Guide to creating a front of pack (FoP) nutrition label for pre-packed products sold through retail outlets (2016)',
     'https://www.gov.uk/government/publications/front-of-pack-nutrition-labelling-guidance',
     '100g당 당류가 22.5g을 넘습니다. 영국 정부 신호등 영양표시가 당류 "높음"으로 분류하는 기준입니다.'),

    ('SUGAR', 'PER_SERVING', 216, NULL, 27.00, 'YELLOW',
     'UK Department of Health',
     'Guide to creating a front of pack (FoP) nutrition label for pre-packed products sold through retail outlets (2016)',
     'https://www.gov.uk/government/publications/front-of-pack-nutrition-labelling-guidance',
     '1회 제공량당 당류가 27g을 넘습니다. 영국 정부 신호등 영양표시가 당류 "높음"으로 분류하는 기준입니다.'),

    ('SODIUM', 'PER_100G', 216, NULL, 600.00, 'YELLOW',
     'UK Department of Health',
     'Guide to creating a front of pack (FoP) nutrition label for pre-packed products sold through retail outlets (2016)',
     'https://www.gov.uk/government/publications/front-of-pack-nutrition-labelling-guidance',
     '100g당 나트륨이 600mg(소금 1.5g)을 넘습니다. 영국 정부 신호등 영양표시가 소금 "높음"으로 분류하는 기준입니다.'),

    ('SODIUM', 'PER_SERVING', 216, NULL, 720.00, 'YELLOW',
     'UK Department of Health',
     'Guide to creating a front of pack (FoP) nutrition label for pre-packed products sold through retail outlets (2016)',
     'https://www.gov.uk/government/publications/front-of-pack-nutrition-labelling-guidance',
     '1회 제공량당 나트륨이 720mg(소금 1.8g)을 넘습니다. 영국 정부 신호등 영양표시가 소금 "높음"으로 분류하는 기준입니다.');
