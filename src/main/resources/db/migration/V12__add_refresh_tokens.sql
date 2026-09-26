-- 로그아웃과 토큰 재발급을 위한 refresh 토큰 저장소.
--
-- 지금까지 refresh 토큰은 로그인 시 발급만 하고 아무 데도 기록하지 않아, 서버가 세션을
-- 끊을 방법이 없었다(로그아웃해도 만료 전까지 유효). 발급한 토큰을 기록해 로그아웃 시
-- 폐기하고 재발급 시 회전한다.
--
-- 원문이 아니라 해시를 저장한다 — DB가 유출돼도 그대로 세션을 탈취당하지 않게 한다.
CREATE TABLE refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
