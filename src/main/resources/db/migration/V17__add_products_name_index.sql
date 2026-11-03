-- 제품 검색은 ORDER BY name, id로 한 페이지씩 읽는다(slice 페이징). 인덱스가 없으면 매 요청마다
-- 걸린 제품 전부를 DB 로캘(en_US 등) 규칙으로 정렬해서, 회원 1만·제품 2만 건 부하 테스트에서
-- 동시 사용자 400명 p95가 2.3초까지 늘었다. 결과는 perf/README.md 참고.
--
-- 정렬 규칙을 "C"(바이트 순서)로 바꾸면 비교가 싸지고 (name, id) 인덱스로 정렬 없이 앞에서부터 읽는다.
-- 한글 음절은 유니코드에서 가나다순으로 놓여 있어 한글 순서는 그대로다. 영문은 대문자가 소문자보다 앞에 온다.
ALTER TABLE products ALTER COLUMN name TYPE VARCHAR(255) COLLATE "C";

CREATE INDEX idx_products_name_id ON products (name, id);
