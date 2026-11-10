package org.example.mieumonserver.global.exception;

import lombok.Getter;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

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
     * 외부 API 연동 클라이언트(OpenAI/CLOVA/푸드QR 등)가 원인 예외를 흡수해 재던질 때 쓴다 —
     * cause 없이 감싸면 실제 장애(타임아웃/4xx/5xx/파싱 오류)의 스택트레이스가 로그에서
     * 사라져 운영 중 원인 파악이 느려진다.
     */
    public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    /**
     * 외부 API 호출 예외를 응답 코드로 옮긴다. 응답 자체를 못 받았으면({@link ResourceAccessException} —
     * 연결 실패·타임아웃) 잠시 뒤 나아질 수 있는 503, 외부가 오류로 응답했거나 응답을 해석하지 못했으면 502다.
     */
    public static BusinessException externalApiFailure(String message, RestClientException cause) {
        ErrorCode errorCode = cause instanceof ResourceAccessException
                ? ErrorCode.EXTERNAL_API_UNAVAILABLE
                : ErrorCode.EXTERNAL_API_ERROR;
        return new BusinessException(errorCode, message, cause);
    }

    /**
     * 벤더 설정이 없어 등록된 {@code NotConfigured*} 클라이언트가 호출됐을 때 던진다. 외부 연동을
     * 쓸 수 없는 상태라 503이고, {@code feature}("OCR", "카카오 로그인" 등)는 로그에 남는 메시지에만 쓰인다.
     */
    public static BusinessException notConfigured(String feature) {
        return new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, feature + " 연동이 아직 설정되지 않았습니다.");
    }
}
