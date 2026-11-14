package org.example.mieumonserver.global.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 오류·장애 알림 설정. DSN·웹훅이 비어 있으면 해당 채널은 꺼진 것이다. */
@ConfigurationProperties(prefix = "app.alert")
public record AlertProperties(
        String sentryDsn,
        String sentryEnvironment,
        String slackWebhookUrl,
        int externalFailureThreshold,
        int externalFailureWindowMinutes,
        int externalFailureCooldownMinutes) {

    public AlertProperties {
        sentryEnvironment = sentryEnvironment == null || sentryEnvironment.isBlank() ? "local" : sentryEnvironment;
        externalFailureThreshold = externalFailureThreshold > 0 ? externalFailureThreshold : 5;
        externalFailureWindowMinutes = externalFailureWindowMinutes > 0 ? externalFailureWindowMinutes : 5;
        externalFailureCooldownMinutes = externalFailureCooldownMinutes > 0 ? externalFailureCooldownMinutes : 10;
    }
}
