package org.example.mieumonserver.global.oauth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * OAuth 흐름에서 쓰는 일회용 코드(state, 딥링크 교환코드) 저장소. 인메모리라 다중 서버
 * 인스턴스로 확장되면 Redis 등 외부 저장소로 교체가 필요하다 — 지금은 단일 인스턴스를
 * 가정한다.
 */
@Component
public class OneTimeCodeStore {

    private final Map<String, Entry> codes = new ConcurrentHashMap<>();

    public String issue(String payload, Duration ttl) {
        // consume되지 않고 버려진(웹뷰 이탈 등) 코드는 여기서 걸러내지 않으면 영원히 쌓인다 —
        // 별도 스케줄러 없이, 다음 발급 시점에 얹어서 청소한다.
        evictExpired();
        String code = UUID.randomUUID().toString();
        codes.put(code, new Entry(payload, Instant.now().plus(ttl)));
        return code;
    }

    public Optional<String> consume(String code) {
        Entry entry = codes.remove(code);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry.payload());
    }

    /**
     * payload가 기대값과 일치할 때만 원자적으로 소비한다. state 검증처럼 "이 코드가 내가 발급한
     * 것과 같은 provider인가"를 확인해야 하는 경우, 먼저 지우고 나중에 검사하면 provider가
     * 다른(혹은 조작된) 요청 하나가 진짜 콜백보다 먼저 도착하는 것만으로 그 state를 영구히
     * 못 쓰게 만든다 — 일치하지 않으면 지우지 않고 그대로 둬서 진짜 콜백이 나중에 쓸 수 있게 한다.
     */
    public Optional<String> consumeIfMatches(String code, String expectedPayload) {
        Entry entry = codes.get(code);
        if (entry == null || Instant.now().isAfter(entry.expiresAt()) || !entry.payload().equals(expectedPayload)) {
            return Optional.empty();
        }
        return codes.remove(code, entry) ? Optional.of(entry.payload()) : Optional.empty();
    }

    private void evictExpired() {
        Instant now = Instant.now();
        codes.values().removeIf(entry -> now.isAfter(entry.expiresAt()));
    }

    private record Entry(String payload, Instant expiresAt) {}
}
