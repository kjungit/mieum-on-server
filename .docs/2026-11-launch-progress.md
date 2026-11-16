# 미음:ON 출시 진행 현황과 남은 단계

작성: 2026-11-16. 출시 준비 작업에서 지금까지 한 일, 정해진 것, 앞으로 할 일을 한곳에 정리한다. 진행하면서 체크박스를 갱신한다.

관련 문서
- 출시 직접 처리 가이드 (Claude Docs): https://claude.ai/artifact/9S3VdFYctw218HgcyCaspk — 단계별 클릭 순서. 이 문서와 내용이 겹치면 **이 파일이 최신**이다(호스팅 결정이 바뀌었다).
- 출시 전 최종 점검 (Claude Docs): https://claude.ai/artifact/6xoknYnLX3NYFzmokctCcW — 세 저장소 감사 결과(2026-11-10)
- 배포 전 직접 처리할 일 (Claude Docs, 2026-11-03): https://claude.ai/artifact/K4YEzg7f2VbJZAyVHH9Wcr — 초기 버전. 내용이 일부 지났다
- 외부 키 발급 절차: `.docs/2026-10-external-keys-guide.md` (§3 OpenAI, §7 Sentry·Slack)
- 성능 테스트: `perf/README.md`

---

## 1. 결정된 것

| 항목 | 결정 | 날짜 | 이유 |
| --- | --- | --- | --- |
| 서비스 대상 | 영유아 부모 → 본인·가족(프로필 전환 방식) | 11-10 | 기획서 §1, §11.1 이슈#17 |
| 도메인 | **구매 보류.** 호스팅이 주는 주소로 출시 | 11-15 | 나중에 사면 커스텀 도메인 추가 + 앱 업데이트 한 번. 예전 주소는 계속 동작 |
| 번들 ID / 패키지명 | **`com.mieumon.app`** (iOS·Android 동일) | 11-15 | 스토어 등록 후 변경 불가라 먼저 고정. 도메인 소유와 무관 (앱 #14) |
| 출시 순서 | **Google Play 먼저**, iOS는 나중 | 11-15 | |
| 서버 호스팅 | **Oracle Cloud Always Free** (ARM VM) | 11-16 | 월 0원. 서버 관리는 직접 |
| DB | **Neon 무료** (PostgreSQL 16 + pgvector) | 11-16 | 0.5GB, 초기에 충분 |
| 웹 호스팅 | **Vercel Hobby** (무료) | 11-16 | 수익 모델이 없는 지금은 약관상 비상업 용도. 광고·유료화를 붙이면 VM으로 옮기거나 Pro($20/월) |
| HTTPS 주소 | Caddy + `sslip.io`(IP 기반 무료 호스트명) | 11-16 | 도메인 없이 HTTPS |
| AI | OpenAI 사용 (유료, 소액). Data residency는 기본값 | 11-16 | 서울 리전은 전용 엔드포인트·모델 제약 확인이 필요해 보류 |
| OCR (CLOVA) | 나중에 | 11-16 | 키가 없으면 원재료 촬영만 503, 나머지는 동작 |
| 오류 추적·알림 | Sentry 무료(조직 `mieum-on`, US 리전) + Slack 무료 | 11-16 | |
| 진행 원칙 | 키를 모두 받고, 본인 폰에서 전체 테스트한 뒤 비공개 테스트 업로드 | 11-16 | 비공개 테스트 14일 동안에도 빌드는 교체 가능 |

예상 비용: 시작 시 Google Play 등록 $25(1회). 매달 OpenAI $5~20 외에는 0원. iOS를 올릴 때 Apple $99/년.

---

## 2. 지금까지 한 일

### 2-1. 코드 (모두 `dev`에 머지됨)

| 날짜 | 저장소 | PR | 내용 |
| --- | --- | --- | --- |
| 11-03~04 | 서버 | #41 #42 #43 #45 #46 #47 | 배포 준비(업로드 한도·health·Dockerfile), 검색 500 수정, slice 페이징 + V17 인덱스 |
| 11-04 | 서버 | #49 | AI를 Gemini → OpenAI로 교체 |
| 11-04 | 앱·웹 | 앱 #10, 웹 #11 | 뒤로가기·외부 링크·오프라인 화면·동의 체크·오류 화면 등 출시 차단 항목 |
| 11-04 | 서버 | #50 #51 | 카테고리 캐시, 검색 앞 3페이지 캐시(정합성: 쓰기 시 커밋 뒤 전체 비움) |
| 11-10 | 서버 | #48 | 회원 1만 명 성능 테스트 환경·결과 (`perf/`) |
| 11-10 | 세 저장소 | 서버 #52, 웹 #12, 앱 #11 | 본인·가족 프로필, 가입 시 생년월일·본인 프로필 자동 생성, 만 14세 미만 가입 거부, 성인 영양 임계치(V18) |
| 11-11 | 세 저장소 | 서버 #53, 웹 #13, 앱 #12 | 출시 전 최종 점검 수정 19건(성인 영양 판정 환산, 챗봇 프롬프트, 예외 상태 코드, 시간대, 호출 제한, 업로드 형식 검증, safe-area, 다크 모드, 이미지 리사이즈 등) |
| 11-14 | 세 저장소 | 서버 #54, 웹 #14, 앱 #13 | Sentry 연동(세 곳) + 서버 Slack 알림(외부 연동 실패 급증·배치 실패) |
| 11-15 | 앱 | #14 | 번들 ID `com.mieumon.app` |

열려 있는 PR: 예전 release PR(서버 #44, 웹 #9, 앱 #8)은 내용이 많이 바뀌어 출시 직전에 닫고 새로 만든다.

### 2-2. 직접 처리 (사용자)

- [x] Sentry 가입, 조직 `mieum-on`(US), 프로젝트 3개 생성, DSN 3개 보관 — `mieum-on-server`(Java), `mieum-on-web`(Next.js), `mieum-on-app`(React Native). Error monitoring만, 알림은 High priority + Email
- [x] Slack 워크스페이스, 채널 `#mieum-on-alerts`, 앱 `mieum-on`의 Incoming Webhook URL 보관
- [ ] OpenAI: 미음:ON 전용 프로젝트 생성 중 → 키 발급 (← **지금 여기**)

---

## 3. 앞으로 할 일

순서대로 진행한다. **[나]**는 직접 할 일, **[Claude]**는 알려주면 코드로 반영하는 일이다.

### 3-1. 외부 키 마무리

- [ ] **[나] OpenAI 키**
  1. Billing에 결제 수단 등록, $5~10 충전
  2. Limits → Monthly budget $10~20, 알림 이메일 켜기
  3. API keys → Create new secret key
     - Owned by: Service account
     - Name: `mieum-on-server`
     - Project: 미음:ON 전용 프로젝트
     - Permissions: All (또는 Restricted에서 Model capabilities만 Write)
  4. `sk-...`를 바로 복사해 `OPENAI_API_KEY`로 보관 (한 번만 보임)
- [ ] **[나] JWT_SECRET** — 터미널에서 `openssl rand -base64 48`. 결과를 `JWT_SECRET`으로 보관. 한 번 정하면 바꾸지 않는다(바꾸면 전원 로그아웃)
- [ ] **[나] 푸드QR 키 확인** — 포털에서 유효기간·일일 호출 한도 확인. 첫 적재는 하루 약 2,000회(제품 500개 × 4회)를 호출한다
- [ ] (나중) CLOVA OCR — 네이버 클라우드 → CLOVA OCR → 도메인(General, Basic) → Secret Key + APIGW Invoke URL

보관 원칙: 비밀번호 관리자나 로컬 메모에만 둔다. 채팅·커밋·스크린샷에 넣지 않는다.

### 3-2. 계정 만들기

- [ ] **[나] Oracle Cloud** (cloud.oracle.com)
  - 홈 리전 **South Korea Central (Seoul)**. 카드 등록은 본인 확인용이며 Always Free 범위에서는 과금되지 않는다
  - 가입 후 VM은 아직 만들지 않는다(3-4에서 순서대로)
  - 서울 리전에 ARM 자원이 부족하면 생성이 실패할 수 있다. 그때는 다시 시도하거나 Chuncheon 리전을 검토한다
- [ ] **[나] Neon** (neon.tech)
  - GitHub로 가입 → 프로젝트 `mieum-on`, PostgreSQL 16, 리전 **AWS Singapore**(서울에서 약 70ms)
  - Connection string을 보관 (`postgresql://user:pass@host/db?sslmode=require`)
- [ ] **[나] Vercel** (vercel.com) — GitHub로 가입. 프로젝트 연결은 3-5에서
- [ ] **[나] Google Play Console** (play.google.com/console) — 개인 개발자 $25
  - 신원 확인에 며칠 걸릴 수 있으니 일찍 신청한다
  - **비공개 테스트 테스터 20명**(Google 계정 이메일)을 미리 모은다. 3-8에서 14일 연속 참여가 필요하다

### 3-3. [Claude] 배포 설정 PR

계정이 준비됐다고 알려주면 올린다.
- 서버 `deploy/`
  - `docker-compose.yml`: 서버 컨테이너, `/app/uploads` 볼륨, 재시작 정책
  - `Caddyfile`: `api.<VM IP>.sslip.io` HTTPS 자동 발급, 8080으로 프록시
  - `.env` 틀: 실제 값은 VM에만 둔다
  - VM 초기 설정 스크립트: Docker 설치, 방화벽 80/443
- 서버 GitHub Actions: `main` 푸시 시 ARM 이미지를 빌드하고 VM에 SSH로 배포. 필요한 GitHub Secrets 목록도 함께 정리한다
- 웹: Vercel 설정 확인(빌드 명령, 환경변수 목록)
- Neon 연결 시 Flyway가 V10에서 `CREATE EXTENSION vector`를 실행하므로 권한을 확인한다. Neon 기본 계정은 가능하다

### 3-4. [나] 서버 띄우기 (Oracle VM)

PR의 `deploy/README`에 명령어를 그대로 적어 둔다. 개요는 이렇다.
1. Compute → Create instance
   - Shape **VM.Standard.A1.Flex**: 2 OCPU, 12GB
   - 이미지 Ubuntu 24.04 (aarch64)
   - SSH 키를 만들어 내려받는다
2. Networking → 기본 VCN의 Security List에 TCP 80, 443 Ingress를 추가한다. VM 안의 iptables도 연다(스크립트가 처리)
3. VM에 SSH로 접속 → 초기 설정 스크립트를 실행 → `deploy/.env`에 환경변수 입력(아래 표)
4. `docker compose up -d` → 로그에 `Successfully applied 18 migrations`, `Started MieumOnServerApplication`가 보이는지 확인
5. 브라우저에서 `https://api.<IP>.sslip.io/actuator/health` → `{"status":"UP"}`

서버 환경변수

| 변수 | 값 |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://<neon host>/<db>?sslmode=require` |
| `DB_USERNAME`, `DB_PASSWORD` | Neon |
| `JWT_SECRET` | 3-1 |
| `APP_BASE_URL` | `https://api.<IP>.sslip.io` |
| `APP_CORS_ALLOWED_ORIGINS` | Vercel 주소 `https://<project>.vercel.app` (3-5 이후 입력) |
| `AI_VENDOR`, `OPENAI_API_KEY` | `openai`, 3-1 |
| `FOODQR_VENDOR`, `MFDS_FOODQR_SERVICE_KEY` | `portal`, 키 |
| `OCR_VENDOR` | `none` (CLOVA를 받으면 `clova` + `CLOVA_OCR_INVOKE_URL`, `CLOVA_OCR_SECRET_KEY`) |
| `SENTRY_DSN`, `SENTRY_ENVIRONMENT` | server DSN, `production` |
| `SLACK_WEBHOOK_URL` | 웹훅 URL |
| `APP_BATCH_ENABLED` | `true` |
| `APP_RATE_LIMIT_ENABLED` | `true` |

### 3-5. [나] 웹 배포 (Vercel)

1. Vercel → Add New → Project → `mieum-on-web` 저장소 → Production Branch `main`
2. 환경변수
   - `NEXT_PUBLIC_API_BASE_URL=https://api.<IP>.sslip.io` (http면 빌드가 일부러 실패한다)
   - `NEXT_PUBLIC_SENTRY_DSN`=web DSN
   - `NEXT_PUBLIC_SENTRY_ENVIRONMENT=production`
3. Deploy → `https://<project>.vercel.app/privacy`, `/terms`가 브라우저에서 열리는지 확인
4. 서버 `.env`의 `APP_CORS_ALLOWED_ORIGINS`에 이 주소를 넣고 서버를 재시작한다

### 3-6. [나] 데이터 채우기와 기능 확인

- [ ] 최초 관리자
  1. 앱이나 API로 본인 계정을 가입시킨다
  2. Neon SQL Editor에서 `UPDATE users SET role = 'ADMIN' WHERE email = '<본인>';` 실행
  3. 다시 로그인한다
- [ ] 푸드QR 동기화 — 서버가 떠 있으면 매일 05:00에 500개씩 자동으로 받는다. 약 2,500개라 **5일**이 걸리니 서버를 최대한 빨리 띄운다. 다음 날 검색 결과가 나오는지 확인하고, 실패하면 Slack에 알림이 온다
- [ ] OpenAI 확인
  1. 관리자 토큰으로 `POST /api/chat/reindex`를 한 번 호출한다
  2. 앱에서 제품의 "AI 설명 보기"를 누르고, 챗봇에 한 번 질문한다. 실제 OpenAI 호출은 이때가 처음이다
- [ ] Sentry 확인 — 서버 로그에 `Sentry 오류 추적을 켰습니다`가 있는지 본다. 테스트 오류를 한 번 일으켜 Issues에 뜨는지는 Claude가 같이 확인한다
- [ ] Sentry ↔ Slack 연결(선택) — Settings → Integrations → Slack → 각 프로젝트 알림 규칙에 `#mieum-on-alerts`를 추가한다

### 3-7. [나] 앱 테스트 빌드 (본인 폰)

```
git checkout dev && git pull
npx eas-cli login
npx eas-cli init                 # app.json에 projectId 추가 → 커밋(또는 Claude에게 PR 요청)
npx eas-cli env:create --environment preview --name EXPO_PUBLIC_API_BASE_URL --value https://api.<IP>.sslip.io --visibility plaintext
npx eas-cli env:create --environment preview --name EXPO_PUBLIC_WEB_URL --value https://<project>.vercel.app --visibility plaintext
npx eas-cli env:create --environment preview --name EXPO_PUBLIC_SENTRY_DSN --value <app DSN> --visibility plaintext
npx eas-cli env:create --environment preview --name EXPO_PUBLIC_SENTRY_ENVIRONMENT --value preview --visibility plaintext
# production 환경에도 같은 4개(ENVIRONMENT=production)
npx eas-cli build --profile preview --platform android   # APK → 폰에 설치
```

폰에서 확인할 것
- [ ] 가입(생년월일) → 홈에 선택기 없이 "내 기준으로 분석해요"
- [ ] 검색 → 제품 상세 → 분석·근거 → AI 설명
- [ ] 아이 프로필 추가 → 홈 칩 전환 → 같은 제품의 등급이 바뀌는지
- [ ] 즐겨찾기·최근 본 제품·비교
- [ ] 원재료 촬영 → CLOVA 키가 없으면 "지금 이용할 수 없어요"가 뜨는 게 정상
- [ ] Android 하드웨어 뒤로가기, 외부 링크(근거 출처)가 브라우저로 열리는지
- [ ] 하단 탭이 시스템 바와 겹치지 않는지, 다크 모드
- [ ] 비행기 모드 → 오프라인 화면 → 다시 시도
- [ ] 마이페이지 → 회원 탈퇴
- [ ] 문제가 있으면 Claude에게 알리고 수정 → 다시 빌드

### 3-8. [나] Google Play 비공개 테스트 (14일)

1. `npx eas-cli build --profile production --platform android`
   - Keystore를 생성할지 물으면 **Yes**
   - 끝나면 `npx eas-cli credentials`로 키스토어를 내려받아 따로 백업한다. 잃으면 업데이트를 올릴 수 없다
2. Play Console → 앱 만들기
   - 이름: 미음:ON
   - 기본 언어: 한국어
   - 앱 / 무료
3. 첫 AAB 업로드에서 패키지명 `com.mieumon.app`이 등록된다. 이미 사용 중이라고 나오면 Claude에게 알린다(이름을 바꾸고 다시 빌드)
4. 테스트 → 비공개 테스트 → 트랙 생성 → 테스터 20명 이메일 → AAB 업로드 → 출시. 테스터에게 참여 링크를 보낸다
5. **14일 연속 20명 이상 참여**가 지나면 "프로덕션 액세스 신청"이 열린다
6. 이 기간에도 빌드는 교체할 수 있다(수정 → 다시 빌드 → 같은 트랙에 업로드)

### 3-9. 14일 동안 병행할 일

- [ ] **[나] 아이콘·스플래시** — 1024×1024 PNG(투명 없음). Android 적응형 아이콘은 전경 1024×1024에 내용을 가운데 66% 안에 둔다. 파일을 주면 **[Claude]**가 `assets/images`와 `app.json`에 반영한다
- [ ] **[나] 스토어 등록 정보** (Play Console → 스토어 등록정보)
  - 짧은 설명(80자)
  - 자세한 설명
  - 휴대전화 스크린샷 3~8장: 홈, 검색, 제품 분석, 프로필, 촬영
  - 그래픽 이미지 1024×500
  - 카테고리: 건강/운동 또는 식음료
- [ ] **[나] 앱 콘텐츠**
  - 개인정보처리방침 URL: `https://<project>.vercel.app/privacy`
  - 광고: 없음
  - 앱 액세스 권한: 심사용 테스트 계정 아이디·비밀번호를 적는다. 그 계정에는 아이 프로필과 알레르기(우유)를 미리 등록해 둔다
  - 콘텐츠 등급 설문
  - 타겟층: 18세 이상 또는 13세 이상. 아동 대상 앱으로 고르면 가족 정책 심사가 추가된다
  - 데이터 보안 양식
    - 수집 항목: 이메일, 이름, 생년월일, 건강 정보(알레르기), 사진, 앱 활동, 오류 로그
    - 전송 중 암호화: 예
    - 삭제 요청: 가능(앱 내 탈퇴)
    - 광고·추적: 없음
- [ ] **[나] 법무 검토** — 가이드 8절의 질문 목록을 그대로 전달한다
  - 만 14세 미만 가입 거부만으로 충분한지
  - 민감정보 동의 문구와 동의 기록 보관 의무
  - 국외 이전 고지: OpenAI·Sentry(미국), Neon(싱가포르), Vercel(글로벌)
  - 의료 면책 문구
  - 결과 문구를 주면 **[Claude]**가 `/privacy`·`/terms`·앱 동의 문구에 반영한다. 웹만 다시 배포하면 되고 앱은 영향이 없다
- [ ] **[Claude]** 아이콘이 바뀌면 production 빌드를 다시 해서 트랙에 업로드하도록 안내

### 3-10. 정식 출시 (Android)

1. **[Claude]** 세 저장소에 `dev → main` release PR을 만든다. 예전 #44·#9·#8은 닫는다. 머지하면 서버는 Actions로, 웹은 Vercel로 자동 배포된다
2. **[나]** health UP, `/privacy` 열림, Sentry에 새 릴리스가 잡히는지 확인
3. **[나]** Play Console → 프로덕션 액세스 신청(테스트 결과 설문) → 승인 → 프로덕션 트랙에 출시
4. **[나]** 스토어에서 받아 한 바퀴 확인

### 3-11. 출시 후 첫 주 (매일 5분)

| 볼 곳 | 이상 신호 |
| --- | --- |
| Sentry Issues (3개) | 같은 오류가 여러 사용자에게 → Claude에게 전달 |
| Slack `#mieum-on-alerts` | "외부 연동 실패 급증: OpenAI" → 키·한도 확인. 동기화 실패 → 푸드QR 포털 확인 |
| OpenAI Usage | 사용자 수에 비해 비용이 급증하면 키 유출을 의심 → 키 교체 |
| Oracle VM | 디스크 사용량(`df -h`) 80%가 넘으면 사진 저장소를 S3로 전환할 시점 |
| Neon | 저장 용량 0.5GB 근접 → 유료($19) 또는 VM 내 PostgreSQL로 이전 |
| Play Console | 크래시·ANR, 리뷰 |

### 3-12. 나중에

- iOS: Apple Developer($99/년) → `eas build --platform ios` → TestFlight → 심사. 소셜 로그인을 넣으면 Sign in with Apple도 필수
- CLOVA OCR 키 → 원재료 촬영 켜기
- 도메인 구매 → 커스텀 도메인 연결 + 앱 업데이트 한 번
- 광고·유료화를 붙이면 웹을 Vercel Pro로 올리거나 VM으로 이전
- Sentry 소스맵 업로드(`SENTRY_AUTH_TOKEN`)
- 카메라 바코드 스캔 (지금은 번호 입력 방식)
