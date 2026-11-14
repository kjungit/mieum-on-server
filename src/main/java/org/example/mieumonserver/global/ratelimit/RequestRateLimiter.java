package org.example.mieumonserver.global.ratelimit;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 키별 고정 윈도우 카운터. 윈도우가 지나면 항목이 만료돼 0부터 다시 센다 — 정확한 슬라이딩 윈도우보다
 * 거칠지만, 목적이 "스크립트로 외부 API 비용을 태우는 것"과 "로그인 무차별 대입"을 막는 것이라 충분하다.
 * 인메모리라 인스턴스 1대 전제다(다른 캐시와 같은 조건 — global/CLAUDE.md).
 */
public class RequestRateLimiter {

    private final LoadingCache<String, AtomicInteger> counters;

    public RequestRateLimiter(Duration window) {
        this(window, Ticker.systemTicker());
    }

    RequestRateLimiter(Duration window, Ticker ticker) {
        this.counters = Caffeine.newBuilder()
                .expireAfterWrite(window)
                .maximumSize(100_000)
                .ticker(ticker)
                .build(key -> new AtomicInteger());
    }

    /** 이번 요청을 허용하면 true. {@code limit}번째까지 허용하고 그다음부터 거부한다. */
    public boolean tryAcquire(String key, int limit) {
        return counters.get(key).incrementAndGet() <= limit;
    }
}
