package org.example.mieumonserver.domain.user.controller;

import jakarta.validation.Valid;
import org.example.mieumonserver.domain.user.dto.request.PasswordChangeRequest;
import org.example.mieumonserver.domain.user.dto.request.UserUpdateRequest;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.dto.response.UserResponse;
import org.example.mieumonserver.domain.user.service.UserService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인한 본인 계정에 대한 API(내 정보 조회·수정, 비밀번호 변경, 탈퇴). 모두 인증이 필요해서
 * permitAll인 {@code /api/auth} 밑이 아니라 여기에 둔다.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getMe(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getMe(userId)));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> updateMe(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(userService.updateNickname(userId, request)));
    }

    /** 다른 기기의 세션은 끊고, 이 기기에는 새 토큰을 돌려준다 — 클라이언트는 받은 토큰으로 교체한다. */
    @PatchMapping("/me/password")
    public ResponseEntity<ApiResponse<TokenResponse>> changePassword(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody PasswordChangeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(userService.changePassword(userId, request)));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(@AuthenticationPrincipal Long userId) {
        userService.withdraw(userId);
        return ResponseEntity.noContent().build();
    }
}
