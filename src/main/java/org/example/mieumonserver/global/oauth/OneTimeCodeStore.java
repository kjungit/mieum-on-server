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

    private record Entry(String payload, Instant expiresAt) {}
}
