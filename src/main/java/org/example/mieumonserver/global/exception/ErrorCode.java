package org.example.mieumonserver.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 프로젝트 전역 공통 에러 코드. 도메인 API 구현이 시작되면 해당 도메인에 필요한 코드를
 * 여기에 추가한다 (global/CLAUDE.md — 에러 응답 구조는 프로젝트 전역에서 통일한다).
 */
@Getter
public enum ErrorCode {
    INVALID_INPUT_VALUE(HttpStatus.BAD_REQUEST, "C001", "유효하지 않은 입력값입니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "C002", "허용되지 않은 HTTP Method입니다."),
    ENTITY_NOT_FOUND(HttpStatus.NOT_FOUND, "C003", "요청한 리소스를 찾을 수 없습니다."),
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "C004", "이미 존재하는 리소스입니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "C005", "서버 내부 오류가 발생했습니다."),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "C006", "업로드할 수 있는 파일 크기를 초과했습니다."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "C007", "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),

    // 외부 연동 (E0xx) — 500과 나눠서 클라이언트가 "잠시 후 다시 시도"를 안내할 수 있게 한다(기획서 v1 §11.1 이슈#15).
    // 외부가 오류로 응답했거나 응답을 해석하지 못한 경우
    EXTERNAL_API_ERROR(HttpStatus.BAD_GATEWAY, "E001", "외부 서비스 응답에 문제가 있습니다. 잠시 후 다시 시도해주세요."),
    // 연결 실패·타임아웃, 또는 연동이 아직 설정되지 않은 경우
    EXTERNAL_API_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "E002", "외부 서비스를 지금 이용할 수 없습니다. 잠시 후 다시 시도해주세요."),

    // user 도메인 (U0xx)
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "U001", "이미 가입된 이메일입니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "U002", "이메일 또는 비밀번호가 올바르지 않습니다."),
    WITHDRAWN_USER(HttpStatus.FORBIDDEN, "U003", "탈퇴한 계정입니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "U004", "유효하지 않은 토큰입니다."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "U005", "만료된 토큰입니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "U006", "접근 권한이 없습니다."),
    // 401이 아니라 400이다 — 클라이언트는 401을 "세션 만료"로 보고 강제 로그아웃시킨다.
    INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "U007", "현재 비밀번호가 올바르지 않습니다."),
    PASSWORD_NOT_SET(HttpStatus.BAD_REQUEST, "U008", "비밀번호가 없는 소셜 로그인 계정입니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
