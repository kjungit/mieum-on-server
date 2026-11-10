package org.example.mieumonserver.domain.user.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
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

    /**
     * 개인정보 보호법 제22조의2: 만 14세 미만 아동의 개인정보는 법정대리인 동의가 있어야 처리할 수 있다.
     * 그 동의 절차가 아직 없어 가입 자체를 막는다. 생년월일을 받기 시작한 이유 중 하나다.
     */
    static final int MIN_SIGN_UP_AGE_YEARS = 14;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ChildRepository childRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            ChildRepository childRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.childRepository = childRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * 가입과 동시에 본인(SELF) 프로필을 만든다 — 아이가 없는 사용자도 가입 직후 바로 분석을 받을 수 있어야
     * 한다. 이름은 닉네임을 그대로 쓰고 나중에 프로필에서 고칠 수 있다. 소셜 로그인 가입은 생년월일을 받지
     * 않아 여기를 거치지 않는다 — 그 경우 웹이 첫 진입에서 본인 프로필 등록을 안내한다.
     */
    @Transactional
    public SignUpResponse signUp(SignUpRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (Period.between(request.birthDate(), LocalDate.now()).getYears() < MIN_SIGN_UP_AGE_YEARS) {
            throw new BusinessException(
                    ErrorCode.INVALID_INPUT_VALUE, "만 " + MIN_SIGN_UP_AGE_YEARS + "세 미만은 보호자 동의 없이 가입할 수 없어요.");
        }
        User user = userRepository.save(User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .nickname(request.nickname())
                .build());
        childRepository.save(Child.builder()
                .userId(user.getId())
                .name(request.nickname())
                .birthDate(request.birthDate())
                .relation(ProfileRelation.SELF)
                .build());
        return SignUpResponse.from(user);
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
