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
| `AI_VENDOR=openai`, `OPENAI_API_KEY` | 미발급 | AI 설명과 챗봇이 503 |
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

## 3. OpenAI — AI 설명, 챗봇, RAG 임베딩

- 가입: [OpenAI Platform](https://platform.openai.com)에 가입 → Billing에서 결제수단 등록(선불 크레딧) → **API keys**에서 키 생성. 프로젝트 키를 만들고 그 프로젝트에 월 사용 한도(Limits)를 걸어 둔다.
- 넣는 곳: `AI_VENDOR=openai`, `OPENAI_API_KEY=<키>`
- 모델(바꾸지 않으면 기본값):
  - `OPENAI_CHAT_MODEL` — 기본 `gpt-4.1-mini`. AI 설명과 챗봇 답변에 쓴다. Chat Completions를 지원하는 모델이면 바꿔도 된다.
  - `OPENAI_EMBEDDING_MODEL` — 기본 `text-embedding-3-small`. 요청에 `dimensions: 768`을 넣어 DB 컬럼(`vector(768)`)에 맞춘다. `dimensions`를 지원하는 text-embedding-3 계열만 쓴다.
- API로 보낸 데이터는 기본적으로 모델 학습에 쓰이지 않는다(OpenAI API 데이터 정책). 개인정보처리방침의 "처리 위탁·국외 이전" 항목에 OpenAI(미국)를 적는다 — 제품명·성분·분석 결과가 전송된다. 아이 이름·생일은 보내지 않는다.

### 키를 넣은 뒤 한 번 할 일

1. 서버를 재시작한다.
2. ADMIN 계정으로 `POST /api/chat/reindex`를 한 번 호출한다. 성분·규칙·근거를 임베딩해 챗봇 검색용 지식을 만든다(성분 약 220개 기준, 비용은 몇 원 수준).
3. 앱에서 제품 상세의 **AI 설명 보기**를 눌러 응답이 오는지 확인한다.

임베딩 모델을 바꾸면 기존 벡터와 비교할 수 없으니 2번을 다시 한다.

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

## 7. Sentry · Slack — 오류·장애 알림 (둘 다 무료)

지금은 장애가 나면 사용자 문의로만 알 수 있다. 두 채널을 켜면 코드 변경 없이 알림이 온다(`global/alert`).

### Sentry (예외 추적)
1. sentry.io 가입 → 무료 Developer 플랜(1인, 월 오류 5,000건 — 이 규모에 충분). 프로젝트 3개: Java(서버), Next.js(웹), React Native(앱).
2. 각 프로젝트의 **DSN**을 복사해 서버 `SENTRY_DSN`·`SENTRY_ENVIRONMENT=production`, 웹 `NEXT_PUBLIC_SENTRY_DSN`, 앱 `EXPO_PUBLIC_SENTRY_DSN`(EAS 환경변수)에 넣는다.
3. Sentry → Alerts에서 "새 이슈 발생 시 이메일" 규칙은 기본으로 켜져 있다. Slack 연동(무료)을 붙이면 같은 채널로 온다.
4. 소스맵 업로드(스택트레이스를 원본 코드로 보기)는 `SENTRY_AUTH_TOKEN`이 필요하다 — 처음엔 없어도 된다.

### Slack Incoming Webhook (배치 실패·외부 연동 실패 급증)
1. Slack 무료 워크스페이스에 `#mieum-on-alerts` 채널을 만든다.
2. api.slack.com/apps → Create App → Incoming Webhooks 켜기 → 채널 선택 → 웹훅 URL 복사.
3. 서버 `SLACK_WEBHOOK_URL`에 넣는다. URL 자체가 비밀이다(아는 사람은 누구나 메시지를 보낼 수 있다).

### 그 밖에 콘솔에서 직접 켤 것
- OpenAI → Settings → Limits: 월 사용 한도와 이메일 알림. 키가 유출되면 여기서 막힌다.
- 호스팅의 업타임 체크(`/actuator/health`, 1분 간격)와 CPU·디스크 알림. 없는 호스팅이면 UptimeRobot 무료.
