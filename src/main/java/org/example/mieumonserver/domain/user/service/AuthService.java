package org.example.mieumonserver.domain.user.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.example.mieumonserver.domain.user.dto.request.LoginRequest;
import org.example.mieumonserver.domain.user.dto.request.SignUpRequest;
import org.example.mieumonserver.domain.user.dto.response.SignUpResponse;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.entity.RefreshToken;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.domain.user.util.RefreshTokenHasher;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public SignUpResponse signUp(SignUpRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .nickname(request.nickname())
                .build();
        return SignUpResponse.from(userRepository.save(user));
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        User user = userRepository
                .findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        if (user.getPassword() == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }

        return issueTokens(user);
    }

    /**
     * refresh 토큰을 회전시킨다 — 쓰던 토큰은 즉시 폐기하고 새로 발급한다. 탈취된 토큰이
     * 무기한 재사용되지 않게 하려는 것이다.
     */
    @Transactional
    public TokenResponse reissue(String refreshToken) {
        if (!jwtTokenProvider.validateRefreshToken(refreshToken)) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        RefreshToken stored = refreshTokenRepository
                .findByTokenHash(RefreshTokenHasher.hash(refreshToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
        if (stored.isExpired(LocalDateTime.now())) {
            refreshTokenRepository.delete(stored);
            throw new BusinessException(ErrorCode.EXPIRED_TOKEN);
        }

        User user = userRepository
                .findById(stored.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND));
        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }

        refreshTokenRepository.delete(stored);
        return issueTokens(user);
    }

    /**
     * 저장소에서 지워 더 이상 재발급에 쓰이지 않게 한다. 이미 없는 토큰이어도 성공으로 둔다 —
     * 로그아웃은 멱등해야 하고, 존재 여부를 알려줄 이유도 없다.
     */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepository.deleteByTokenHash(RefreshTokenHasher.hash(refreshToken));
    }

    /**
     * 패키지 안(OAuthLoginService)에서도 같은 토큰 발급 계약(refresh 토큰 저장 포함)을 쓰도록
     * 공유한다. 이 {@code @Transactional}은 호출자에게 트랜잭션이 없을 때만 쓰기 트랜잭션을 연다 —
     * 호출자가 이미 readOnly 트랜잭션 안이면 기본 전파(REQUIRED)로 거기에 합류해 INSERT가
     * 거부되므로, 다른 빈에서 부를 때는 호출하는 쪽 메서드가 쓰기 트랜잭션을 열어야 한다.
     */
    @Transactional
    TokenResponse issueTokens(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getRole().name());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
        refreshTokenRepository.save(RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(RefreshTokenHasher.hash(refreshToken))
                .expiresAt(toLocalDateTime(jwtTokenProvider.getExpiration(refreshToken)))
                .build());
        return TokenResponse.of(accessToken, refreshToken);
    }

    private LocalDateTime toLocalDateTime(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }
}
