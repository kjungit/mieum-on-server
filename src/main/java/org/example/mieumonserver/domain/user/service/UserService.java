package org.example.mieumonserver.domain.user.service;

import java.util.List;
import org.example.mieumonserver.domain.user.dto.request.PasswordChangeRequest;
import org.example.mieumonserver.domain.user.dto.request.UserUpdateRequest;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.dto.response.UserResponse;
import org.example.mieumonserver.domain.user.entity.OauthProvider;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserOauthAccount;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserOauthAccountRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserOauthAccountRepository userOauthAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    public UserService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            UserOauthAccountRepository userOauthAccountRepository,
            PasswordEncoder passwordEncoder,
            AuthService authService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userOauthAccountRepository = userOauthAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
    }

    public UserResponse getMe(Long userId) {
        return toResponse(getActiveUser(userId));
    }

    @Transactional
    public UserResponse updateNickname(Long userId, UserUpdateRequest request) {
        User user = getActiveUser(userId);
        user.changeNickname(request.nickname());
        return toResponse(user);
    }

    /**
     * 비밀번호를 바꾸면 다른 기기의 세션을 끊기 위해 발급해둔 refresh 토큰을 전부 폐기하고, 지금 요청한
     * 기기에는 새 토큰을 발급해 로그인 상태를 유지시킨다. 이미 나간 access 토큰은 만료까지 유효하다
     * (역할 변경과 같은 제약, domain/user/CLAUDE.md).
     *
     * <p>현재 비밀번호 불일치는 401이 아니라 400({@code INVALID_CURRENT_PASSWORD})이다 — 클라이언트는 401을
     * 세션 만료로 보고 강제 로그아웃시킨다.
     */
    @Transactional
    public TokenResponse changePassword(Long userId, PasswordChangeRequest request) {
        User user = getActiveUser(userId);
        if (user.getPassword() == null) {
            throw new BusinessException(ErrorCode.PASSWORD_NOT_SET);
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.deleteAllByUserId(userId);
        return authService.issueTokens(user);
    }

    /**
     * 물리 삭제하지 않는다 — 상태만 WITHDRAWN으로 바꾸고 탈퇴 시각을 남기는 소프트 삭제다
     * (기획서 v1 §11.1 이슈#2, domain/user/CLAUDE.md). 보관 기간이 지난 데이터 파기는
     * 별도 스케줄러가 맡는다.
     *
     * <p>탈퇴 즉시 세션을 끊기 위해 발급해둔 refresh 토큰을 전부 지운다. 이미 나간 access
     * 토큰은 만료까지 유효하지만, 로그인 경로에서 WITHDRAWN을 막고 있어 재발급되지 않는다.
     *
     * <p>소셜 연동도 바로 끊는다 — 남겨두면 같은 소셜 계정으로 다시 로그인할 때 탈퇴한 계정이 찾아져
     * 재가입이 막힌다(이슈#13).
     */
    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND));
        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }
        user.withdraw();
        refreshTokenRepository.deleteAllByUserId(userId);
        userOauthAccountRepository.deleteAllByUserId(userId);
    }

    /**
     * 탈퇴해도 이미 나간 access 토큰은 만료까지 유효하므로, 탈퇴한 계정의 정보 조회·수정을 여기서 막는다.
     */
    private User getActiveUser(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND));
        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }
        return user;
    }

    private UserResponse toResponse(User user) {
        List<OauthProvider> linkedProviders = userOauthAccountRepository.findAllByUserId(user.getId()).stream()
                .map(UserOauthAccount::getProvider)
                .toList();
        return UserResponse.of(user, linkedProviders);
    }
}
