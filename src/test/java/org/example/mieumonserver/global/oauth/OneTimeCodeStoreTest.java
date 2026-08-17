package org.example.mieumonserver.global.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OneTimeCodeStoreTest {

    private final OneTimeCodeStore store = new OneTimeCodeStore();

    @Test
    void 발급한_코드로_저장한_값을_꺼낼_수_있다() {
        String code = store.issue("payload", Duration.ofMinutes(1));

        Optional<String> result = store.consume(code);

        assertThat(result).contains("payload");
    }

    @Test
    void 한번_소비한_코드는_다시_쓸_수_없다() {
        String code = store.issue("payload", Duration.ofMinutes(1));
        store.consume(code);

        Optional<String> result = store.consume(code);

        assertThat(result).isEmpty();
    }

    @Test
    void 만료된_코드는_소비할_수_없다() {
        String code = store.issue("payload", Duration.ofSeconds(-1));

        Optional<String> result = store.consume(code);

        assertThat(result).isEmpty();
    }

    @Test
    void 존재하지_않는_코드는_소비할_수_없다() {
        Optional<String> result = store.consume("not-issued");

        assertThat(result).isEmpty();
    }
}
