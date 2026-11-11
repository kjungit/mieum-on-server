package org.example.mieumonserver.global.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 분당 허용 횟수. 외부 API 비용이 드는 경로(챗봇·AI 설명·OCR·바코드 미스 시 푸드QR)는 사용자별, 로그인·가입은 IP별이다.
 * 사람이 쓰는 속도보다 훨씬 넉넉하게 두고 스크립트만 막는다.
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled, int authPerMinute, int chatPerMinute, int explanationPerMinute, int ocrPerMinute, int barcodePerMinute) {

    public RateLimitProperties {
        authPerMinute = authPerMinute > 0 ? authPerMinute : 10;
        chatPerMinute = chatPerMinute > 0 ? chatPerMinute : 20;
        explanationPerMinute = explanationPerMinute > 0 ? explanationPerMinute : 30;
        ocrPerMinute = ocrPerMinute > 0 ? ocrPerMinute : 10;
        barcodePerMinute = barcodePerMinute > 0 ? barcodePerMinute : 30;
    }
}
