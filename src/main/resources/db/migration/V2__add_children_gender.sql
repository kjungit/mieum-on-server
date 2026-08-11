-- 기획서 v1 §11.1 이슈#8 결정 변경: 아이 프로필 성별을 선택 입력 항목으로 다시 포함한다.
-- 분석 로직에서는 아직 쓰지 않으므로 nullable로 추가한다.
ALTER TABLE children ADD COLUMN gender VARCHAR(10);
