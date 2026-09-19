-- 사용자 역할. 지금까지는 역할 개념이 없어 SecurityConfig가 "로그인했는가"까지만 물을 수 있었고,
-- 그 결과 성분/분석규칙/근거 쓰기와 챗봇 재색인을 로그인한 누구나 호출할 수 있었다.
--
-- 기존 행은 전부 USER가 된다. 첫 관리자는 마이그레이션에 이메일을 박지 않고 운영 DB에서
-- 직접 승격한다 (domain/user/CLAUDE.md 참고).
ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';
