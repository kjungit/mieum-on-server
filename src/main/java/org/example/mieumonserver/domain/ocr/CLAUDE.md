# domain/ocr

원재료 촬영 도메인. ERD v1 2장의 `RAW_INGREDIENT_SCANS`, `RAW_INGREDIENT_SCAN_ITEMS`를 다룬다.

## 테이블

- **RAW_INGREDIENT_SCANS**: `id`, `user_id`(FK), `child_id`(FK, nullable), `image_url`, `ocr_raw_text`, `matched_product_id`(FK, nullable), `created_at`
- **RAW_INGREDIENT_SCAN_ITEMS**: `id`, `raw_ingredient_scan_id`(FK), `raw_text`, `ingredient_id`(FK, nullable), `match_status`(MATCHED/UNMATCHED), `display_order`

## 처리 흐름

```text
사진 업로드(ImageStorage — 지금은 LocalFileImageStorage) → OCR(OcrClient) → ocr_raw_text 저장
  → 원재료 문자열 분리(IngredientTextParser)
  → RAW_INGREDIENT_SCAN_ITEMS 생성 (건별로 ingredient 매칭 시도)
  → domain/analysis 에서 분석 (GET /api/analysis/scans/{scanId}?childId=, AnalysisService.analyzeScan)
```

## 결정된 사항

- **매칭 실패 처리** (`.docs/mieum_on_기획서_v1.md` §11.1 이슈#5): 성분 DB(`INGREDIENTS`/`INGREDIENT_ALIASES`)에 매칭되지 않은 원재료 문자열도 버리지 않는다. `RAW_INGREDIENT_SCAN_ITEMS.match_status = UNMATCHED`, `ingredient_id = null`로 남기고, 나머지 매칭된 항목으로는 분석을 계속 진행한다. 매칭 실패를 이유로 전체 스캔을 실패 처리하지 않는다.

## 컨벤션

- 이미지 자체는 DB에 저장하지 않는다. `global/storage/ImageStorage`(운영은 S3 등으로 교체 예정)에 올리고 `image_url`만 저장한다.
- 아이를 삭제하면 그 아이의 스캔도 함께 삭제된다(`domain/child`의 `ChildService.delete`).
- **스캔 생성의 트랜잭션 경계** (`RawIngredientScanService.create`): OCR → 업로드는 트랜잭션 밖에서 하고, 스캔+항목 저장만 `RawIngredientScanWriter`의 트랜잭션으로 묶는다. OCR을 먼저 하는 건 OCR이 실패하면 파일을 남기지 않기 위해서고, 업로드 뒤 DB 저장이 실패하면 올린 파일을 지운다.
- 스캔 항목은 항상 `display_order`(라벨 순서)로 정렬해 조회한다(`findAllByRawIngredientScanOrderByDisplayOrderAsc`) — 정렬 없이 조회하면 PostgreSQL이 순서를 보장하지 않아 화면·분석 결과 순서가 라벨과 달라진다.
- 스캔 목록(`getMyScans`)의 매칭/미매칭 개수는 `RawIngredientScanItemRepository.countByScans`로 한 번에 집계한다 — 스캔마다 항목을 조회하지 않는다.
- `ocr_raw_text`는 파싱 이후에도 원문 그대로 보존한다 — 파싱/매칭 로직 개선 시 재분석에 쓴다.
- 매칭 로직은 `domain/ingredient`의 `INGREDIENT_ALIASES`를 조회해서 수행한다. 이 도메인 안에 성분 마스터 데이터를 복제해서 두지 않는다.
