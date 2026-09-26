-- 성분 마스터 시드.
--
-- 이 데이터가 없으면 ingredients 테이블이 비어 있어 FoodQrImportService가 원재료를 하나도
-- 저장하지 못하고(마스터에 없는 이름은 건너뛴다), OCR 스캔은 전부 UNMATCHED가 되며,
-- AnalysisService는 평가할 규칙이 없어 분석 기능이 사실상 동작하지 않는다.
--
-- 규칙(ingredient_rules)은 출처가 확인된 것만 넣는다. 나트륨/당류 임계치는
-- domain/ingredient/CLAUDE.md가 적어둔 대로 실제 출처(식약처 고시, 영유아 영양섭취기준)를
-- 아직 확보하지 못해 의도적으로 제외했다 — 근거 없는 임계치로 '주의' 판정을 내면 분석 결과의
-- 신뢰도가 무너진다. 출처를 확보하면 별도 마이그레이션으로 추가한다.
--
-- 또한 AnalysisService.evaluateCaution()은 threshold_value를 수치 비교하지 않고 '해당 성분이
-- 들어 있으면 주의'로 평가한다. 그래서 들어 있다는 사실만으로 주의가 성립하는 성분에만
-- 규칙을 건다(예: 카페인).
--
-- 기존 개발 DB에 같은 이름이 이미 있을 수 있어 INSERT는 ON CONFLICT DO NOTHING으로 둔다.

-- ── 성분 마스터 ──────────────────────────────────────────────

-- 알레르기 유발물질 (식약처 「식품등의 표시기준」 표시대상 19종)
INSERT INTO ingredients (name, type, created_at) VALUES
    ('알류', 'ALLERGEN', now()),
    ('우유', 'ALLERGEN', now()),
    ('메밀', 'ALLERGEN', now()),
    ('땅콩', 'ALLERGEN', now()),
    ('대두', 'ALLERGEN', now()),
    ('밀', 'ALLERGEN', now()),
    ('고등어', 'ALLERGEN', now()),
    ('게', 'ALLERGEN', now()),
    ('새우', 'ALLERGEN', now()),
    ('돼지고기', 'ALLERGEN', now()),
    ('복숭아', 'ALLERGEN', now()),
    ('토마토', 'ALLERGEN', now()),
    ('아황산류', 'ALLERGEN', now()),
    ('호두', 'ALLERGEN', now()),
    ('닭고기', 'ALLERGEN', now()),
    ('쇠고기', 'ALLERGEN', now()),
    ('오징어', 'ALLERGEN', now()),
    ('조개류', 'ALLERGEN', now()),
    ('잣', 'ALLERGEN', now())
ON CONFLICT (name) DO NOTHING;

-- 일반 원재료 (푸드QR 표본 빈출 + 이유식/유아식 기본 식재료)
INSERT INTO ingredients (name, type, created_at) VALUES
    ('꿀', 'ETC', now()),
    ('카페인', 'ETC', now()),
    ('커피', 'ETC', now()),
    ('녹차', 'ETC', now()),
    ('홍차', 'ETC', now()),
    ('정제수', 'ETC', now()),
    ('설탕', 'ETC', now()),
    ('정제소금', 'ETC', now()),
    ('물엿', 'ETC', now()),
    ('고춧가루', 'ETC', now()),
    ('마늘', 'ETC', now()),
    ('복합조미식품', 'ETC', now()),
    ('양파', 'ETC', now()),
    ('참기름', 'ETC', now()),
    ('혼합간장', 'ETC', now()),
    ('고추장', 'ETC', now()),
    ('생강', 'ETC', now()),
    ('당근', 'ETC', now()),
    ('대파', 'ETC', now()),
    ('볶은참깨', 'ETC', now()),
    ('양조간장', 'ETC', now()),
    ('다진마늘', 'ETC', now()),
    ('참깨', 'ETC', now()),
    ('발효식초', 'ETC', now()),
    ('천일염', 'ETC', now()),
    ('후추가루', 'ETC', now()),
    ('주정', 'ETC', now()),
    ('기타과당', 'ETC', now()),
    ('백설탕', 'ETC', now()),
    ('옥수수전분', 'ETC', now()),
    ('청주', 'ETC', now()),
    ('변성전분', 'ETC', now()),
    ('청양고추', 'ETC', now()),
    ('파인애플', 'ETC', now()),
    ('냉동마늘', 'ETC', now()),
    ('된장', 'ETC', now()),
    ('덱스트린', 'ETC', now()),
    ('액젓', 'ETC', now()),
    ('멸치', 'ETC', now()),
    ('효모식품', 'ETC', now()),
    ('포도당', 'ETC', now()),
    ('감자', 'ETC', now()),
    ('검정깨', 'ETC', now()),
    ('혼합조미료', 'ETC', now()),
    ('조미액젓', 'ETC', now()),
    ('김치', 'ETC', now()),
    ('들깨가루', 'ETC', now()),
    ('볶은참깨가루', 'ETC', now()),
    ('양배추', 'ETC', now()),
    ('가공소금', 'ETC', now()),
    ('간장', 'ETC', now()),
    ('감자전분', 'ETC', now()),
    ('소주', 'ETC', now()),
    ('향신료조제품', 'ETC', now()),
    ('마요네즈', 'ETC', now()),
    ('천연향신료', 'ETC', now()),
    ('식초', 'ETC', now()),
    ('간마늘', 'ETC', now()),
    ('향미유', 'ETC', now()),
    ('쪽파', 'ETC', now()),
    ('홍고추', 'ETC', now()),
    ('효모', 'ETC', now()),
    ('간생강', 'ETC', now()),
    ('프레스햄', 'ETC', now()),
    ('어묵', 'ETC', now()),
    ('코코아분말', 'ETC', now()),
    ('들기름', 'ETC', now()),
    ('혼합식용유', 'ETC', now()),
    ('조미건어포', 'ETC', now()),
    ('콩나물', 'ETC', now()),
    ('마늘분말', 'ETC', now()),
    ('식물성크림', 'ETC', now()),
    ('배추', 'ETC', now()),
    ('들깨', 'ETC', now()),
    ('건고추', 'ETC', now()),
    ('고추', 'ETC', now()),
    ('쥬키니호박', 'ETC', now()),
    ('부추', 'ETC', now()),
    ('양파분말', 'ETC', now()),
    ('다시마엑기스', 'ETC', now()),
    ('산분해간장', 'ETC', now()),
    ('도라지', 'ETC', now()),
    ('건파', 'ETC', now()),
    ('카놀라유', 'ETC', now()),
    ('건미역', 'ETC', now()),
    ('무말랭이', 'ETC', now()),
    ('사과', 'ETC', now()),
    ('겨자분말', 'ETC', now()),
    ('팜유', 'ETC', now()),
    ('야자유', 'ETC', now()),
    ('멸치육수', 'ETC', now()),
    ('멸치액젓', 'ETC', now()),
    ('청국장', 'ETC', now()),
    ('재제소금', 'ETC', now()),
    ('전분', 'ETC', now()),
    ('쌀', 'ETC', now()),
    ('찹쌀', 'ETC', now()),
    ('현미', 'ETC', now()),
    ('귀리', 'ETC', now()),
    ('보리', 'ETC', now()),
    ('수수', 'ETC', now()),
    ('기장', 'ETC', now()),
    ('조', 'ETC', now()),
    ('퀴노아', 'ETC', now()),
    ('브로콜리', 'ETC', now()),
    ('시금치', 'ETC', now()),
    ('애호박', 'ETC', now()),
    ('단호박', 'ETC', now()),
    ('호박', 'ETC', now()),
    ('고구마', 'ETC', now()),
    ('비트', 'ETC', now()),
    ('무', 'ETC', now()),
    ('파프리카', 'ETC', now()),
    ('콜리플라워', 'ETC', now()),
    ('옥수수', 'ETC', now()),
    ('완두콩', 'ETC', now()),
    ('강낭콩', 'ETC', now()),
    ('팥', 'ETC', now()),
    ('녹두', 'ETC', now()),
    ('두부', 'ETC', now()),
    ('표고버섯', 'ETC', now()),
    ('새송이버섯', 'ETC', now()),
    ('느타리버섯', 'ETC', now()),
    ('양송이버섯', 'ETC', now()),
    ('가지', 'ETC', now()),
    ('오이', 'ETC', now()),
    ('아욱', 'ETC', now()),
    ('근대', 'ETC', now()),
    ('청경채', 'ETC', now()),
    ('숙주', 'ETC', now()),
    ('바나나', 'ETC', now()),
    ('블루베리', 'ETC', now()),
    ('배', 'ETC', now()),
    ('딸기', 'ETC', now()),
    ('포도', 'ETC', now()),
    ('자두', 'ETC', now()),
    ('오렌지', 'ETC', now()),
    ('귤', 'ETC', now()),
    ('키위', 'ETC', now()),
    ('망고', 'ETC', now()),
    ('멜론', 'ETC', now()),
    ('수박', 'ETC', now()),
    ('참외', 'ETC', now()),
    ('아보카도', 'ETC', now()),
    ('감', 'ETC', now()),
    ('대추', 'ETC', now()),
    ('참치', 'ETC', now()),
    ('연어', 'ETC', now()),
    ('대구', 'ETC', now()),
    ('가자미', 'ETC', now()),
    ('명태', 'ETC', now()),
    ('김', 'ETC', now()),
    ('미역', 'ETC', now()),
    ('다시마', 'ETC', now()),
    ('황태', 'ETC', now()),
    ('렌틸콩', 'ETC', now()),
    ('병아리콩', 'ETC', now()),
    ('아마씨', 'ETC', now()),
    ('치아씨', 'ETC', now()),
    ('올리브유', 'ETC', now()),
    ('현미유', 'ETC', now()),
    ('포도씨유', 'ETC', now()),
    ('쌀가루', 'ETC', now())
ON CONFLICT (name) DO NOTHING;

-- 식품첨가물
INSERT INTO ingredients (name, type, created_at) VALUES
    ('L-글루탐산나트륨', 'ADDITIVE', now()),
    ('구연산', 'ADDITIVE', now()),
    ('산도조절제', 'ADDITIVE', now()),
    ('향미증진제', 'ADDITIVE', now()),
    ('파프리카추출색소', 'ADDITIVE', now()),
    ('파라옥시안식향산에틸', 'ADDITIVE', now()),
    ('소브산칼륨', 'ADDITIVE', now()),
    ('효소처리스테비아', 'ADDITIVE', now()),
    ('수크랄로스', 'ADDITIVE', now()),
    ('구아검', 'ADDITIVE', now()),
    ('잔탄검', 'ADDITIVE', now()),
    ('카라멜색소', 'ADDITIVE', now()),
    ('아세설팜칼륨', 'ADDITIVE', now()),
    ('아질산나트륨', 'ADDITIVE', now()),
    ('유화제', 'ADDITIVE', now()),
    ('이산화규소', 'ADDITIVE', now()),
    ('알룰로오스', 'ADDITIVE', now()),
    ('난소화성말토덱스트린', 'ADDITIVE', now()),
    ('시클로덱스트린', 'ADDITIVE', now()),
    ('로커스트콩검', 'ADDITIVE', now()),
    ('카라기난', 'ADDITIVE', now()),
    ('면류첨가알칼리제', 'ADDITIVE', now()),
    ('영양강화제', 'ADDITIVE', now()),
    ('글리신', 'ADDITIVE', now()),
    ('비타민C', 'ADDITIVE', now()),
    ('비타민B2', 'ADDITIVE', now()),
    ('이소말토올리고당', 'ADDITIVE', now()),
    ('올리고당', 'ADDITIVE', now()),
    ('효모추출물', 'ADDITIVE', now()),
    ('말토덱스트린', 'ADDITIVE', now()),
    ('에리스리톨', 'ADDITIVE', now()),
    ('향료', 'ADDITIVE', now()),
    ('스테비올배당체', 'ADDITIVE', now()),
    ('d-소비톨', 'ADDITIVE', now()),
    ('젖산칼슘', 'ADDITIVE', now()),
    ('탄산수소나트륨', 'ADDITIVE', now()),
    ('글루콘산나트륨', 'ADDITIVE', now()),
    ('구연산삼나트륨', 'ADDITIVE', now()),
    ('5-리보뉴클레오티드이나트륨', 'ADDITIVE', now()),
    ('호박산이나트륨', 'ADDITIVE', now()),
    ('난각칼슘', 'ADDITIVE', now()),
    ('레시틴', 'ADDITIVE', now())
ON CONFLICT (name) DO NOTHING;

-- ── 별칭 ────────────────────────────────────────────────────
-- 푸드QR algCsgMtrNm/원재료 표기와 일반적인 다른 이름을 성분 마스터에 연결한다.
INSERT INTO ingredient_aliases (ingredient_id, alias_name)
SELECT i.id, '알류(가금류)' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '난류' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '계란' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '달걀' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '전란액' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '전란분' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '난백' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '난황' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '난백분' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '난황분' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, '유청' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '유청단백' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '탈지분유' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '전지분유' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '혼합분유' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '유당' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '유크림' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '버터' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '가공버터' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '치즈' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '가공치즈' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '우유농축액' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '유가공품' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '요구르트' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, '메밀가루' FROM ingredients i WHERE i.name = '메밀'
UNION ALL
SELECT i.id, '메밀분' FROM ingredients i WHERE i.name = '메밀'
UNION ALL
SELECT i.id, '땅콩분말' FROM ingredients i WHERE i.name = '땅콩'
UNION ALL
SELECT i.id, '볶은땅콩' FROM ingredients i WHERE i.name = '땅콩'
UNION ALL
SELECT i.id, '땅콩버터' FROM ingredients i WHERE i.name = '땅콩'
UNION ALL
SELECT i.id, '콩' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '대두분' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '대두유' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '콩기름' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '탈지대두' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '대두단백' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '분리대두단백' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '농축대두단백' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '대두레시틴' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, '소맥' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '소맥분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '밀가루' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '밀전분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '소맥전분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '박력분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '강력분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '중력분' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '통밀' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '밀단백' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '글루텐' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, '고등어살' FROM ingredients i WHERE i.name = '고등어'
UNION ALL
SELECT i.id, '게살' FROM ingredients i WHERE i.name = '게'
UNION ALL
SELECT i.id, '대게' FROM ingredients i WHERE i.name = '게'
UNION ALL
SELECT i.id, '꽃게' FROM ingredients i WHERE i.name = '게'
UNION ALL
SELECT i.id, '새우살' FROM ingredients i WHERE i.name = '새우'
UNION ALL
SELECT i.id, '건새우' FROM ingredients i WHERE i.name = '새우'
UNION ALL
SELECT i.id, '새우분말' FROM ingredients i WHERE i.name = '새우'
UNION ALL
SELECT i.id, '새우젓' FROM ingredients i WHERE i.name = '새우'
UNION ALL
SELECT i.id, '돈육' FROM ingredients i WHERE i.name = '돼지고기'
UNION ALL
SELECT i.id, '돈지' FROM ingredients i WHERE i.name = '돼지고기'
UNION ALL
SELECT i.id, '라드' FROM ingredients i WHERE i.name = '돼지고기'
UNION ALL
SELECT i.id, '백도' FROM ingredients i WHERE i.name = '복숭아'
UNION ALL
SELECT i.id, '황도' FROM ingredients i WHERE i.name = '복숭아'
UNION ALL
SELECT i.id, '복숭아농축액' FROM ingredients i WHERE i.name = '복숭아'
UNION ALL
SELECT i.id, '토마토페이스트' FROM ingredients i WHERE i.name = '토마토'
UNION ALL
SELECT i.id, '토마토퓨레' FROM ingredients i WHERE i.name = '토마토'
UNION ALL
SELECT i.id, '토마토분말' FROM ingredients i WHERE i.name = '토마토'
UNION ALL
SELECT i.id, '토마토케첩' FROM ingredients i WHERE i.name = '토마토'
UNION ALL
SELECT i.id, '아황산염' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, '아황산나트륨' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, '메타중아황산나트륨' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, '산성아황산나트륨' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, '이산화황' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, '호두분태' FROM ingredients i WHERE i.name = '호두'
UNION ALL
SELECT i.id, '계육' FROM ingredients i WHERE i.name = '닭고기'
UNION ALL
SELECT i.id, '닭가슴살' FROM ingredients i WHERE i.name = '닭고기'
UNION ALL
SELECT i.id, '닭정육' FROM ingredients i WHERE i.name = '닭고기'
UNION ALL
SELECT i.id, '계육추출물' FROM ingredients i WHERE i.name = '닭고기'
UNION ALL
SELECT i.id, '소고기' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '우육' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '쇠고기분말' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '우육추출액' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '사골농축액' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '사골육수' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '사골육수진' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, '오징어채' FROM ingredients i WHERE i.name = '오징어'
UNION ALL
SELECT i.id, '건오징어' FROM ingredients i WHERE i.name = '오징어'
UNION ALL
SELECT i.id, '조개류(굴)' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '조개류(전복)' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '조개류(홍합)' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '굴' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '전복' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '홍합' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '바지락' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '조개' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '굴소스' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, '잣분태' FROM ingredients i WHERE i.name = '잣'
UNION ALL
SELECT i.id, '벌꿀' FROM ingredients i WHERE i.name = '꿀'
UNION ALL
SELECT i.id, '아카시아꿀' FROM ingredients i WHERE i.name = '꿀'
UNION ALL
SELECT i.id, '천연꿀' FROM ingredients i WHERE i.name = '꿀'
UNION ALL
SELECT i.id, '무수카페인' FROM ingredients i WHERE i.name = '카페인'
UNION ALL
SELECT i.id, '카페인무수물' FROM ingredients i WHERE i.name = '카페인'
UNION ALL
SELECT i.id, '커피추출물' FROM ingredients i WHERE i.name = '커피'
UNION ALL
SELECT i.id, '커피농축액' FROM ingredients i WHERE i.name = '커피'
UNION ALL
SELECT i.id, '인스턴트커피' FROM ingredients i WHERE i.name = '커피'
UNION ALL
SELECT i.id, '원두커피' FROM ingredients i WHERE i.name = '커피'
UNION ALL
SELECT i.id, '녹차추출물' FROM ingredients i WHERE i.name = '녹차'
UNION ALL
SELECT i.id, '녹차분말' FROM ingredients i WHERE i.name = '녹차'
UNION ALL
SELECT i.id, '홍차추출물' FROM ingredients i WHERE i.name = '홍차'
UNION ALL
SELECT i.id, '후춧가루' FROM ingredients i WHERE i.name = '후추가루'
UNION ALL
SELECT i.id, '흑후추' FROM ingredients i WHERE i.name = '후추가루'
UNION ALL
SELECT i.id, '흑후추분말' FROM ingredients i WHERE i.name = '후추가루'
UNION ALL
SELECT i.id, '후추' FROM ingredients i WHERE i.name = '후추가루'
UNION ALL
SELECT i.id, '백후추분말' FROM ingredients i WHERE i.name = '후추가루'
UNION ALL
SELECT i.id, '참깨볶음' FROM ingredients i WHERE i.name = '참깨'
UNION ALL
SELECT i.id, '볶은깨' FROM ingredients i WHERE i.name = '참깨'
UNION ALL
SELECT i.id, '정제염' FROM ingredients i WHERE i.name = '정제소금'
ON CONFLICT (alias_name) DO NOTHING;

-- ── 규칙: 알레르기 ───────────────────────────────────────────
-- 표시대상 19종 전부에 ALLERGY 규칙을 건다. 실제 경고 여부는 아이의 CHILD_ALLERGIES
-- 상태(HAS/UNKNOWN)에 따라 AnalysisService가 결정하므로, 규칙 자체는 '이 성분은 알레르기
-- 유발물질이다'라는 사실만 표현한다.
INSERT INTO ingredient_rules (ingredient_id, rule_type, severity, description)
SELECT i.id, 'ALLERGY', 'RED', '알류 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '알류'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '우유 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '우유'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '메밀 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '메밀'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '땅콩 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '땅콩'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '대두 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '대두'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '밀 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '밀'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '고등어 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '고등어'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '게 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '게'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '새우 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '새우'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '돼지고기 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '돼지고기'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '복숭아 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '복숭아'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '토마토 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '토마토'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '아황산류 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '아황산류'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '호두 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '호두'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '닭고기 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '닭고기'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '쇠고기 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '쇠고기'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '오징어 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '오징어'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '조개류 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '조개류'
UNION ALL
SELECT i.id, 'ALLERGY', 'RED', '잣 — 식약처 「식품등의 표시기준」 알레르기 유발물질 표시대상' FROM ingredients i WHERE i.name = '잣';

-- ── 규칙: 연령 ──────────────────────────────────────────────
-- 꿀은 보툴리누스균 포자에 오염돼 있을 수 있고, 이 균은 일반적인 조리로 사멸하지 않는다.
-- 장 기능이 미성숙한 생후 12개월 미만 영아에게는 영아 보툴리누스증 위험이 있다.
INSERT INTO ingredient_rules (ingredient_id, rule_type, min_age_month, severity, description)
SELECT i.id, 'AGE', 12, 'RED', '생후 12개월 미만 영아에게는 먹이지 않는다 — 영아 보툴리누스증 위험'
FROM ingredients i WHERE i.name = '꿀';

-- ── 규칙: 카페인 ────────────────────────────────────────────
-- 식약처는 고카페인 함유 식품에 어린이·임산부 주의 문구 표시를 의무화하고 있다.
-- 영유아에게는 권장되지 않으므로 함유 사실만으로 주의(YELLOW)로 표시한다.
INSERT INTO ingredient_rules (ingredient_id, rule_type, severity, description)
SELECT i.id, 'CAFFEINE', 'YELLOW', '카페인이 함유되어 있어 영유아에게 권장되지 않는다' FROM ingredients i WHERE i.name = '카페인'
UNION ALL
SELECT i.id, 'CAFFEINE', 'YELLOW', '카페인이 함유되어 있어 영유아에게 권장되지 않는다' FROM ingredients i WHERE i.name = '커피'
UNION ALL
SELECT i.id, 'CAFFEINE', 'YELLOW', '카페인이 함유되어 있어 영유아에게 권장되지 않는다' FROM ingredients i WHERE i.name = '녹차'
UNION ALL
SELECT i.id, 'CAFFEINE', 'YELLOW', '카페인이 함유되어 있어 영유아에게 권장되지 않는다' FROM ingredients i WHERE i.name = '홍차';

-- ── 근거 ────────────────────────────────────────────────────
INSERT INTO analysis_evidences (ingredient_rule_id, title, source_org, source_url, description)
SELECT r.id,
       '식품등의 표시기준 — 알레르기 유발물질 표시',
       '식품의약품안전처',
       'https://www.law.go.kr/행정규칙/식품등의표시기준',
       '알류(가금류), 우유, 메밀, 땅콩, 대두, 밀, 고등어, 게, 새우, 돼지고기, 복숭아, 토마토, 아황산류, 호두, 닭고기, 쇠고기, 오징어, 조개류(굴·전복·홍합 포함), 잣 19종을 표시대상으로 정하고 있다.'
FROM ingredient_rules r
JOIN ingredients i ON i.id = r.ingredient_id
-- 기존 DB에 이미 있던 다른 ALLERGY 규칙에까지 이 근거가 붙지 않도록 이번에 넣은 성분으로 한정한다.
WHERE r.rule_type = 'ALLERGY'
  AND i.name IN ('알류', '우유', '메밀', '땅콩', '대두', '밀', '고등어', '게', '새우', '돼지고기', '복숭아', '토마토', '아황산류', '호두', '닭고기', '쇠고기', '오징어', '조개류', '잣');

INSERT INTO analysis_evidences (ingredient_rule_id, title, source_org, source_url, description)
SELECT r.id,
       '1세 미만 아기에게 벌꿀 먹이면 안 되는 이유',
       '대한민국 정책브리핑',
       'https://www.korea.kr/news/policyNewsView.do?newsId=148863448',
       '벌꿀은 보툴리누스균에 오염돼 있을 수 있고 이 균은 열에 강해 일반 조리로 사멸하지 않는다. 생후 12개월 미만 영아에게 먹이면 영아 보툴리누스증에 걸릴 위험이 있다.'
FROM ingredient_rules r
JOIN ingredients i ON i.id = r.ingredient_id
WHERE r.rule_type = 'AGE' AND i.name = '꿀';

INSERT INTO analysis_evidences (ingredient_rule_id, title, source_org, source_url, description)
SELECT r.id,
       '식품등의 표시기준 — 고카페인 함유 식품 주의 표시',
       '식품의약품안전처',
       'https://www.law.go.kr/행정규칙/식품등의표시기준',
       '고카페인 함유 식품에는 어린이·임산부 등이 주의하도록 하는 문구 표시가 의무화되어 있다.'
FROM ingredient_rules r
JOIN ingredients i ON i.id = r.ingredient_id
WHERE r.rule_type = 'CAFFEINE'
  AND i.name IN ('카페인', '커피', '녹차', '홍차');
