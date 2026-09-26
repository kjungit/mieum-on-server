package org.example.mieumonserver.global.exception;

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 외부 API 연동 클라이언트(Gemini/CLOVA/푸드QR 등)가 원인 예외를 흡수해 재던질 때 쓴다 —
     * cause 없이 감싸면 실제 장애(타임아웃/4xx/5xx/파싱 오류)의 스택트레이스가 로그에서
     * 사라져 운영 중 원인 파악이 느려진다.
     */
    public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
