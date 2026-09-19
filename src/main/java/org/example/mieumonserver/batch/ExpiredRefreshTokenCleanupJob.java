package org.example.mieumonserver.batch;

import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 만료된 refresh 토큰 정리. 로그아웃하지 않은 사용자의 토큰은 만료돼도 저장소에 그대로 남아
 * {@code refresh_tokens}가 끝없이 커진다 — 로그인할 때마다 한 행씩 쌓인다.
 *
 * <p>만료된 토큰은 {@code AuthService.reissue}가 어차피 거부하므로 지워도 동작이 달라지지 않는다.
 */
@Component
public class ExpiredRefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ExpiredRefreshTokenCleanupJob.class);

    private final ExpiredRefreshTokenCleaner cleaner;

    public ExpiredRefreshTokenCleanupJob(ExpiredRefreshTokenCleaner cleaner) {
        this.cleaner = cleaner;
    }

    @Scheduled(cron = "${app.batch.expired-refresh-token-cleanup-cron:0 10 4 * * *}", zone = "Asia/Seoul")
    public void run() {
        long deleted = cleaner.deleteExpired(LocalDateTime.now());
        if (deleted > 0) {
            log.info("만료된 refresh 토큰 {}건을 정리했습니다.", deleted);
        }
    }
}
