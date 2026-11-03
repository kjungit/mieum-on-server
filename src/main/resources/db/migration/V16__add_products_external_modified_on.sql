-- 푸드QR 카탈로그 동기화(기획서 v1 §11.1 이슈#14)가 바뀐 제품만 다시 받도록 푸드QR 최종 수정일을 저장한다.
-- 기존 푸드QR 제품은 NULL이라 첫 동기화에서 한 번씩 다시 받는다.
ALTER TABLE products ADD COLUMN external_modified_on DATE;

-- 바코드를 Product.normalizeBarcode()와 같은 형태(숫자면 앞의 0 제거)로 맞춘다. 푸드QR은 0을 채운 14자리를,
-- 스캐너는 13자리를 줘서 그대로 두면 같은 제품이 두 행으로 들어간다. 맞춘 값이 다른 행과 겹치면 건드리지 않는다.
UPDATE products p
SET barcode = ltrim(p.barcode, '0')
WHERE p.barcode ~ '^0+[0-9]*[1-9][0-9]*$'
  AND NOT EXISTS (
      SELECT 1 FROM products q
      WHERE q.id <> p.id AND ltrim(q.barcode, '0') = ltrim(p.barcode, '0'));
