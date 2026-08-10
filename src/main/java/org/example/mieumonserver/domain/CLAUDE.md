# domain 패키지 공통 컨벤션

이 아래 각 하위 디렉토리(`user`, `child`, `product`, `ingredient`, `ocr`, `analysis`, `activity`)는 하나의 기능(도메인) 단위 패키지다. 도메인별 상세 내용은 각 디렉토리의 `CLAUDE.md`를 참고하고, 여기서는 모든 도메인에 공통으로 적용되는 규칙만 다룬다.

## 패키지 내부 구조

도메인 하나당 아래 계층으로 다시 나눈다. 아직 계층 하위 디렉토리가 없다면 실제 클래스를 추가할 때 함께 만든다 — 코드 없는 빈 디렉토리를 미리 만들어두지 않는다.

```text
domain/{도메인명}/
├── controller/   REST API 엔드포인트. Request DTO 검증 + Service 호출 + Response DTO 변환만 담당
├── service/      비즈니스 로직
├── repository/   Spring Data JPA Repository 인터페이스
├── entity/       JPA Entity (DB 테이블 매핑)
└── dto/
    ├── request/
    └── response/
```

## 규칙

- Entity를 API Response로 직접 반환하지 않는다. 반드시 `dto/response`로 변환해서 내려준다 (루트 `CLAUDE.md` API 규칙).
- Request 검증은 컨트롤러 경계(`dto/request` + `@Valid`)에서 최대한 처리한다.
- 다른 도메인의 데이터가 필요하면 가능한 한 ID 참조 + 해당 도메인의 Service/Repository를 통해 접근한다. Entity 간 연관관계(`@ManyToOne` 등)를 걸 때는 FK 삭제 정책과 N+1 가능성을 먼저 확인한다 (루트 `CLAUDE.md` Database 규칙).
- 공통으로 쓰는 것(예외 처리, 공통 응답 포맷, `BaseEntity` 등)은 이 패키지에 두지 않고 `global` 패키지를 사용한다.
- 각 도메인이 다루는 정확한 테이블/컬럼은 프로젝트 루트의 `mieum_on_erd_v1.md`가 원본이다. 기획 배경과 결정 사항은 `mieum_on_기획서_v1.md` 11장을 참고한다. 이 문서들과 코드가 어긋나면 ERD/기획서를 먼저 갱신하고 코드를 맞춘다.

## 테스트

이 패키지 아래에 Entity/Service/Controller를 추가할 때는 테스트를 같은 작업 안에서 함께 작성한다. 상세 기준은 `src/test` 쪽 `CLAUDE.md` 참고.
