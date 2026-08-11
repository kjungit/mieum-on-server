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
     */
    public static ErrorResponse of(BusinessException exception) {
        return new ErrorResponse(exception.getErrorCode(), exception.getMessage(), List.of());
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

        private static ValidationError from(FieldError fieldError) {
            String value = fieldError.getRejectedValue() == null
                    ? ""
                    : fieldError.getRejectedValue().toString();
            return new ValidationError(fieldError.getField(), value, fieldError.getDefaultMessage());
        }
    }
}
