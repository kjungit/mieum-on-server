# domain/analysis

식품 분석 엔진 + AI 설명 도메인. 서비스의 핵심 기능이다 (`.docs/mieum_on_기획서_v1.md` 3장). ERD v1 2장의 `AI_EXPLANATIONS`와, `domain/child`/`domain/product`/`domain/ingredient` 데이터를 조합하는 분석 로직을 다룬다.

## 핵심 원칙 — 반드시 지킬 것

```text
제품 데이터 + 프로필(본인·아이·가족) → 규칙 기반 분석(domain/ingredient의 INGREDIENT_RULES) → 구조화된 분석 결과 → AI 설명
```

- **AI에게 판정을 맡기지 않는다.** 알레르기/연령/영양/주의성분 판정은 전부 `INGREDIENT_RULES` 기반 규칙 평가로 결정한다. AI(외부 LLM 호출)는 이미 결정된 구조화된 결과를 사람이 이해하기 쉬운 문장으로 바꾸는 역할만 한다.
- 구조화된 분석 결과는 `dto/response/AnalysisResponse`다: `overallGrade`(GREEN/YELLOW/RED), `needsReview`(알레르기 UNKNOWN 존재), `age`(제조사 권장연령 경고 + 성분별 AGE 규칙 finding), `allergyWarnings`/`allergyNeedsReview`, `cautionFindings`(SODIUM/SUGAR/CAFFEINE/ADDITIVE 규칙), `parentCautionFindings`(사용자가 직접 지정한 주의 성분), `nutritionFindings`(영양 임계치), `nutrition`, `disclaimer`. AI 캐시 키(`AnalysisHasher`)도 이 결과로 만든다.
- 원재료 촬영 분석 결과는 `ScanAnalysisResponse`다 — 같은 규칙으로 판정하되 제조사 권장연령·영양정보가 없고, 매칭 실패 원재료(`unmatchedTexts`)를 함께 돌려준다.

## 테이블

- **AI_EXPLANATIONS**: `id`, `product_id`(FK), `analysis_hash`(UK), `explanation_text`, `created_at`

## 결정된 사항

- **AI 설명·챗봇 프롬프트에는 "누구 기준"을 적는다**: `AnalysisResponse.profileRelation`과 월령으로 `util/AnalysisSubject.describe`가 "사용자 본인(만 35세)"/"아이 서준(14개월)"을 만들고 `AiExplanationPrompt.subject`·`ChatPrompt.subject`로 넘긴다. 없으면 모델이 기본값으로 아이 기준 문장을 쓴다. 해시(`AnalysisHasher`)에는 넣지 않는다 — 같은 제품·같은 판정이면 설명도 같다.
- **AI 캐시 키** (`.docs/mieum_on_기획서_v1.md` §11.1 이슈#9): `analysis_hash` = `product_id` + 구조화된 분석 결과 조합의 해시. 같은 제품이라도 아이의 알레르기/연령 조건이 달라 분석 결과 조합이 다르면 별도 캐시 항목이 된다. AI를 호출하기 전에 항상 이 캐시를 먼저 조회하고, 있으면 재사용한다 (기획서 원칙: "AI 결과는 저장/재사용해 불필요한 API 비용을 줄인다").
- **면책 문구**: 분석 결과를 사용자에게 보여줄 때는 짧은 면책 문구를 함께 노출한다. 정식 문구는 `.docs/mieum_on_기획서_v1.md` §11.4 초안을 따르되, 법률 검토 전 문구이므로 하드코딩된 상수로 관리해 나중에 한 곳에서 바꿀 수 있게 한다.
- **영양 분석** (기능정의서 v2 §6.3): 나트륨/당류는 `INGREDIENT_RULES`가 아니라 `domain/ingredient`의 `NUTRITION_THRESHOLDS`로 판정한다 — 판정 근거가 원재료 목록이 아니라 제품의 `NUTRITIONS` 수치이기 때문이다. 평가는 `util/NutritionEvaluator`가 맡고, 결과(`AnalysisResponse.nutritionFindings`)는 다른 finding과 똑같이 `overallGrade` 계산에 들어간다. **임계치의 분모(`basis`)가 제품 영양정보의 기준과 맞지 않으면 비교하지 않고 건너뛴다** — 100g당 값과 1회 제공량당 값을 섞어 비교하면 틀린 판정이 나온다. 단, 푸드QR 제품의 `PER_TOTAL`(총 내용량당) 표기는 총 내용량이 g/ml면 `값 × 100 / 총 내용량`으로 100g당으로 환산해 `PER_100G` 임계치와 비교한다 — 환산하지 않으면 36개월 이상(성인 포함) 임계치가 푸드QR 제품에 한 건도 걸리지 않는다. `PER_SERVING`은 1회 제공량을 몰라 환산하지 않는다. 그래서 `nutritionFindings`가 비어 있다는 것만으로는 "기준 이하"인지 "비교하지 못했다"(값 없음·분모 불일치·열량 0·월령에 맞는 임계치 없음)인지 알 수 없다. **`evaluatedNutrients`**(실제로 임계치와 비교한 영양소)를 함께 내려주고, 화면은 여기 있는 영양소만 "기준 이하"라고 말한다(`NutritionEvaluator.evaluatedNutrients`, `evaluate`와 같은 적용·측정 규칙).
- **알레르기 판정 기준**: "제품(또는 스캔)에 든 성분 ∩ 아이가 HAS/UNKNOWN으로 등록한 성분"이다. `INGREDIENT_RULES`의 ALLERGY 규칙은 **근거 문서를 붙이는 데만** 쓴다 — 규칙 있는 성분만 보면 법정 알레르기 유발 성분 밖의 성분(예: 특정 과일)에 보호자가 알레르기를 등록해도 경고가 누락된다. 규칙이 없으면 근거 없이 경고한다.
- **보호자 지정 주의 성분** (기능정의서 v2 §4.3, §6.4): `CHILD_CAUTION_INGREDIENTS`에 등록된 성분이 들어 있으면 `parentCautionFindings`에 넣고 종합등급을 **최소 YELLOW**로 올린다. 근거 문서가 없는 보호자 판단이라 RED로는 올리지 않는다. AI 설명·챗봇 프롬프트에는 "(보호자 지정 주의 성분)" 표시를 붙여 넘긴다.
- **원재료 촬영 분석** (기능정의서 v2 §8, `GET /api/analysis/scans/{scanId}?childId=`): 본인 스캔만 분석할 수 있고(`RawIngredientScanService.getScan`이 소유권 확인), 스캔을 찍을 때 고른 아이와 다른 아이 기준으로도 분석할 수 있다. 매칭된 원재료로 판정하고, **매칭 실패 원재료가 하나라도 있거나, OCR이 원재료를 하나도 분리하지 못했으면 `needsReview=true`** — 판정하지 못한 원재료에 알레르기 유발 성분이 있을 수 있다(기획서 v1 §11.1 이슈#5). 판정할 원재료가 없다는 건 "안전"이 아니라 "확인 못 함"이다.
- **캐시 키 호환**: 분석 결과에 항목을 추가할 때는 `AnalysisHasher`의 정규화 문자열이 기존 결과에 대해 바뀌지 않게 한다(새 항목은 비어 있지 않을 때만 세그먼트를 붙인다) — 그래야 이미 저장된 AI 설명·챗봇 캐시가 무효화되지 않는다. `AnalysisHasherTest`가 기존 정규화 문자열을 고정해 검증한다.
- **제품 비교** (기능정의서 v2 11장): 별도 테이블/엔티티 없이 `AnalysisService.compare()`가 제품마다 기존 `analyze()`를 반복 호출해 `List<AnalysisResponse>`로 반환한다. "어느 제품이 더 나은지" 자동 판정은 비교 기준이 아직 정의되지 않아 다루지 않는다 — 프론트가 원시 결과를 비교해서 보여준다.
- **대체 제품 추천** (기능정의서 v2 12장): `AnalysisService.recommendAlternatives()`가 트리거 제품과 같은 `category`의 다른 제품들에 대해 같은 아이 기준으로 `analyze()`를 반복 실행하고, `overallGrade == GREEN && !needsReview`인 제품만 골라 `ProductSummaryResponse` 목록으로 반환한다. "같은 카테고리 + 알레르기 + 연령 + 영양 조건"이라는 네 조건을 각각 재구현하지 않고, 이미 그 네 조건을 전부 반영해 등급을 산출하는 `analyze()`를 그대로 재사용한다.

## 컨벤션

- **아이 기준 입력은 요청당 한 번만 읽는다**: `AnalysisService`의 `ChildContext`(아이 프로필 + 알레르기 맵 + 영양 임계치)를 만들어 제품별 평가(`evaluate`)에 넘긴다. compare/alternatives가 제품마다 같은 아이를 다시 조회하지 않게 하기 위해서다. 영양 임계치는 영양정보 있는 제품을 처음 평가할 때 한 번만 읽는다(없으면 조회하지 않는다).
- **AI 설명 생성의 트랜잭션**: `AiExplanationService.explain`은 LLM 호출 동안 커넥션을 잡지 않도록 `NOT_SUPPORTED`다. 캐시 저장은 `AiExplanationCacheWriter`가 하고, 동시 요청에 저장 경쟁에서 지면 먼저 저장된 설명을 다시 읽어 돌려준다(같은 분석 조건 → 같은 설명이 캐시의 계약).

- 이 도메인은 `child`/`product`/`ingredient` 세 도메인의 데이터를 모두 참조하는 유일한 곳이다. 의존이 몰리는 지점이므로, 각 도메인의 Repository를 직접 여러 곳에서 호출하지 말고 이 도메인의 Service 계층에서 한 번에 조합한다.
- 규칙 평가 로직(연령/알레르기/나트륨/당류 등 개별 판정)은 각각 테스트 가능한 단위로 쪼갠다 — 하나의 거대한 메서드에 모든 판정을 몰아넣지 않는다.
- 분석 로직은 서비스 핵심 비즈니스 로직이므로 루트 `CLAUDE.md` 기준 테스트 최우선 대상이다. 경계값(임계치 근처, `UNKNOWN` 알레르기 상태, 매칭 실패 원재료 포함 등)을 반드시 테스트한다.
