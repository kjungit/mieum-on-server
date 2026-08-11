package org.example.mieumonserver.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-at-least-32-bytes-long-0123456789";

    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(SECRET, 3600000L, 1209600000L);

    @Test
    void 액세스_토큰을_생성하고_검증할_수_있다() {
        String token = jwtTokenProvider.generateAccessToken(1L);

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUserId(token)).isEqualTo(1L);
    }

    @Test
    void 리프레시_토큰을_생성하고_검증할_수_있다() {
        String token = jwtTokenProvider.generateRefreshToken(2L);

        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUserId(token)).isEqualTo(2L);
    }

    @Test
    void 만료된_토큰은_검증에_실패한다() {
        JwtTokenProvider expiredTokenProvider = new JwtTokenProvider(SECRET, -1000L, -1000L);
        String expiredToken = expiredTokenProvider.generateAccessToken(1L);

        assertThat(jwtTokenProvider.validateToken(expiredToken)).isFalse();
    }

    @Test
    void 위변조된_토큰은_검증에_실패한다() {
        String token = jwtTokenProvider.generateAccessToken(1L);
        String tampered = token.substring(0, token.length() - 1) + (token.endsWith("a") ? "b" : "a");

        assertThat(jwtTokenProvider.validateToken(tampered)).isFalse();
    }
}
