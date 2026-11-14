package org.example.mieumonserver.global.alert;

import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Slack Incoming Webhook으로 보낸다. 웹훅 URL은 그 자체가 비밀이라 로그에 남기지 않는다. 실패해도 예외를 올리지 않고
 * WARN 한 줄만 남긴다 — 알림 채널 장애가 서비스 장애가 되면 안 된다.
 */
public class SlackAlertNotifier implements AlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(SlackAlertNotifier.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final RestClient restClient;
    private final String environment;

    public SlackAlertNotifier(RestClient.Builder builder, String webhookUrl, String environment) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = builder.requestFactory(factory).baseUrl(webhookUrl).build();
        this.environment = environment;
    }

    @Override
    public void send(String title, String detail) {
        try {
            restClient
                    .post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("text", format(title, detail)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Slack 알림 전송에 실패했습니다: {} ({})", title, e.getClass().getSimpleName());
        }
    }

    String format(String title, String detail) {
        return ":rotating_light: *[미음:ON " + environment + "] " + title + "*\n" + detail;
    }
}
