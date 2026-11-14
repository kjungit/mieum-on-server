package org.example.mieumonserver.global.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Slack 웹훅이 없을 때. 로그에 [ALERT] 표시로 남겨 로그 검색으로라도 찾을 수 있게 한다. */
public class LoggingAlertNotifier implements AlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(LoggingAlertNotifier.class);

    @Override
    public void send(String title, String detail) {
        log.warn("[ALERT] {} — {}", title, detail);
    }
}
