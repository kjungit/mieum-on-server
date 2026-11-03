# 외부 키·시크릿 발급 가이드 (2026-10-11)

서버를 운영하려면 넣어야 하는 키와 시크릿, 그리고 각각을 어디서 어떻게 받는지 정리한다.
실제 값은 `.env`나 배포 환경에만 두고, 이 문서나 `.env.example`에는 절대 적지 않는다(루트 `CLAUDE.md` 절대 규칙).
변수 이름은 `src/main/resources/application.yaml`이 읽는 환경변수 기준이다.

## 한눈에 보기

| 키 | 2026-10-11 상태 | 없으면 |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | 로컬만 설정됨 | 서버가 뜨지 않는다 |
| `JWT_SECRET` | 로컬만 설정됨 | 서버가 뜨지 않는다 |
| `FOODQR_VENDOR=portal`, `MFDS_FOODQR_SERVICE_KEY` | **발급 완료** | 바코드 조회와 카탈로그 동기화가 503 |
| `AI_VENDOR=gemini`, `GEMINI_API_KEY` | 미발급 | AI 설명과 챗봇이 503 |
| `OCR_VENDOR=clova`, `CLOVA_OCR_INVOKE_URL`, `CLOVA_OCR_SECRET_KEY` | 미발급 | 원재료 촬영이 503 |
| 카카오·구글 OAuth | 설정 항목 없음 | 앱 버튼이 "준비 중" 안내만 띄운다(MVP 범위 밖) |

`*_VENDOR`가 `none`(기본값)이면 `NotConfigured*` 클라이언트가 등록돼 호출할 때마다 503(E002)을 던진다. 키를 넣을 때는 vendor 값도 함께 바꾼다.

## 1. 직접 만드는 값 (가입 불필요)

### JWT_SECRET
- `JwtTokenProvider`가 `Keys.hmacShaKeyFor`(HS256)에 넣으므로 **UTF-8 기준 32바이트 이상**이어야 한다. 짧거나 비어 있으면 서버가 기동하지 않는다.
- 생성: `openssl rand -base64 48`
- 운영과 로컬은 다른 값을 쓴다. 값을 바꾸면 발급된 모든 토큰이 무효가 되어 전원이 다시 로그인해야 한다.

### DB_URL / DB_USERNAME / DB_PASSWORD
- 운영 PostgreSQL을 준비한다. 챗봇 RAG의 `knowledge_chunks.embedding`이 `vector(768)`이므로 **pgvector 확장이 필요하다**(`V10__add_chat_rag.sql`).
- 관리형 DB를 쓴다면 pgvector를 지원하는지 먼저 확인한다. 예: Supabase, Neon, AWS RDS for PostgreSQL, 네이버 클라우드 DB for PostgreSQL.
- 스키마는 Flyway가 기동할 때 만든다(`ddl-auto: validate`).

### 도메인이 정해지면 채울 값 (키는 아님)
- 서버: `APP_BASE_URL`(OAuth 콜백 기준 주소), `APP_CORS_ALLOWED_ORIGINS`(웹 주소)
- 앱(`mieum-on-app/.env`): `EXPO_PUBLIC_API_BASE_URL`, `EXPO_PUBLIC_WEB_URL`
- 웹(`mieum-on-web/.env.local`): `NEXT_PUBLIC_API_BASE_URL`

## 2. 푸드QR (식약처) — 발급 완료

- 사이트: [푸드QR 포털](https://portal.foodqr.kr). 회원가입 → OpenAPI 활용 신청 → 승인 후 포털의 마이페이지 또는 인증키 메뉴에서 확인한다.
- 넣는 곳: `FOODQR_VENDOR=portal`, `MFDS_FOODQR_SERVICE_KEY=<인증키>`. 호출할 때 `accessKey` 쿼리 파라미터로 붙는다(`PortalFoodQrClient`).
- **공공데이터포털(data.go.kr) 키와는 다른 서비스다.** data.go.kr 키로 호출하면 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`가 난다(기획서 v1 §11.3).
- **배포 전 확인할 것: 일일 호출 한도.** 카탈로그 동기화 배치(`FoodQrCatalogSyncJob`)는 하루에 목록 API를 약 25회, 그리고 새로 생기거나 바뀐 제품마다 상세 API를 몇 번씩 호출한다. 제품 수는 `APP_FOODQR_SYNC_MAX_PRODUCTS`(기본 500)로 제한한다. 한도가 이보다 낮으면 이 값을 줄인다.

## 3. Gemini — AI 설명, 챗봇, RAG 임베딩

- 가입: Google 계정으로 [Google AI Studio](https://aistudio.google.com)에 로그인 → **Get API key** → API 키 생성. Google Cloud 프로젝트가 자동으로 연결된다.
- 넣는 곳: `AI_VENDOR=gemini`, `GEMINI_API_KEY=<키>`
- 무료 등급은 분당·일일 한도가 낮고, 입력이 Google의 모델 개선에 쓰일 수 있다. 운영에서는 결제를 연결한 유료 등급을 쓰고 약관을 확인한다.

### ⚠ 키만 넣으면 동작하지 않는다

`application.yaml`의 기본 모델 두 개가 지원 종료됐다([Gemini API deprecations](https://ai.google.dev/gemini-api/docs/deprecations)).

| 설정 | 현재 기본값 | 상태 | 후속 모델 |
|---|---|---|---|
| `GEMINI_EMBEDDING_MODEL` | `text-embedding-004` | 2026-01-14 종료 | `gemini-embedding-001` 또는 `gemini-embedding-2` |
| `GEMINI_CHAT_MODEL` | `gemini-2.0-flash` | 종료 예정일(2026-06-01)이 지났다. 지금 호출되는지는 실제로 불러 봐야 안다 | 공식 표 기준 `gemini-3.6-flash` |

키를 연결할 때 함께 할 코드 작업:
- **임베딩 차원:** 후속 임베딩 모델의 기본 출력은 3072차원이고 DB 컬럼은 `vector(768)`이다. `GeminiEmbeddingClient` 요청에 `outputDimensionality: 768`을 넣어야 한다(`domain/chat/CLAUDE.md` "임베딩 차원은 모델에 고정된다"). 옛 모델로 저장한 임베딩이 있다면 새 모델로 다시 만든다. 모델이 다르면 벡터를 서로 비교할 수 없다.
- **모델 기본값:** `application.yaml`의 기본 모델명을 후속 모델로 바꾼다.
- **키 전송 방식:** 지금은 쿼리스트링 `?key=`로 보낸다. 요청 URL이 로그에 남으면 키도 함께 남으므로 `x-goog-api-key` 헤더로 옮긴다.

## 4. 네이버 CLOVA OCR — 원재료 촬영

- 가입: [네이버 클라우드 플랫폼](https://www.ncloud.com)에 회원가입하고 결제수단을 등록한 뒤, 콘솔에서 **CLOVA OCR** 이용을 신청한다.
- 발급([도메인 가이드](https://guide.ncloud-docs.com/docs/clovaocr-domain), [Secret Key 연동 예제](https://guide.ncloud-docs.com/docs/clovaocr-example01)):
  1. 콘솔 > CLOVA OCR > Domain에서 도메인을 만든다. 서비스 타입은 **General**(리전당 1개만 만들 수 있다), 언어는 한국어로 한다.
  2. 그 도메인의 API Gateway 연동 화면에서 Secret Key **[생성]** → **[자동 연동]**을 누른다. API Gateway 이용 신청 팝업이 뜨면 확인한다. API Gateway는 따로 과금된다.
  3. 화면에 나온 **Secret Key**와 **APIGW Invoke URL**을 복사한다.
- 넣는 곳: `OCR_VENDOR=clova`, `CLOVA_OCR_SECRET_KEY=<Secret Key>`, `CLOVA_OCR_INVOKE_URL=<Invoke URL 전체>`
  - `ClovaOcrClient`는 이 URL을 손대지 않고 그대로 호출하고, Secret Key는 `X-OCR-SECRET` 헤더로 보낸다. 그래서 콘솔이 General 호출용으로 보여주는 전체 주소를 넣어야 한다([API 문서](https://api.ncloud-docs.com/docs/ai-application-service-ocr-ocr)).
- 호출 건당 과금이다. 콘솔의 [데모] 테스트도 과금된다.

## 5. 카카오·구글 로그인 — 지금은 불필요

서버의 흐름(`OAuthLoginService`, `/api/auth/oauth/{provider}/*`)은 구현돼 있다. 하지만 실제 벤더 클라이언트와 설정 항목이 아직 없고(`OAuth2ClientConfig`가 `NotConfiguredOAuth2Client`를 등록한다), 앱 버튼도 "준비 중" 안내만 띄운다. **키만 넣어서는 켜지지 않고, 벤더 클라이언트 구현과 앱 연동이 같이 필요하다.**

### 카카오
1. [Kakao Developers](https://developers.kakao.com) → 내 애플리케이션 → 애플리케이션 추가
2. 앱 키의 **REST API 키**가 client_id다. 보안 메뉴에서 **Client Secret**을 생성하고 활성화한다.
3. 카카오 로그인을 활성화하고 Redirect URI `{APP_BASE_URL}/api/auth/oauth/{provider}/callback`을 등록한다.
4. 이메일을 받으려면 동의항목에서 카카오계정(이메일)을 설정한다. 필수 동의로 하려면 비즈 앱 전환이 필요하다(개인 개발자도 할 수 있다).

### 구글
1. [Google Cloud Console](https://console.cloud.google.com)에서 프로젝트를 만든다.
2. Google Auth Platform에서 동의 화면(브랜딩, 대상)을 설정한다.
3. 클라이언트 → OAuth 클라이언트 ID를 만든다. 유형은 **웹 애플리케이션**이고, 승인된 리디렉션 URI에 위 콜백 주소를 넣는다.
4. Client ID와 Client Secret을 받는다.
- **주의:** 구글은 앱에 내장된 WebView 안의 로그인 페이지를 막는다(`disallowed_useragent`). 그래서 앱이 시스템 브라우저(`expo-web-browser`)로 인가 URL을 열도록 해야 한다.

## 6. 키는 아니지만 운영 전에 필요한 것

- **도메인과 HTTPS:** 웹, API, 앱 번들 ID(`com.anonymous.mieumonapp` → 도메인에 맞춰 변경)를 모두 이것에 맞춘다.
- **이미지 저장소:** 지금은 로컬 디스크(`IMAGE_STORAGE_DIR`)뿐이다. S3 같은 저장소로 옮기면 그 저장소의 접근 키가 추가된다(`ImageStorage` 운영 구현체는 아직 없다).
- **스토어 계정:** Apple Developer Program(연간 유료), Google Play Console(1회 등록비)
