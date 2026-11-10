# 미음:ON ERD v1

> 근거 문서: `mieum_on_service_overview.md`, `mieum_on_function_spec_v1_기능정의서.md`

이 문서는 두 기획 문서(서비스 개요, 기능 정의서)에 등장하는 데이터를 기준으로 ERD를 정리한 것이다.
두 문서 모두 "데이터 구성"을 간략하게만 제시하고 있어, 실제 기능(알레르기 3단계 상태, 분석 근거, 성분 alias, AI 캐싱 등)을 구현하려면 원본에 없던 테이블/컬럼이 추가로 필요하다. 추가된 부분은 표에 **(신규)** 로 표시했다.

> **2026-09 동기화**: 구현하면서 추가된 컬럼/테이블/제약을 실제 Flyway 마이그레이션(`src/main/resources/db/migration`) 기준으로 반영했다. 구현 단계에서 추가된 항목은 **(구현 추가, Vn)** 으로 표시한다. 이 문서와 마이그레이션이 다르면 마이그레이션이 실제 스키마다.

---

## 1. MVP(P0) 핵심 ERD

회원가입/로그인, 아이 등록, 제품 검색·상세, 알레르기/연령/영양 분석, 분석 근거, 원재료 OCR까지 — 기능정의서 17장 P0 범위를 커버하는 최소 구조다.

```mermaid
erDiagram
    USERS ||--o{ CHILDREN : "등록"
    CHILDREN ||--o{ CHILD_ALLERGIES : "보유"
    INGREDIENTS ||--o{ CHILD_ALLERGIES : "참조"
    INGREDIENTS ||--o{ INGREDIENT_ALIASES : "동의어"
    INGREDIENTS ||--o{ PRODUCT_INGREDIENTS : "포함"
    INGREDIENTS ||--o{ INGREDIENT_RULES : "분석규칙"
    INGREDIENT_RULES ||--o{ ANALYSIS_EVIDENCES : "근거"
    PRODUCTS ||--o{ PRODUCT_INGREDIENTS : "구성"
    PRODUCTS ||--|| NUTRITIONS : "영양정보"

    USERS {
        bigint id PK
        varchar email UK
        varchar password "nullable — OAuth 전용 계정은 없음 (구현 추가, V14)"
        varchar nickname
        varchar status "ACTIVE/WITHDRAWN"
        varchar role "USER/ADMIN, 기본 USER (구현 추가, V11)"
        timestamp created_at
        timestamp updated_at
        timestamp withdrawn_at "탈퇴 시각, nullable"
    }

    CHILDREN {
        bigint id PK
        bigint user_id FK
        varchar name
        date birth_date
        varchar gender "nullable, MALE/FEMALE, 선택 입력 — 기획서 v1 §11.1 이슈#8(변경)"
        varchar relation_type "SELF/CHILD/FAMILY — 본인·아이·가족. SELF는 회원당 하나(부분 유니크). 기획서 §11.1 이슈#17, V18"
        timestamp created_at
        timestamp updated_at
    }

    CHILD_ALLERGIES {
        bigint id PK
        bigint child_id FK
        bigint ingredient_id FK
        varchar status "(신규) HAS/NONE/UNKNOWN — 서비스개요 원본은 컬럼 없이 존재 여부만 가정"
        timestamp updated_at
    }
    %% CHILD_ALLERGIES: UK(child_id, ingredient_id)

    INGREDIENTS {
        bigint id PK
        varchar name UK
        varchar type "ALLERGEN/ADDITIVE/NUTRIENT/ETC"
        text description
        timestamp created_at
    }

    INGREDIENT_ALIASES {
        bigint id PK
        bigint ingredient_id FK
        varchar alias_name UK "예: MSG, L-글루탐산나트륨 — 전역 유니크(한 표기는 한 성분에만 매칭)"
    }

    INGREDIENT_RULES {
        bigint id PK
        bigint ingredient_id FK
        varchar rule_type "ALLERGY/AGE/SODIUM/SUGAR/CAFFEINE/ADDITIVE"
        int min_age_month "nullable"
        varchar threshold_value "nullable, 예: 나트륨 임계치"
        varchar severity "GREEN/YELLOW/RED"
        text description
    }

    ANALYSIS_EVIDENCES {
        bigint id PK
        bigint ingredient_rule_id FK
        varchar title
        varchar source_org "예: 식품의약품안전처"
        varchar source_url
        text description
    }

    NUTRITION_THRESHOLDS {
        bigint id PK
        varchar nutrient "SODIUM/SUGAR"
        varchar basis "PER_100KCAL/PER_100G/PER_SERVING"
        int min_age_month "적용 연령 하한(포함)"
        int max_age_month "nullable, 상한(미포함)"
        numeric threshold_value
        varchar severity "GREEN/YELLOW/RED"
        varchar source_org
        varchar source_title
        varchar source_url "nullable"
        text description "사용자에게 그대로 노출되는 문구"
    }

    PRODUCTS {
        bigint id PK
        varchar barcode UK "nullable, 바코드 없는 제품 존재 가능"
        varchar name
        varchar manufacturer
        varchar brand
        varchar category
        varchar image_url
        varchar source "SELF/MFDS_API — (신규) 데이터 출처 구분 필요"
        varchar external_id "(신규) 식약처 API 원본 ID, 재조회용"
        date external_modified_on "(신규, V16) 푸드QR 최종 수정일, 카탈로그 동기화용"
        int recommended_age_month "nullable, 제조사 표기 권장연령"
        timestamp created_at
        timestamp updated_at
    }

    PRODUCT_INGREDIENTS {
        bigint id PK
        bigint product_id FK
        bigint ingredient_id FK
        int display_order
    }
    %% PRODUCT_INGREDIENTS: UK(product_id, ingredient_id)

    NUTRITIONS {
        bigint product_id PK, FK
        varchar basis "(신규) PER_100G/PER_SERVING/PER_TOTAL — PER_TOTAL은 푸드QR 실측으로 추가"
        int calories
        decimal carbohydrate
        decimal sugar
        decimal protein
        decimal fat
        decimal sodium
        numeric total_content "nullable, PER_TOTAL 해석용 총 내용량 (구현 추가, V9)"
        varchar total_content_unit "nullable, 예: g/ml (구현 추가, V9)"
    }
```

---

## 2. 확장 ERD (P1~P2 포함)

즐겨찾기, 최근 본 제품, 원재료 촬영 이력, AI 설명 캐시, 섭취 기록까지 포함한 전체 구조다.

```mermaid
erDiagram
    USERS ||--o{ FAVORITES : "저장"
    USERS ||--o{ RECENT_VIEWS : "조회"
    USERS ||--o{ RAW_INGREDIENT_SCANS : "촬영"
    USERS ||--o{ USER_OAUTH_ACCOUNTS : "연동"
    CHILDREN ||--o{ CHILD_CAUTION_INGREDIENTS : "주의성분 등록"
    CHILDREN ||--o{ INTAKE_RECORDS : "섭취"
    PRODUCTS ||--o{ FAVORITES : "저장됨"
    PRODUCTS ||--o{ RECENT_VIEWS : "조회됨"
    PRODUCTS ||--o{ INTAKE_RECORDS : "섭취됨"
    PRODUCTS ||--o{ AI_EXPLANATIONS : "설명 캐시"
    PRODUCTS ||--o{ RAW_INGREDIENT_SCANS : "매칭됨, nullable"
    RAW_INGREDIENT_SCANS ||--o{ RAW_INGREDIENT_SCAN_ITEMS : "성분 분리"
    INGREDIENTS ||--o{ RAW_INGREDIENT_SCAN_ITEMS : "매칭 대상, nullable"
    INGREDIENTS ||--o{ CHILD_CAUTION_INGREDIENTS : "참조"

    USER_OAUTH_ACCOUNTS {
        bigint id PK
        bigint user_id FK
        varchar provider "KAKAO/GOOGLE (NAVER 미구현)"
        varchar provider_user_id
        timestamp linked_at
    }

    FAVORITES {
        bigint id PK
        bigint user_id FK
        bigint product_id FK
        timestamp created_at
    }
    %% FAVORITES: UK(user_id, product_id)

    RECENT_VIEWS {
        bigint id PK
        bigint user_id FK
        bigint product_id FK
        timestamp viewed_at
    }
    %% RECENT_VIEWS: UK(user_id, product_id) — 같은 제품을 다시 보면 행을 추가하지 않고 viewed_at만 갱신

    CHILD_CAUTION_INGREDIENTS {
        bigint id PK
        bigint child_id FK
        bigint ingredient_id FK
        timestamp created_at
    }
    %% CHILD_CAUTION_INGREDIENTS: UK(child_id, ingredient_id)

    RAW_INGREDIENT_SCANS {
        bigint id PK
        bigint user_id FK
        bigint child_id FK "nullable"
        varchar image_url
        text ocr_raw_text
        bigint matched_product_id FK "nullable, 자동 매칭 실패 시 null"
        timestamp created_at
    }

    RAW_INGREDIENT_SCAN_ITEMS {
        bigint id PK
        bigint raw_ingredient_scan_id FK
        varchar raw_text "OCR 원문에서 분리된 원재료 표기 그대로"
        bigint ingredient_id FK "nullable — 매칭 실패 시 null"
        varchar match_status "MATCHED/UNMATCHED — (신규) 오픈이슈#5 결정: 매칭 실패는 '확인 필요'로 노출"
        int display_order
    }

    AI_EXPLANATIONS {
        bigint id PK
        bigint product_id FK
        varchar analysis_hash UK "product_id + 구조화된 분석결과(AnalysisResponse) 조합 해시 — 결정: 기획서 v1 §11.1 이슈#9"
        text explanation_text
        timestamp created_at
    }

    INTAKE_RECORDS {
        bigint id PK
        bigint child_id FK
        bigint product_id FK "nullable, 원재료 촬영 기반 기록 가능"
        varchar meal_type "BREAKFAST/LUNCH/DINNER/SNACK"
        date recorded_date
        timestamp created_at
    }
```

---

## 2-1. 구현 단계에서 추가된 테이블 (기획 문서에 없음)

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : "발급"

    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK "원문이 아니라 해시만 저장 (V12)"
        timestamp expires_at
        timestamp created_at
    }

    KNOWLEDGE_CHUNKS {
        bigint id PK
        varchar source_type "INGREDIENT/INGREDIENT_RULE/EVIDENCE — 코퍼스 출처 (V10)"
        bigint source_id "출처 행 id, FK 아님"
        varchar title
        varchar source_org
        varchar source_url
        text content
        vector embedding "pgvector(768)"
        timestamp created_at
        timestamp updated_at
    }

    CHAT_ANSWER_CACHE {
        bigint id PK
        varchar question_hash UK "intent + 정규화 질문 (+ 개인화 시 분석 해시) (V10)"
        varchar intent "KNOWLEDGE/PERSONALIZED/NEEDS_CONTEXT"
        bigint user_id "FK 없음"
        bigint child_id "nullable, FK 없음"
        bigint product_id "nullable, FK 없음"
        text answer_text
        text cited_chunk_ids
        timestamp created_at
    }
```

- `REFRESH_TOKENS`: 로그아웃/재발급 회전을 위해 서버가 refresh 토큰을 기억해야 해서 추가했다. 만료 행은 배치(`ExpiredRefreshTokenCleanupJob`)가 지운다.
- `KNOWLEDGE_CHUNKS`/`CHAT_ANSWER_CACHE`: RAG 챗봇용. `CHAT_ANSWER_CACHE`는 FK가 없어 DB가 삭제를 막아주지 않으므로, 아이 삭제·탈퇴 회원 파기 시 애플리케이션이 명시적으로 지운다(개인화 답변은 개인정보).

---

## 3. 테이블별 설계 메모

| 테이블 | Phase | 비고 |
|---|---|---|
| USERS | P0 | **결정: 이메일 기준 자동 병합** — 소셜 로그인 이메일이 기존 계정과 같으면 `USER_OAUTH_ACCOUNTS`로 자동 연결한다 (기획서 v1 §11.1 이슈#1). 단, provider가 이메일 인증을 보장하지 않으면 자동 연결하지 않는다. `role`(USER/ADMIN)로 운영 데이터 쓰기 권한을 나눈다 |
| CHILDREN | P0 | **프로필** 테이블이다 — 본인·아이·가족(`relation_type`, 기획서 §11.1 이슈#17). 이름은 아이 전용이던 때의 것이고 바꾸지 않는다. 월령은 저장하지 않고 `birth_date` 기준 매 요청 시 계산 (기능정의서 4.1 원칙 유지). **결정(변경): `gender`는 선택 입력으로 다시 포함한다** — 최초에는 분석 로직 미사용을 이유로 제외했으나 결정을 뒤집었다. 분석 로직에는 여전히 사용하지 않는다 (기획서 v1 §11.1 이슈#8) |
| CHILD_ALLERGIES | P0 | 원본 문서는 존재 유무만 암시하지만, 기능정의서 4.2는 "있음/없음/알 수 없음" 3단계를 명시 → `status` 컬럼 필수 |
| INGREDIENTS | P0 | 제품보다 장기적 핵심 자산 (서비스개요 11장) |
| INGREDIENT_ALIASES | P0 | 서비스개요 9장 "성분 alias 테이블" — 원본 데이터구성(10장)에는 누락되어 있었음 |
| INGREDIENT_RULES | P0 | 서비스개요 6장의 "분석 기준"을 데이터로 관리하기 위한 테이블. **결정: DB로 관리하고 운영자가 값을 수정할 수 있게 한다** (기획서 v1 §11.1) |
| ANALYSIS_EVIDENCES | P0 | 기능정의서 7장 "분석 근거 [근거 보기]" 구현을 위해 신규 추가 |
| NUTRITION_THRESHOLDS | P0 | 기능정의서 6.3 영양 분석용. `INGREDIENT_RULES`와 분리한 이유는 판정 근거가 원재료 목록이 아니라 제품의 `NUTRITIONS` 수치이기 때문이다 — 걸어둘 `ingredient_id`가 없다. `basis`가 임계치의 분모이고, `NUTRITIONS.basis`와 맞지 않으면 비교하지 않는다. 출처 컬럼은 NOT NULL — 근거를 보여줄 수 없는 임계치는 넣지 않는다 |
| PRODUCTS | P0 | `source`/`external_id`로 식약처 API 캐시 여부 구분 (서비스개요 11장 캐싱 전략). **결정: `barcode`가 없으면 `(name, manufacturer)` 조합으로 식별** (기획서 v1 §11.1) — DB 유니크 제약이 아니라 애플리케이션 레벨(`ProductService`)에서 확인한다(같은 제조사의 다른 맛/용량이 같은 이름을 가질 수 있어 하드 제약은 오탐 위험) |
| PRODUCT_INGREDIENTS | P0 | 함량(%) 컬럼은 없음 — 필요 시 향후 추가 (5장 참고) |
| NUTRITIONS | P0 | 푸드QR 실측 결과 "총 내용량당" 기준으로 내려와 `PER_TOTAL`을 추가했다. `PER_TOTAL`은 `total_content`/`total_content_unit` 없이는 해석할 수 없어 함께 저장한다 |
| FAVORITES / RECENT_VIEWS | P1 | 구조 단순, 우선순위 낮음 |
| CHILD_CAUTION_INGREDIENTS | P1 (기능정의서 4.3) | 등록/조회/삭제 API 구현됨 |
| RAW_INGREDIENT_SCANS | P0~P1 | OCR 원본 텍스트를 별도 저장해야 재분석·정확도 개선에 활용 가능 (원본 문서에 해당 테이블 없음) |
| RAW_INGREDIENT_SCAN_ITEMS | P0 | **결정: OCR 매칭 실패 원재료는 삭제/제외하지 않고 `match_status=UNMATCHED`로 남겨 "확인 필요"로 노출** (기획서 v1 §11.1). 스캔 1건에서 분리된 원재료별 매칭 결과를 저장 |
| USER_OAUTH_ACCOUNTS | P1~P2 | `(provider, provider_user_id)` UK. 카카오/구글 로그인 흐름은 구현됐고, 실제 벤더 클라이언트는 키 확보 후 연결한다 |
| AI_EXPLANATIONS | P1 | 서비스개요 8장 원칙 "AI 결과는 저장/재사용" 구현을 위한 캐시 테이블. **결정: 캐시 키 = `product_id` + 구조화된 분석결과 조합 해시** (기획서 v1 §11.1 이슈#9) — 같은 제품이라도 아이의 알레르기/연령 조건이 다르면 분석결과 조합이 달라져 별도 캐시 항목이 된다 |
| INTAKE_RECORDS | P2 | 기능정의서 14장, 최우선순위 아님 |

---

## 4. 문서 간 확인이 필요한 불일치 (해결됨 — `mieum_on_기능정의서_v2.md` 기준)

1. ~~아이 성별(gender)~~ → 최초 제외로 결정했으나 **(변경) 선택 입력으로 다시 포함.** 분석 로직에는 여전히 미사용, `CHILDREN.gender`(nullable)로 반영 (기획서 v1 §11.1 이슈#8).
2. ~~알레르기 표현 방식~~ → **HAS/NONE/UNKNOWN 3단계로 통일.** `CHILD_ALLERGIES.status`에 반영됨.
3. ~~분석 결과 캐싱 범위~~ → **`product_id` + 분석결과 조합 해시로 결정.** `AI_EXPLANATIONS.analysis_hash`에 반영됨.

---

## 5. 추가로 정리가 필요한 기획 항목

ERD 설계 과정에서 드러난 기획 결정 사항의 최신 상태는 `mieum_on_기획서_v1.md` **11장(결정 필요/오픈 이슈)**에서 관리한다. 이 문서에서는 중복 기재하지 않고 결정된 내용을 위 1~3장 스키마에 바로 반영했다.

- **결정된 항목** (기획서 v1 §11.1): 탈퇴 시 개인정보 보관 정책(1년 후 파기), 분석 규칙 운영 방식(DB 관리), OCR 매칭 실패 UX(`RAW_INGREDIENT_SCAN_ITEMS.match_status`), 바코드 없는 제품 식별 방식, 아이 성별 필드 제외, 소셜 로그인 계정 통합 정책(이메일 기준 자동 병합, `USER_OAUTH_ACCOUNTS`), AI 응답 캐시 키 설계
- **진행 중인 항목** (기획서 v1 §11.2): 식약처 Open API 커버리지 검증(1차 리서치 완료, 서비스키 발급 후 실제 검증 예정), 의료법/식품표시광고법 문구 법적 검토(보수적 문구 템플릿 우선 적용, 정식 출시 전 자문 예정) — 상세는 기획서 참고.
