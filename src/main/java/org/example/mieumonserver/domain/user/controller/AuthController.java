package org.example.mieumonserver.domain.user.controller;

import jakarta.validation.Valid;
import java.net.URI;
import org.example.mieumonserver.domain.user.dto.request.LoginRequest;
import org.example.mieumonserver.domain.user.dto.request.OAuthExchangeRequest;
import org.example.mieumonserver.domain.user.dto.request.SignUpRequest;
import org.example.mieumonserver.domain.user.dto.request.TokenRefreshRequest;
import org.example.mieumonserver.domain.user.dto.response.AuthorizationUrlResponse;
import org.example.mieumonserver.domain.user.dto.response.SignUpResponse;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.service.AuthService;
import org.example.mieumonserver.domain.user.service.OAuthLoginService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final OAuthLoginService oAuthLoginService;

    public AuthController(AuthService authService, OAuthLoginService oAuthLoginService) {
        this.authService = authService;
        this.oAuthLoginService = oAuthLoginService;
    }

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignUpResponse>> signUp(@Valid @RequestBody SignUpRequest request) {
        SignUpResponse response = authService.signUp(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        TokenResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    /**
     * access 토큰이 만료됐을 때 refresh 토큰으로 다시 받는다. 유효한 refresh 토큰 자체가
     * 자격 증명이라 Authorization 헤더를 요구하지 않는다.
     */
    @PostMapping("/reissue")
    public ResponseEntity<ApiResponse<TokenResponse>> reissue(@Valid @RequestBody TokenRefreshRequest request) {
        TokenResponse response = authService.reissue(request.refreshToken());
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody TokenRefreshRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.ok(ApiResponse.ok());
    }

    @GetMapping("/oauth/{provider}/authorize-url")
    public ResponseEntity<ApiResponse<AuthorizationUrlResponse>> authorizationUrl(@PathVariable String provider) {
        return ResponseEntity.ok(ApiResponse.ok(oAuthLoginService.getAuthorizationUrl(provider)));
    }

    @GetMapping("/oauth/{provider}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        String redirectUrl = oAuthLoginService.handleCallback(provider, code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(redirectUrl))
                .build();
    }

    @PostMapping("/oauth/exchange")
    public ResponseEntity<ApiResponse<TokenResponse>> exchange(@Valid @RequestBody OAuthExchangeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(oAuthLoginService.exchangeCode(request.code())));
    }
}
