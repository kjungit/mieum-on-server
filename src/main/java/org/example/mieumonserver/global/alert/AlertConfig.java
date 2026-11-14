package org.example.mieumonserver.global.alert;

import io.sentry.Sentry;
import java.time.Duration;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * 오류·장애 알림 두 채널.
 *
 * <ul>
 *   <li><b>Sentry</b> — 예외 추적. {@code SENTRY_DSN}이 있으면 여기서 초기화하고, {@code logback-spring.xml}의
 *       SentryAppender가 ERROR 로그(500, 배치 실패 등)를 이벤트로 보낸다. DSN이 없으면 SDK는 no-op이다.</li>
 *   <li><b>Slack</b> — 사람이 바로 봐야 하는 것만: 외부 연동 실패 급증({@link ExternalFailureMonitor}), 배치 실패.
 *       {@code SLACK_WEBHOOK_URL}이 없으면 WARN 로그로 대신한다.</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(AlertProperties.class)
public class AlertConfig {

    private static final Logger log = LoggerFactory.getLogger(AlertConfig.class);

    private final AlertProperties properties;

    public AlertConfig(AlertProperties properties) {
        this.properties = properties;
        if (StringUtils.hasText(properties.sentryDsn())) {
            Sentry.init(options -> {
                options.setDsn(properties.sentryDsn());
                options.setEnvironment(properties.sentryEnvironment());
                // 성능 추적은 쓰지 않는다 — 무료 플랜 한도를 오류 추적에 쓴다.
                options.setTracesSampleRate(0.0);
                // 요청 본문·쿠키·IP 같은 개인정보는 보내지 않는다.
                options.setSendDefaultPii(false);
            });
            log.info("Sentry 오류 추적을 켰습니다. environment={}", properties.sentryEnvironment());
        } else {
            log.info("SENTRY_DSN이 없어 Sentry 오류 추적을 끕니다.");
        }
    }

    @PreDestroy
    void closeSentry() {
        Sentry.close();
    }

    @Bean
    public AlertNotifier alertNotifier(RestClient.Builder restClientBuilder) {
        if (StringUtils.hasText(properties.slackWebhookUrl())) {
            // 알림 전송이 요청·배치를 오래 붙잡으면 안 된다 — 3초 넘으면 포기한다.
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(3));
            factory.setReadTimeout(Duration.ofSeconds(3));
            return new SlackAlertNotifier(
                    restClientBuilder.clone().requestFactory(factory), properties.slackWebhookUrl(), properties.sentryEnvironment());
        }
        log.info("SLACK_WEBHOOK_URL이 없어 알림을 로그로만 남깁니다.");
        return new LoggingAlertNotifier();
    }

    @Bean
    public ExternalFailureMonitor externalFailureMonitor(AlertNotifier alertNotifier) {
        return new ExternalFailureMonitor(alertNotifier, properties);
    }
}
