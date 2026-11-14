package org.example.mieumonserver.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-at-least-32-bytes-long-0123456789";

    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(SECRET, 3600000L, 1209600000L);

    @Test
    void 액세스_토큰을_생성하고_검증할_수_있다() {
        String token = jwtTokenProvider.generateAccessToken(1L, "USER");

        assertThat(jwtTokenProvider.validateAccessToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUserId(token)).isEqualTo(1L);
    }

    @Test
    void 액세스_토큰에_역할이_담긴다() {
        String token = jwtTokenProvider.generateAccessToken(1L, "ADMIN");

        assertThat(jwtTokenProvider.getRole(token)).isEqualTo("ADMIN");
    }

    @Test
    void 리프레시_토큰을_생성하고_검증할_수_있다() {
        String token = jwtTokenProvider.generateRefreshToken(2L);

        assertThat(jwtTokenProvider.validateRefreshToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUserId(token)).isEqualTo(2L);
    }

    @Test
    void 리프레시_토큰은_액세스_토큰으로_통과하지_않는다() {
        String refreshToken = jwtTokenProvider.generateRefreshToken(2L);

        assertThat(jwtTokenProvider.validateAccessToken(refreshToken)).isFalse();
    }

    @Test
    void 액세스_토큰은_리프레시_토큰으로_통과하지_않는다() {
        String accessToken = jwtTokenProvider.generateAccessToken(1L, "USER");

        assertThat(jwtTokenProvider.validateRefreshToken(accessToken)).isFalse();
    }

    @Test
    void 만료된_토큰은_검증에_실패한다() {
        JwtTokenProvider expiredTokenProvider = new JwtTokenProvider(SECRET, -1000L, -1000L);
        String expiredToken = expiredTokenProvider.generateAccessToken(1L, "USER");

        assertThat(jwtTokenProvider.validateAccessToken(expiredToken)).isFalse();
    }

    @Test
    void 위변조된_토큰은_검증에_실패한다() {
        String token = jwtTokenProvider.generateAccessToken(1L, "USER");
        String tampered = token.substring(0, token.length() - 1) + (token.endsWith("a") ? "b" : "a");

        assertThat(jwtTokenProvider.validateAccessToken(tampered)).isFalse();
    }

    @Test
    void 시크릿이_비어있으면_기동에_실패한다() {
        assertThatThrownBy(() -> new JwtTokenProvider("  ", 3600000L, 1209600000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void 같은_사용자의_리프레시_토큰은_매번_다르다() {
        // 클레임이 초 단위 시각뿐이면 같은 초에 발급한 토큰이 문자열까지 같아져
        // 저장소의 token_hash 유니크 제약에 걸린다.
        assertThat(jwtTokenProvider.generateRefreshToken(1L))
                .isNotEqualTo(jwtTokenProvider.generateRefreshToken(1L));
    }
}
