package org.example.mieumonserver.global.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RequestRateLimiterTest {

    private final AtomicLong nanos = new AtomicLong();
    private final Ticker ticker = nanos::get;

    @Test
    void 한도까지_허용하고_그다음부터_거부한다() {
        RequestRateLimiter limiter = new RequestRateLimiter(Duration.ofMinutes(1), ticker);

        assertThat(limiter.tryAcquire("a", 2)).isTrue();
        assertThat(limiter.tryAcquire("a", 2)).isTrue();
        assertThat(limiter.tryAcquire("a", 2)).isFalse();
        assertThat(limiter.tryAcquire("b", 2)).isTrue();
    }

    @Test
    void 윈도우가_지나면_다시_센다() {
        RequestRateLimiter limiter = new RequestRateLimiter(Duration.ofMinutes(1), ticker);
        limiter.tryAcquire("a", 1);
        assertThat(limiter.tryAcquire("a", 1)).isFalse();

        nanos.addAndGet(TimeUnit.SECONDS.toNanos(61));

        assertThat(limiter.tryAcquire("a", 1)).isTrue();
    }
}
