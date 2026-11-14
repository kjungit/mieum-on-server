package org.example.mieumonserver.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserOauthAccountRepository userOauthAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthService authService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository, refreshTokenRepository, userOauthAccountRepository, passwordEncoder, authService);
    }

    @Test
    void 내_정보에는_비밀번호_보유_여부와_연동된_소셜_계정이_담긴다() {
        User user = userOf("encoded");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userOauthAccountRepository.findAllByUserId(USER_ID)).thenReturn(List.of(UserOauthAccount.builder()
                .user(user)
                .provider(OauthProvider.KAKAO)
                .providerUserId("kakao-1")
                .build()));

        UserResponse response = userService.getMe(USER_ID);

        assertThat(response.email()).isEqualTo("user@mieumon.com");
        assertThat(response.hasPassword()).isTrue();
        assertThat(response.linkedProviders()).containsExactly(OauthProvider.KAKAO);
    }

    @Test
    void 소셜_전용_계정은_비밀번호가_없다고_알려준다() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(userOf(null)));

        assertThat(userService.getMe(USER_ID).hasPassword()).isFalse();
    }

    /** 탈퇴해도 이미 나간 access 토큰은 만료까지 유효하다 — 그 토큰으로 정보를 보거나 바꾸면 안 된다. */
    @Test
    void 탈퇴한_계정은_내_정보를_조회할_수_없다() {
        User user = userOf("encoded");
        user.withdraw();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.getMe(USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.WITHDRAWN_USER);
    }

    @Test
    void 탈퇴하면_이메일_닉네임_비밀번호를_비식별화한다() {
        User user = userOf("encoded");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        userService.withdraw(USER_ID);

        assertThat(user.isWithdrawn()).isTrue();
        assertThat(user.getWithdrawnAt()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("withdrawn:" + USER_ID);
        assertThat(user.getNickname()).isEqualTo("탈퇴회원");
        assertThat(user.getPassword()).isNull();
    }

    /** 소셜 연동이 남아 있으면 같은 소셜 계정으로 다시 로그인할 때 탈퇴한 계정이 찾아져 재가입이 막힌다. */
    @Test
    void 탈퇴하면_refresh_토큰과_소셜_연동을_지운다() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(userOf(null)));

        userService.withdraw(USER_ID);

        verify(refreshTokenRepository).deleteAllByUserId(USER_ID);
        verify(userOauthAccountRepository).deleteAllByUserId(USER_ID);
    }

    @Test
    void 이미_탈퇴한_계정은_다시_탈퇴할_수_없다() {
        User user = userOf("encoded");
        user.withdraw();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.withdraw(USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.WITHDRAWN_USER);
    }

    @Test
    void 닉네임을_바꿀_수_있다() {
        User user = userOf("encoded");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        UserResponse response = userService.updateNickname(USER_ID, new UserUpdateRequest("새닉네임"));

        assertThat(response.nickname()).isEqualTo("새닉네임");
        assertThat(user.getNickname()).isEqualTo("새닉네임");
    }

    @Test
    void 비밀번호를_바꾸면_기존_refresh_토큰을_폐기하고_새_토큰을_발급한다() {
        User user = userOf("old-encoded");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldpassword", "old-encoded")).thenReturn(true);
        when(passwordEncoder.encode("newpassword1")).thenReturn("new-encoded");
        TokenResponse issued = TokenResponse.of("access", "refresh");
        when(authService.issueTokens(user)).thenReturn(issued);

        TokenResponse response =
                userService.changePassword(USER_ID, new PasswordChangeRequest("oldpassword", "newpassword1"));

        assertThat(user.getPassword()).isEqualTo("new-encoded");
        assertThat(response).isEqualTo(issued);
        verify(refreshTokenRepository).deleteAllByUserId(USER_ID);
    }

    @Test
    void 현재_비밀번호가_틀리면_400이고_비밀번호와_토큰은_그대로다() {
        User user = userOf("old-encoded");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "old-encoded")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(USER_ID, new PasswordChangeRequest("wrong", "newpassword1")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_CURRENT_PASSWORD);
        assertThat(user.getPassword()).isEqualTo("old-encoded");
        verify(refreshTokenRepository, never()).deleteAllByUserId(any());
    }

    @Test
    void 소셜_전용_계정은_비밀번호를_바꿀_수_없다() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(userOf(null)));

        assertThatThrownBy(() -> userService.changePassword(USER_ID, new PasswordChangeRequest("any", "newpassword1")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PASSWORD_NOT_SET);
    }

    private User userOf(String encodedPassword) {
        User user = User.builder()
                .email("user@mieumon.com")
                .password(encodedPassword)
                .nickname("보호자")
                .build();
        ReflectionTestUtils.setField(user, "id", USER_ID);
        return user;
    }
}
