-- 탈퇴하는 순간 비식별화하도록 바뀌기 전(기획서 v1 §11.1 이슈#13)에 탈퇴한 계정도 같은 상태로 맞춘다.
-- 그대로 두면 이 사람들은 보관기간이 끝날 때까지 같은 이메일·소셜 계정으로 다시 가입할 수 없다.
-- 값은 User.withdraw()와 같아야 한다.
DELETE FROM user_oauth_accounts
WHERE user_id IN (SELECT id FROM users WHERE status = 'WITHDRAWN');

UPDATE users
SET email = 'withdrawn:' || id,
    nickname = '탈퇴회원',
    password = NULL
WHERE status = 'WITHDRAWN';
