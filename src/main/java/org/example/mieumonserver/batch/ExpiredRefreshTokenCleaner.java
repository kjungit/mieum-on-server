package org.example.mieumonserver.batch;

import java.time.LocalDateTime;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 삭제 트랜잭션 경계. 스케줄 트리거({@link ExpiredRefreshTokenCleanupJob})와 분리해 테스트에서 직접 호출한다. */
@Component
public class ExpiredRefreshTokenCleaner {

    private final RefreshTokenRepository refreshTokenRepository;

    public ExpiredRefreshTokenCleaner(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public long deleteExpired(LocalDateTime now) {
        return refreshTokenRepository.deleteAllByExpiresAtBefore(now);
    }
}
