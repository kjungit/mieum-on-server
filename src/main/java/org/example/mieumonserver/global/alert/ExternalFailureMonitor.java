package org.example.mieumonserver.global.alert;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.example.mieumonserver.global.exception.ErrorCode;

/**
 * 외부 연동(OpenAI·CLOVA·푸드QR) 실패가 짧은 시간에 몰리면 한 번 알린다. 실패 한 건은 사용자에게 503으로 돌아가고
 * 끝이지만, 키 만료·한도 초과·벤더 장애는 연달아 실패하므로 "같은 메시지가 window 안에 threshold번"을 신호로 본다.
 * cooldown 동안은 같은 메시지로 다시 알리지 않는다 — 장애 한 번에 알림 수십 개가 오면 아무도 안 본다.
 * 인메모리라 인스턴스 1대 전제(다른 카운터와 같다).
 */
public class ExternalFailureMonitor {

    private final AlertNotifier notifier;
    private final int threshold;
    private final Duration window;
    private final LoadingCache<String, AtomicInteger> counts;
    private final Cache<String, Boolean> cooldowns;

    public ExternalFailureMonitor(AlertNotifier notifier, AlertProperties properties) {
        this(notifier, properties, Ticker.systemTicker());
    }

    ExternalFailureMonitor(AlertNotifier notifier, AlertProperties properties, Ticker ticker) {
        this.notifier = notifier;
        this.threshold = properties.externalFailureThreshold();
        this.window = Duration.ofMinutes(properties.externalFailureWindowMinutes());
        this.counts = Caffeine.newBuilder().expireAfterWrite(window).maximumSize(1_000).ticker(ticker).build(k -> new AtomicInteger());
        this.cooldowns = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(properties.externalFailureCooldownMinutes()))
                .maximumSize(1_000)
                .ticker(ticker)
                .build();
    }

    /** 외부 연동 실패 응답(E001/E002)이 나갈 때 호출한다. 메시지가 "어느 연동"인지를 말해 준다. */
    public void record(ErrorCode code, String message) {
        String key = message == null ? code.getCode() : message;
        int count = counts.get(key).incrementAndGet();
        if (count < threshold || cooldowns.getIfPresent(key) != null) {
            return;
        }
        cooldowns.put(key, Boolean.TRUE);
        notifier.send(
                "외부 연동 실패 급증",
                "'" + key + "' " + count + "회 / 최근 " + window.toMinutes() + "분 (응답 코드 " + code.getCode() + ")");
    }
}
