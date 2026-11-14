package org.example.mieumonserver.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OAuthLoginServiceTest {

    private static final String CALLBACK_BASE_URL = "http://localhost:8080";
    private static final String APP_REDIRECT_URI = "mieumon://oauth-callback";

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserOauthAccountRepository userOauthAccountRepository;

    @Mock
    private OAuth2Client kakaoClient;

    @Mock
    private AuthService authService;

    private OneTimeCodeStore oneTimeCodeStore;
    private OAuthLoginService oAuthLoginService;

    @BeforeEach
    void setUp() {
        oneTimeCodeStore = new OneTimeCodeStore();
        oAuthLoginService = new OAuthLoginService(
                userRepository,
                userOauthAccountRepository,
                Map.of("KAKAO", kakaoClient),
                oneTimeCodeStore,
                authService,
                CALLBACK_BASE_URL,
                APP_REDIRECT_URI);
    }

    @Test
    void 인가_URL을_발급한다() {
        when(kakaoClient.buildAuthorizationUrl(any(), any())).thenReturn("https://kauth.kakao.com/authorize?state=x");

        AuthorizationUrlResponse response = oAuthLoginService.getAuthorizationUrl("kakao");

        assertThat(response.authorizationUrl()).isEqualTo("https://kauth.kakao.com/authorize?state=x");
    }

    @Test
    void 지원하지_않는_provider면_인가_URL_발급에_실패한다() {
        assertThatThrownBy(() -> oAuthLoginService.getAuthorizationUrl("naver"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 신규_이메일이면_계정을_새로_만들고_연결한다() {
        String state = issueKakaoState();
        when(kakaoClient.fetchUserInfo("code", callbackUri())).thenReturn(userInfo("provider-1", "new@mieumon.com", true));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@mieumon.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        String redirectUrl = oAuthLoginService.handleCallback("kakao", "code", state, null);

        assertThat(redirectUrl).startsWith(APP_REDIRECT_URI + "?code=");
        verify(userRepository).save(any(User.class));
        verify(userOauthAccountRepository).save(any(UserOauthAccount.class));
    }

    @Test
    void 이메일_인증된_기존_계정이_있으면_자동으로_연결한다() {
        String state = issueKakaoState();
        User existing = userOf(1L, "existing@mieumon.com");
        when(kakaoClient.fetchUserInfo("code", callbackUri()))
                .thenReturn(userInfo("provider-1", "existing@mieumon.com", true));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("existing@mieumon.com")).thenReturn(Optional.of(existing));

        String redirectUrl = oAuthLoginService.handleCallback("kakao", "code", state, null);

        assertThat(redirectUrl).startsWith(APP_REDIRECT_URI + "?code=");
        verify(userRepository, never()).save(any(User.class));
        verify(userOauthAccountRepository).save(any(UserOauthAccount.class));
    }

    @Test
    void 이메일_미인증인데_같은_이메일의_기존_계정이_있으면_거절한다() {
        String state = issueKakaoState();
        User existing = userOf(1L, "existing@mieumon.com");
        when(kakaoClient.fetchUserInfo("code", callbackUri()))
                .thenReturn(userInfo("provider-1", "existing@mieumon.com", false));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("existing@mieumon.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> oAuthLoginService.handleCallback("kakao", "code", state, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 이미_연결된_provider_계정이면_그대로_로그인된다() {
        String state = issueKakaoState();
        User existing = userOf(1L, "existing@mieumon.com");
        UserOauthAccount linked = UserOauthAccount.builder()
                .user(existing)
                .provider(OauthProvider.KAKAO)
                .providerUserId("provider-1")
                .build();
        when(kakaoClient.fetchUserInfo("code", callbackUri()))
                .thenReturn(userInfo("provider-1", "existing@mieumon.com", true));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.of(linked));

        String redirectUrl = oAuthLoginService.handleCallback("kakao", "code", state, null);

        assertThat(redirectUrl).startsWith(APP_REDIRECT_URI + "?code=");
        verify(userRepository, never()).findByEmail(any());
        verify(userOauthAccountRepository, never()).save(any(UserOauthAccount.class));
    }

    @Test
    void 탈퇴한_계정으로_연결된_provider면_예외다() {
        String state = issueKakaoState();
        User withdrawn = userOf(1L, "withdrawn@mieumon.com");
        withdrawn.withdraw();
        UserOauthAccount linked = UserOauthAccount.builder()
                .user(withdrawn)
                .provider(OauthProvider.KAKAO)
                .providerUserId("provider-1")
                .build();
        when(kakaoClient.fetchUserInfo("code", callbackUri()))
                .thenReturn(userInfo("provider-1", "withdrawn@mieumon.com", true));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.of(linked));

        assertThatThrownBy(() -> oAuthLoginService.handleCallback("kakao", "code", state, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.WITHDRAWN_USER);
    }

    @Test
    void state가_없거나_만료됐으면_콜백에_실패한다() {
        assertThatThrownBy(() -> oAuthLoginService.handleCallback("kakao", "code", "unknown-state", null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void error_파라미터가_있으면_예외_없이_에러_리다이렉트_URL을_반환한다() {
        String redirectUrl = oAuthLoginService.handleCallback("kakao", null, null, "access_denied");

        assertThat(redirectUrl).isEqualTo(APP_REDIRECT_URI + "?error=access_denied");
    }

    /**
     * URI.create()가 허용하지 않는 문자(공백, `<`, `>` 등)가 error 파라미터에 섞여도 예외 없이
     * 안전하게 인코딩된 리다이렉트 URL을 돌려줘야 한다 — 이전에는 그대로 이어붙여 컨트롤러의
     * URI.create()에서 IllegalArgumentException(500)이 났다.
     */
    @Test
    void error_파라미터에_URI_허용_문자가_아닌_값이_있어도_예외_없이_인코딩한다() {
        String redirectUrl = oAuthLoginService.handleCallback("kakao", null, null, "<bad> value");

        assertThat(redirectUrl).doesNotContain("<", ">", " ");
        assertThat(java.net.URI.create(redirectUrl)).isNotNull();
    }

    @Test
    void 다른_provider의_state로는_소비되지_않고_올바른_provider가_나중에_그대로_쓸_수_있다() {
        String state = issueKakaoState();

        // GOOGLE 콜백이 KAKAO의 state를 잘못 들고 먼저 도착해도 실패해야 하고, state는
        // 지워지면 안 된다.
        assertThatThrownBy(() -> oAuthLoginService.handleCallback("google", "code", state, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);

        // 진짜 KAKAO 콜백은 나중에 와도 그대로 성공해야 한다.
        when(kakaoClient.fetchUserInfo("code", callbackUri())).thenReturn(userInfo("provider-1", "new@mieumon.com", true));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@mieumon.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        String redirectUrl = oAuthLoginService.handleCallback("kakao", "code", state, null);

        assertThat(redirectUrl).startsWith(APP_REDIRECT_URI + "?code=");
    }

    /**
     * USERS.nickname은 NOT NULL이지만 OAuthUserInfo는 이를 보장하지 않는다 — provider가
     * 닉네임을 안 주는 경우 이메일 아이디 부분으로 대신해야 저장이 실패하지 않는다.
     */
    @Test
    void 닉네임이_없으면_이메일_아이디_부분으로_대신한다() {
        String state = issueKakaoState();
        when(kakaoClient.fetchUserInfo("code", callbackUri()))
                .thenReturn(new org.example.mieumonserver.global.oauth.OAuthUserInfo("provider-1", "new@mieumon.com", true, "  "));
        when(userOauthAccountRepository.findByProviderAndProviderUserId(OauthProvider.KAKAO, "provider-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@mieumon.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        oAuthLoginService.handleCallback("kakao", "code", state, null);

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getNickname()).isEqualTo("new");
    }

    @Test
    void 교환코드로_토큰을_발급한다() {
        String code = oneTimeCodeStore.issue("1", java.time.Duration.ofSeconds(60));
        User user = userOf(1L, "existing@mieumon.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(authService.issueTokens(user)).thenReturn(TokenResponse.of("access-token", "refresh-token"));

        TokenResponse response = oAuthLoginService.exchangeCode(code);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void 존재하지_않는_교환코드는_실패한다() {
        assertThatThrownBy(() -> oAuthLoginService.exchangeCode("unknown-code"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 같은_교환코드를_두번_쓸_수_없다() {
        String code = oneTimeCodeStore.issue("1", java.time.Duration.ofSeconds(60));
        User user = userOf(1L, "existing@mieumon.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(authService.issueTokens(user)).thenReturn(TokenResponse.of("access-token", "refresh-token"));
        oAuthLoginService.exchangeCode(code);

        assertThatThrownBy(() -> oAuthLoginService.exchangeCode(code))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    private String issueKakaoState() {
        return oneTimeCodeStore.issue("KAKAO", java.time.Duration.ofMinutes(5));
    }

    private String callbackUri() {
        return CALLBACK_BASE_URL + "/api/auth/oauth/kakao/callback";
    }

    private OAuthUserInfo userInfo(String providerUserId, String email, boolean emailVerified) {
        return new OAuthUserInfo(providerUserId, email, emailVerified, "닉네임");
    }

    private User userOf(Long id, String email) {
        User user = User.builder().email(email).nickname("닉네임").build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
