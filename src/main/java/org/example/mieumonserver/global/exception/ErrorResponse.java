package org.example.mieumonserver.global.exception;

import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

@Getter
public class ErrorResponse {

    private final int status;
    private final String code;
    private final String message;
    private final List<ValidationError> errors;
    private final LocalDateTime timestamp;

    private ErrorResponse(ErrorCode errorCode, String message, List<ValidationError> errors) {
        this.status = errorCode.getStatus().value();
        this.code = errorCode.getCode();
        this.message = message;
        this.errors = errors;
        this.timestamp = LocalDateTime.now();
    }

    public static ErrorResponse of(ErrorCode errorCode) {
        return new ErrorResponse(errorCode, errorCode.getMessage(), List.of());
    }

    /**
     * {@link BusinessException}이 담고 있는 커스텀 메시지(예: "아이를 찾을 수 없습니다.")를
     * 그대로 응답에 실어준다 — {@link ErrorCode}의 일반 메시지로 덮어쓰지 않는다.
     *
     * <p>외부 연동 실패(E0xx)만은 예외다. 커스텀 메시지에 벤더 이름이나 벤더가 준 오류 문구(예: "등록되지 않은
     * 서비스키")가 섞여 있고, 앱·웹은 {@code message}를 화면에 그대로 띄운다. 그래서 응답에는 "잠시 후 다시
     * 시도" 안내를 싣고, 자세한 원인은 로그에만 남긴다({@link GlobalExceptionHandler}).
     */
    public static ErrorResponse of(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        String message = isExternalApiFailure(errorCode) ? errorCode.getMessage() : exception.getMessage();
        return new ErrorResponse(errorCode, message, List.of());
    }

    private static boolean isExternalApiFailure(ErrorCode errorCode) {
        return errorCode == ErrorCode.EXTERNAL_API_ERROR || errorCode == ErrorCode.EXTERNAL_API_UNAVAILABLE;
    }

    public static ErrorResponse of(ErrorCode errorCode, BindingResult bindingResult) {
        return new ErrorResponse(errorCode, errorCode.getMessage(), ValidationError.of(bindingResult));
    }

    public record ValidationError(String field, String value, String reason) {

        static List<ValidationError> of(BindingResult bindingResult) {
            return bindingResult.getFieldErrors().stream()
                    .map(ValidationError::from)
                    .toList();
        }

        // 비밀번호는 검증에 실패해도 원문을 응답에 되돌려주지 않는다 — 프록시·클라이언트 로그에 남을 수 있다.
        private static final java.util.Set<String> MASKED_FIELDS = java.util.Set.of("password", "currentPassword", "newPassword");

        private static ValidationError from(FieldError fieldError) {
            String value = fieldError.getRejectedValue() == null || MASKED_FIELDS.contains(fieldError.getField())
                    ? ""
                    : fieldError.getRejectedValue().toString();
            return new ValidationError(fieldError.getField(), value, fieldError.getDefaultMessage());
        }
    }
}
