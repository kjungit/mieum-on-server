package org.example.mieumonserver.global.common;

/**
 * 성공 응답 공통 래퍼. 실패 응답은 이 타입으로 감싸지 않고
 * {@code global.exception.GlobalExceptionHandler}가 {@code ErrorResponse}를 그대로 반환한다.
 */
public record ApiResponse<T>(boolean success, T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null);
    }
}
