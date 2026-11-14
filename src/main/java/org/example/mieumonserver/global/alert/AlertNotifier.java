package org.example.mieumonserver.global.alert;

/**
 * 사람이 봐야 하는 알림 한 건. 구현체는 절대 예외를 던지지 않는다 — 알림을 보내다 실패했다고 원래 작업(배치, 요청 처리)이
 * 함께 실패하면 안 된다.
 */
public interface AlertNotifier {

    void send(String title, String detail);
}
