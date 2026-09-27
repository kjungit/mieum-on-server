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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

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
    private final AuthService authService;
    private final String callbackBaseUrl;
    private final String appRedirectUri;

    public OAuthLoginService(
            UserRepository userRepository,
            UserOauthAccountRepository userOauthAccountRepository,
            Map<String, OAuth2Client> oAuth2Clients,
            OneTimeCodeStore oneTimeCodeStore,
            AuthService authService,
            @Value("${app.oauth.callback-base-url}") String callbackBaseUrl,
            @Value("${app.oauth.app-redirect-uri}") String appRedirectUri) {
        this.userRepository = userRepository;
        this.userOauthAccountRepository = userOauthAccountRepository;
        this.oAuth2Clients = oAuth2Clients;
        this.oneTimeCodeStore = oneTimeCodeStore;
        this.authService = authService;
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
            return redirectWithQueryParam("error", errorParam);
        }

        OauthProvider provider = parseProvider(providerName);
        // 지우고 나서 provider가 맞는지 검사하면, provider가 다른 요청 하나가 진짜 콜백보다
        // 먼저 도착하는 것만으로 이 state가 사라져 진짜 콜백이 실패한다 — 일치할 때만
        // 원자적으로 소비한다(OneTimeCodeStore.consumeIfMatches 참고).
        oneTimeCodeStore
                .consumeIfMatches(state, provider.name())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "유효하지 않거나 만료된 요청입니다."));

        OAuth2Client client = getClient(provider);
        OAuthUserInfo userInfo = client.fetchUserInfo(code, buildRedirectUri(provider));
        User user = resolveUser(provider, userInfo);

        String exchangeCode = oneTimeCodeStore.issue(user.getId().toString(), EXCHANGE_CODE_TTL);
        return redirectWithQueryParam("code", exchangeCode);
    }

    /**
     * provider가 돌려주는 {@code error} 값은 신뢰할 수 없는 입력이다 — 쿼리 파라미터에 그대로
     * 이어붙이면 URI.create()가 허용하지 않는 문자(예: {@code <}, 공백)가 섞였을 때 컨트롤러
     * 쪽에서 IllegalArgumentException으로 죽어 의도치 않은 500이 난다. UriComponentsBuilder로
     * 값을 인코딩해 항상 유효한 URI를 돌려준다.
     */
    private String redirectWithQueryParam(String name, String value) {
        return UriComponentsBuilder.fromUriString(appRedirectUri)
                .queryParam(name, value)
                .build()
                .encode()
                .toUriString();
    }

    /**
     * 쓰기 트랜잭션을 여기서 직접 연다 — 클래스 레벨이 readOnly라, 이 메서드가 그대로 두면
     * {@link AuthService#issueTokens}가 기본 전파(REQUIRED)로 그 readOnly 트랜잭션에 합류해
     * refresh 토큰 INSERT가 PostgreSQL에서 거부된다.
     */
    @Transactional
    public TokenResponse exchangeCode(String code) {
        Long userId = oneTimeCodeStore
                .consume(code)
                .map(Long::valueOf)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "유효하지 않거나 만료된 코드입니다."));
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "유효하지 않거나 만료된 코드입니다."));

        // AuthService.issueTokens()를 그대로 재사용한다 — refresh 토큰을 REFRESH_TOKENS에
        // 저장하는 것까지 같은 계약이어야 이후 /api/auth/reissue, /api/auth/logout이
        // OAuth로 로그인한 사용자에게도 똑같이 동작한다.
        return authService.issueTokens(user);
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
                        .nickname(resolveNickname(userInfo))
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

    /**
     * {@code USERS.nickname}은 NOT NULL이지만 {@link OAuthUserInfo}는 nickname이 채워진다는
     * 보장을 하지 않는다(프로필 동의를 거부한 경우 등) — provider가 실제로 붙으면(현재는
     * NotConfiguredOAuth2Client만 등록됨) 비어 있는 값이 그대로 저장 시도로 넘어가
     * DataIntegrityViolationException으로 죽는 대신, 이메일 아이디 부분으로 대신한다.
     */
    private String resolveNickname(OAuthUserInfo userInfo) {
        if (StringUtils.hasText(userInfo.nickname())) {
            return userInfo.nickname();
        }
        String email = userInfo.email();
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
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
