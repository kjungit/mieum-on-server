# Project: Mieum-On Server

## Critical Rules (절대 규칙)

- 프로덕션 DB에 직접 쿼리 금지 — 반드시 staging 환경에서 먼저 테스트
- `.env`, `credentials.json` 등 시크릿 파일을 Git에 커밋 금지
- `main` 브랜치에 직접 push 금지 — dev에서 feature브랜치를 만들고 반드시 feature 브랜치에서 작업 후 dev로 PR을 통해 merge
- 기존 API 계약(API URL, HTTP Method, Request/Response 구조)을 임의로 변경하지 않는다.
- DB 스키마 변경이 필요한 경우 기존 데이터와 마이그레이션 영향을 반드시 확인한다.
- 작업 전 기존 코드의 구조와 패턴을 먼저 확인하고, 프로젝트의 기존 컨벤션을 우선한다.
- 요청받지 않은 대규모 리팩토링이나 라이브러리 변경을 하지 않는다.

## Repository Structure (레포지토리 구조)

현재 작업 디렉터리는 `mieum-on-server`이다.

```text
mieum-on-server/
├── .docs/                         작업 기록 등 부가 문서
│   ├── mieum_on_기획서_v1.md      서비스 방향/원칙/로드맵 (기획)
│   ├── mieum_on_기능정의서_v2.md   기능 상세 (P0/P1/P2)
│   └── mieum_on_erd_v1.md         데이터 모델 (ERD)
├── src/main/java/org/example/mieumonserver/
│   ├── batch/                     주기 실행 작업 (데이터 파기/정리) (CLAUDE.md 있음)
│   ├── global/                    설정, 예외처리, 공통 응답 등 (CLAUDE.md 있음)
│   └── domain/                    도메인별 패키지 (CLAUDE.md 있음)
│       ├── user/                  회원 (CLAUDE.md)
│       ├── child/                 아이 프로필 (CLAUDE.md)
│       ├── product/               제품 (CLAUDE.md)
│       ├── ingredient/            성분/분석규칙/근거 (CLAUDE.md)
│       ├── ocr/                   원재료 촬영 (CLAUDE.md)
│       ├── analysis/              분석 엔진/AI 설명 (CLAUDE.md)
│       ├── activity/              즐겨찾기/최근본제품/섭취기록, P1~P2 (CLAUDE.md)
│       └── chat/                  RAG 챗봇 검색 (CLAUDE.md)
├── src/test/java/org/example/mieumonserver/CLAUDE.md   테스트 컨벤션
└── CLAUDE.md
```

각 도메인 디렉토리의 `CLAUDE.md`에는 해당 도메인이 다루는 ERD 테이블, 확정된 기획 결정 사항, 아직 미정인 부분이 정리되어 있다. 해당 디렉토리에서 작업할 때는 그 내용을 먼저 확인한다.

프론트엔드 프로젝트는 별도의 Git repository이며 `mieum-on-server`와 같은 상위 디렉터리에 위치한다.

```text
mieum-on/
├── mieum-on-server/    ← 현재 레포지토리 (Backend)
└── mieum-on-app/       ← Frontend 레포지토리
```

현재 위치가 `mieum-on-server`인 경우:

```bash
cd ..
```

를 실행하면 `mieum-on-app`에 접근할 수 있다.

프론트엔드 코드나 API 연동 상태를 확인해야 하는 경우 `../mieum-on-app`을 참고한다.

**중요:**

- `mieum-on-server`와 `mieum-on-app`은 서로 다른 Git repository이다.
- 서버 작업은 기본적으로 `mieum-on-server`에서 수행한다.
- 프론트엔드 코드를 수정해야 하는 경우 `../mieum-on-app`으로 이동해서 작업한다.
- 서버 repository에서 프론트엔드 파일을 새로 생성하거나 복사하지 않는다.
- 프론트엔드와 백엔드의 API 계약을 변경할 경우 양쪽 코드를 확인한다.

## Architecture (아키텍처)

백엔드와 프론트엔드를 분리한 구조이다.

```text
mieum-on-server/
└── Backend

../mieum-on-app/
└── Frontend
```

### Backend

- REST API 서버
- 클라이언트는 HTTP API를 통해 서버와 통신
- 인증/인가, 비즈니스 로직, 데이터 접근을 서버에서 담당
- DB 접근은 서버에서만 수행

### Frontend

프론트엔드는 별도 repository인 `../mieum-on-app`에서 관리한다.

프론트엔드의 구현이나 API 사용 방식을 확인해야 할 경우 해당 repository를 직접 확인한다.

## Development Rules (개발 규칙)

### API
API를 추가하거나 수정할 때 다음 사항을 함께 고려한다.

1. HTTP Method가 REST 의미에 맞는지 확인
2. Request DTO와 Response DTO를 명확하게 분리
3. Entity를 API Response로 직접 반환하지 않는다.
4. Validation은 가능한 한 경계 계층에서 수행한다.
5. 예외 상황에 대한 HTTP Status와 Error Response 구조를 기존 프로젝트 규칙에 맞춘다.
6. 기존 API와 일관된 네이밍을 사용한다.

### Database
- Entity 변경 전에 기존 DB 구조와 관계를 확인한다.
- FK 관계와 삭제 정책을 확인한다.
- N+1 문제가 발생할 가능성을 확인한다.
- 불필요한 조회를 최소화한다.
- DB 스키마 변경 시 migration 가능성을 고려한다.
- 개발 중인 기능이라도 실제 데이터가 존재한다고 가정하고 안전하게 변경한다.

### Security
- 인증/인가 로직을 우회하는 코드를 작성하지 않는다.
- 비밀번호, JWT Secret, OAuth Client Secret 등의 민감 정보를 코드에 하드코딩하지 않는다.
- 인증이 필요한 API는 기존 Security 정책과 일관되게 처리한다.
- 로그에 access token, refresh token, password 등의 민감 정보를 출력하지 않는다.

## Code Style (코드 스타일)
- 기존 프로젝트의 코드 스타일과 구조를 우선한다.
- 새로운 패턴을 도입하기 전에 기존 구현을 확인한다.
- 의미 없는 추상화를 만들지 않는다.
- 하나의 클래스가 지나치게 많은 책임을 가지지 않도록 한다.
- DTO, Entity, Service, Repository의 책임을 명확하게 분리한다.
- 변수명과 메서드명은 역할이 명확하게 드러나도록 작성한다.
- 주석은 코드만 보고 이해하기 어려운 **이유(Why)** 를 설명할 때 사용한다.
- 단순히 코드의 동작을 그대로 설명하는 주석은 작성하지 않는다.

## Git Rules (Git 규칙)

### Branch

```text
main
 └── dev
      └── feature/*
      └── fix/*
      └── refactor/*
      └── chore/*
```

작업은 반드시 `dev`에서 딴 별도의 브랜치에서 진행한다.

예:

```bash
git checkout -b feature/user-login dev
```

### Commit

커밋 메시지는 변경 목적이 명확하게 드러나도록 작성한다.

예:

```text
feat: 회원 로그인 API 구현
fix: JWT 인증 오류 수정
refactor: 사용자 조회 로직 개선
docs: API 문서 수정
test: 회원 서비스 테스트 추가
```

### Pull Request

`main`/`dev`에 직접 push하지 않는다. PR의 base는 `dev`다.

작업 순서:

```text
feature branch
    ↓
commit
    ↓
push
    ↓
Pull Request
    ↓
review
    ↓
dev merge
```

## Testing (테스트)

코드를 수정한 경우 가능한 범위에서 반드시 테스트한다.

특히 다음 변경은 테스트를 우선한다.

- 인증/인가
- 회원가입/로그인
- 결제/주문 등 핵심 비즈니스 로직
- DB 조회 및 수정
- API Request/Response 변경
- 예외 처리

테스트 실패를 단순히 무시하거나 테스트를 삭제해서 통과시키지 않는다.

## Build & Test Commands (빌드/테스트)

프로젝트의 실제 `package`, `build.gradle`, `gradle.properties` 등의 설정을 먼저 확인한 후 명령어를 실행한다.

예상 명령어:

```bash
./gradlew build
./gradlew test
```

특정 테스트만 실행할 경우:

```bash
./gradlew test --tests "패키지.테스트클래스"
```

프로젝트에 정의된 실제 Gradle task와 설정을 우선한다.

### CI

`dev`/`main`으로의 PR과 push에서 `.github/workflows/ci.yml`이 PostgreSQL 서비스 컨테이너를 띄우고 `./gradlew build`(컴파일+테스트)를 실행한다. PR에는 Jacoco 커버리지 코멘트가 자동으로 달리고, 커버리지 임계치(`jacocoTestCoverageVerification`, 현재 60%)는 `build.gradle`에서 `check`에 연결돼 있어 미달 시 빌드가 실패한다 — 새 코드를 추가할 때는 테스트를 함께 작성해야 CI가 통과한다.

## Working Process (작업 방식)
Claude는 코드를 수정하기 전에 다음 순서로 작업한다.

1. 현재 프로젝트 구조 확인
2. 관련 클래스 및 기존 구현 확인
3. 필요한 경우 `../mieum-on-app`의 관련 프론트 코드 확인
4. 기존 API/DB/인증 구조 확인
5. 변경 범위를 최소화하여 구현
6. 테스트 및 빌드 실행
7. 변경 사항과 잠재적인 부작용 확인

### 프론트엔드 연동 작업

API를 변경하거나 새 API를 추가하는 경우:

```text
mieum-on-server
       ↓
API 구현
       ↓
API Request / Response 확인
       ↓
../mieum-on-app 확인
       ↓
프론트엔드 사용 방식 확인
       ↓
필요한 경우 양쪽 계약 일치 여부 검증
```

프론트엔드 구현을 추측하지 않는다.
프론트엔드 동작을 알아야 하는 경우 반드시:

```bash
cd ../mieum-on-app
```

으로 이동하여 실제 코드를 확인한다.

## Important Context (중요 컨텍스트)
이 프로젝트는 프론트엔드와 백엔드가 별도의 Git repository로 관리된다.

```text
mieum-on-server  → Backend
mieum-on-app     → Frontend
```

따라서 Claude가 현재 서버 repository에서 작업할 때 프론트엔드가 보이지 않는다고 해서 프론트엔드 코드가 없는 것으로 판단하지 않는다.
필요한 경우:

```bash
cd ../mieum-on-app
```

으로 이동하여 프론트엔드 코드를 확인한다.
두 repository의 변경 사항은 각각 독립적으로 관리한다.