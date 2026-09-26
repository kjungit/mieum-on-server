package org.example.mieumonserver.batch;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.example.mieumonserver.domain.user.entity.RefreshToken;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ExpiredRefreshTokenCleanerTest {

    @Autowired
    private ExpiredRefreshTokenCleaner cleaner;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 만료된_토큰만_지우고_살아있는_토큰은_남긴다() {
        LocalDateTime now = LocalDateTime.now();
        save("expired-hash", now.minusDays(1));
        save("alive-hash", now.plusDays(1));
        entityManager.flush();

        long deleted = cleaner.deleteExpired(now);
        entityManager.flush();
        entityManager.clear();

        assertThat(deleted).isEqualTo(1);
        assertThat(refreshTokenRepository.findByTokenHash("expired-hash")).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash("alive-hash")).isPresent();
    }

    @Test
    void 만료_시각이_기준과_같으면_아직_지우지_않는다() {
        LocalDateTime now = LocalDateTime.now();
        save("boundary-hash", now);
        entityManager.flush();

        long deleted = cleaner.deleteExpired(now);
        entityManager.flush();
        entityManager.clear();

        assertThat(deleted).isZero();
        assertThat(refreshTokenRepository.findByTokenHash("boundary-hash")).isPresent();
    }

    private void save(String tokenHash, LocalDateTime expiresAt) {
        refreshTokenRepository.save(RefreshToken.builder()
                .userId(1L)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .build());
    }
}
