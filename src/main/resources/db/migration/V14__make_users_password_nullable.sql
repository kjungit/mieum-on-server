-- 소셜 로그인(OAuth) 전용 계정은 비밀번호가 없다. 기존 데이터는 전부 값이 차 있어
-- 제약을 완화해도 안전하다 (기획서 v1 §11.1 이슈#1 — 소셜 로그인 계정 통합 정책).
ALTER TABLE users ALTER COLUMN password DROP NOT NULL;
