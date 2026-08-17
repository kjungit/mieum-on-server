package org.example.mieumonserver.domain.user.service;

import java.time.Duration;
import java.util.Map;
import org.example.mieumonserver.domain.user.dto.response.AuthorizationUrlResponse;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.entity.OauthProvider;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserOauthAccount;
import org.example.mieumonserver.domain.user.repository.UserOauthAccountRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.oauth.OAuth2Client;
import org.example.mieumonserver.global.oauth.OAuthUserInfo;
import org.example.mieumonserver.global.oauth.OneTimeCodeStore;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 웹뷰 기반 OAuth 흐름을 처리한다 (domain/user/CLAUDE.md 참고):
 *
 * <pre>
 * 1. GET /authorize-url  → provider 인가 URL + state 발급
 * 2. 앱이 웹뷰로 인가 URL 로드 → 사용자 로그인/동의
 * 3. GET /callback       → state 검증, 사용자 정보 조회, 계정 연결/생성, 딥링크로 리다이렉트
 *    (JWT를 URL에 직접 싣지 않고 일회용 교환코드만 담는다 — 웹뷰 네비게이션 히스토리 노출 방지)
 * 4. POST /exchange      → 교환코드로 실제 JWT 발급
 * </pre>
 */
@Service
@Transactional(readOnly = true)
public class OAuthLoginService {

    private static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final Duration EXCHANGE_CODE_TTL = Duration.ofSeconds(60);

    private final UserRepository userRepository;
    private final UserOauthAccountRepository userOauthAccountRepository;
    private final Map<String, OAuth2Client> oAuth2Clients;
    private final OneTimeCodeStore oneTimeCodeStore;
    private final JwtTokenProvider jwtTokenProvider;
    private final String callbackBaseUrl;
    private final String appRedirectUri;

    public OAuthLoginService(
            UserRepository userRepository,
            UserOauthAccountRepository userOauthAccountRepository,
            Map<String, OAuth2Client> oAuth2Clients,
            OneTimeCodeStore oneTimeCodeStore,
            JwtTokenProvider jwtTokenProvider,
            @Value("${app.oauth.callback-base-url}") String callbackBaseUrl,
            @Value("${app.oauth.app-redirect-uri}") String appRedirectUri) {
        this.userRepository = userRepository;
        this.userOauthAccountRepository = userOauthAccountRepository;
        this.oAuth2Clients = oAuth2Clients;
        this.oneTimeCodeStore = oneTimeCodeStore;
        this.jwtTokenProvider = jwtTokenProvider;
        this.callbackBaseUrl = callbackBaseUrl;
        this.appRedirectUri = appRedirectUri;
    }

    public AuthorizationUrlResponse getAuthorizationUrl(String providerName) {
        OauthProvider provider = parseProvider(providerName);
        OAuth2Client client = getClient(provider);
        String state = oneTimeCodeStore.issue(provider.name(), STATE_TTL);
        String authorizationUrl = client.buildAuthorizationUrl(state, buildRedirectUri(provider));
        return new AuthorizationUrlResponse(authorizationUrl);
    }

    @Transactional
    public String handleCallback(String providerName, String code, String state, String errorParam) {
        if (errorParam != null && !errorParam.isBlank()) {
            return appRedirectUri + "?error=" + errorParam;
        }

        OauthProvider provider = parseProvider(providerName);
        oneTimeCodeStore
                .consume(state)
                .filter(provider.name()::equals)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "유효하지 않거나 만료된 요청입니다."));

        OAuth2Client client = getClient(provider);
        OAuthUserInfo userInfo = client.fetchUserInfo(code, buildRedirectUri(provider));
        User user = resolveUser(provider, userInfo);

        String exchangeCode = oneTimeCodeStore.issue(user.getId().toString(), EXCHANGE_CODE_TTL);
        return appRedirectUri + "?code=" + exchangeCode;
    }

    public TokenResponse exchangeCode(String code) {
        Long userId = oneTimeCodeStore
                .consume(code)
                .map(Long::valueOf)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "유효하지 않거나 만료된 코드입니다."));

        String accessToken = jwtTokenProvider.generateAccessToken(userId);
        String refreshToken = jwtTokenProvider.generateRefreshToken(userId);
        return TokenResponse.of(accessToken, refreshToken);
    }

    private User resolveUser(OauthProvider provider, OAuthUserInfo userInfo) {
        return userOauthAccountRepository
                .findByProviderAndProviderUserId(provider, userInfo.providerUserId())
                .map(UserOauthAccount::getUser)
                .map(this::requireActive)
                .orElseGet(() -> linkOrCreateUser(provider, userInfo));
    }

    private User linkOrCreateUser(OauthProvider provider, OAuthUserInfo userInfo) {
        User user = userRepository
                .findByEmail(userInfo.email())
                .map(existing -> {
                    if (!userInfo.emailVerified()) {
                        throw new BusinessException(
                                ErrorCode.DUPLICATE_EMAIL, "이미 가입된 이메일입니다. 기존 계정으로 먼저 로그인해주세요.");
                    }
                    return requireActive(existing);
                })
                .orElseGet(() -> userRepository.save(User.builder()
                        .email(userInfo.email())
                        .nickname(userInfo.nickname())
                        .build()));

        userOauthAccountRepository.save(UserOauthAccount.builder()
                .user(user)
                .provider(provider)
                .providerUserId(userInfo.providerUserId())
                .build());
        return user;
    }

    private User requireActive(User user) {
        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }
        return user;
    }

    private OAuth2Client getClient(OauthProvider provider) {
        OAuth2Client client = oAuth2Clients.get(provider.name());
        if (client == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "지원하지 않는 로그인 provider입니다.");
        }
        return client;
    }

    private OauthProvider parseProvider(String providerName) {
        try {
            return OauthProvider.valueOf(providerName.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "지원하지 않는 로그인 provider입니다.");
        }
    }

    private String buildRedirectUri(OauthProvider provider) {
        return callbackBaseUrl + "/api/auth/oauth/" + provider.name().toLowerCase() + "/callback";
    }
}
