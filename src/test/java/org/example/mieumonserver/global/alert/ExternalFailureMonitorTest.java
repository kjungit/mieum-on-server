package org.example.mieumonserver.global.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class ExternalFailureMonitorTest {

    private final AtomicLong nanos = new AtomicLong();
    private final List<String> sent = new ArrayList<>();
    private final AlertNotifier notifier = (title, detail) -> sent.add(detail);
    private final ExternalFailureMonitor monitor =
            new ExternalFailureMonitor(notifier, new AlertProperties("", "test", "", 3, 5, 10), nanos::get);

    @Test
    void 같은_실패가_임계치에_닿을_때_한_번만_알리고_쿨다운_동안_다시_알리지_않는다() {
        for (int i = 0; i < 10; i++) {
            monitor.record(ErrorCode.EXTERNAL_API_ERROR, "AI 설명 생성에 실패했습니다.");
        }

        assertThat(sent).hasSize(1);
        assertThat(sent.get(0)).contains("AI 설명 생성에 실패했습니다.").contains("3회").contains("E001");
    }

    @Test
    void 쿨다운이_지나고_다시_몰리면_또_알린다() {
        for (int i = 0; i < 3; i++) {
            monitor.record(ErrorCode.EXTERNAL_API_ERROR, "OCR");
        }
        nanos.addAndGet(TimeUnit.MINUTES.toNanos(11));
        for (int i = 0; i < 3; i++) {
            monitor.record(ErrorCode.EXTERNAL_API_ERROR, "OCR");
        }

        assertThat(sent).hasSize(2);
    }

    @Test
    void 다른_연동의_실패는_따로_센다() {
        monitor.record(ErrorCode.EXTERNAL_API_ERROR, "OCR");
        monitor.record(ErrorCode.EXTERNAL_API_ERROR, "OCR");
        monitor.record(ErrorCode.EXTERNAL_API_ERROR, "푸드QR");

        assertThat(sent).isEmpty();
    }
}
