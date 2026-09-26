package org.example.mieumonserver.global.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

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

    /**
     * consume되지 않고 버려진(웹뷰 이탈 등) 코드가 영원히 쌓이지 않는지 확인한다 — 다음 발급
     * 시점에 만료된 것들을 청소한다.
     */
    @Test
    void 만료된_뒤_소비되지_않은_코드는_다음_발급_시점에_청소된다() {
        store.issue("abandoned", Duration.ofSeconds(-1));

        store.issue("new-payload", Duration.ofMinutes(1));

        Map<?, ?> codes = (Map<?, ?>) ReflectionTestUtils.getField(store, "codes");
        assertThat(codes).hasSize(1);
    }

    @Test
    void payload가_기대값과_같을_때만_소비된다() {
        String code = store.issue("KAKAO", Duration.ofMinutes(1));

        Optional<String> mismatched = store.consumeIfMatches(code, "GOOGLE");

        assertThat(mismatched).isEmpty();
    }

    /**
     * provider가 다른(혹은 조작된) 요청이 진짜 콜백보다 먼저 도착해도, 그 state가 지워지지
     * 않아 진짜 콜백이 나중에 그대로 소비할 수 있어야 한다.
     */
    @Test
    void 일치하지_않으면_지우지_않아_나중에_올바른_provider가_그대로_소비할_수_있다() {
        String code = store.issue("KAKAO", Duration.ofMinutes(1));
        store.consumeIfMatches(code, "GOOGLE");

        Optional<String> matched = store.consumeIfMatches(code, "KAKAO");

        assertThat(matched).contains("KAKAO");
    }

    @Test
    void 일치하면_소비되고_다시_쓸_수_없다() {
        String code = store.issue("KAKAO", Duration.ofMinutes(1));

        Optional<String> first = store.consumeIfMatches(code, "KAKAO");
        Optional<String> second = store.consumeIfMatches(code, "KAKAO");

        assertThat(first).contains("KAKAO");
        assertThat(second).isEmpty();
    }
}
