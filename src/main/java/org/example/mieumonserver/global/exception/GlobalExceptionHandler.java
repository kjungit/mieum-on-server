package org.example.mieumonserver.global.exception;

import io.sentry.Sentry;
import lombok.extern.slf4j.Slf4j;
import org.example.mieumonserver.global.alert.ExternalFailureMonitor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final ExternalFailureMonitor externalFailureMonitor;

    public GlobalExceptionHandler(ExternalFailureMonitor externalFailureMonitor) {
        this.externalFailureMonitor = externalFailureMonitor;
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e) {
        // 5xx(외부 연동 실패 등)는 원인 예외의 스택트레이스까지 남겨야 장애 원인을 찾을 수 있다.
        if (e.getErrorCode().getStatus().is5xxServerError()) {
            log.warn("BusinessException: {}", e.getMessage(), e);
            // WARN 로그는 Sentry 이벤트가 아니라서 따로 보낸다(DSN이 없으면 no-op). 외부 연동 실패는 급증 감시에도 센다.
            Sentry.captureException(e);
            if (e.getErrorCode() == ErrorCode.EXTERNAL_API_ERROR || e.getErrorCode() == ErrorCode.EXTERNAL_API_UNAVAILABLE) {
                externalFailureMonitor.record(e.getErrorCode(), e.getMessage());
            }
        } else {
            log.warn("BusinessException: {}", e.getMessage());
        }
        ErrorResponse response = ErrorResponse.of(e);
        return ResponseEntity.status(e.getErrorCode().getStatus()).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        ErrorResponse response = ErrorResponse.of(ErrorCode.INVALID_INPUT_VALUE, e.getBindingResult());
        return ResponseEntity.status(ErrorCode.INVALID_INPUT_VALUE.getStatus()).body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        ErrorResponse response = ErrorResponse.of(ErrorCode.INVALID_INPUT_VALUE);
        return ResponseEntity.status(ErrorCode.INVALID_INPUT_VALUE.getStatus()).body(response);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        log.warn("Upload size exceeded: {}", e.getMessage());
        ErrorResponse response = ErrorResponse.of(ErrorCode.PAYLOAD_TOO_LARGE);
        return ResponseEntity.status(ErrorCode.PAYLOAD_TOO_LARGE.getStatus()).body(response);
    }

    /**
     * 프레임워크가 던지는 요청 오류는 500이 아니다. 없는 경로(삭제된 업로드 이미지 포함)는 404, 잘못된 메서드는 405,
     * 파라미터 누락·타입 불일치는 400 — 여기서 잡지 않으면 전부 catch-all로 가서 "서버 내부 오류" + ERROR 로그가 되고
     * 운영 알림이 오염된다.
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception e) {
        return respond(ErrorCode.ENTITY_NOT_FOUND);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return respond(ErrorCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler({
        MissingServletRequestParameterException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestPartException.class,
        HandlerMethodValidationException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception e) {
        log.warn("Bad request: {}", e.getMessage());
        return respond(ErrorCode.INVALID_INPUT_VALUE);
    }

    /**
     * 유니크 제약 경쟁(더블클릭 가입, 동시 본인 프로필 등록)은 서비스가 미리 확인하지만 그 사이에 끼어들면 DB가 막는다 —
     * 500이 아니라 409다.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return respond(ErrorCode.DUPLICATE_RESOURCE);
    }

    private static ResponseEntity<ErrorResponse> respond(ErrorCode code) {
        return ResponseEntity.status(code.getStatus()).body(ErrorResponse.of(code));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        log.error("Unhandled exception", e);
        ErrorResponse response = ErrorResponse.of(ErrorCode.INTERNAL_SERVER_ERROR);
        return ResponseEntity.status(ErrorCode.INTERNAL_SERVER_ERROR.getStatus()).body(response);
    }
}
