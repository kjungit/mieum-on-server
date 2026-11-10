package org.example.mieumonserver.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.user.dto.request.LoginRequest;
import org.example.mieumonserver.domain.user.dto.request.SignUpRequest;
import org.example.mieumonserver.domain.user.dto.response.SignUpResponse;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserStatus;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private ChildRepository childRepository;

    private static final LocalDate ADULT_BIRTH_DATE = LocalDate.of(1990, 1, 1);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository, refreshTokenRepository, childRepository, passwordEncoder, jwtTokenProvider);
    }

    @Test
    void 회원가입에_성공하면_응답에_비밀번호가_포함되지_않는다() {
        SignUpRequest request = new SignUpRequest("new@mieumon.com", "password1234", "닉네임", ADULT_BIRTH_DATE);
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        SignUpResponse response = authService.signUp(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo(request.email());
        assertThat(response.nickname()).isEqualTo(request.nickname());
        verify(passwordEncoder).encode(request.password());
    }

    @Test
    void 회원가입하면_닉네임과_생년월일로_본인_프로필이_함께_만들어진다() {
        SignUpRequest request = new SignUpRequest("new@mieumon.com", "password1234", "닉네임", ADULT_BIRTH_DATE);
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 7L);
            return saved;
        });

        authService.signUp(request);

        ArgumentCaptor<Child> captor = ArgumentCaptor.forClass(Child.class);
        verify(childRepository).save(captor.capture());
        Child self = captor.getValue();
        assertThat(self.getUserId()).isEqualTo(7L);
        assertThat(self.getName()).isEqualTo("닉네임");
        assertThat(self.getBirthDate()).isEqualTo(ADULT_BIRTH_DATE);
        assertThat(self.getRelation()).isEqualTo(ProfileRelation.SELF);
    }

    @Test
    void 만_14세_미만은_회원가입할_수_없다() {
        SignUpRequest request =
                new SignUpRequest("kid@mieumon.com", "password1234", "닉네임", LocalDate.now().minusYears(14).plusDays(1));
        when(userRepository.existsByEmail(request.email())).thenReturn(false);

        assertThatThrownBy(() -> authService.signUp(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
        verify(userRepository, never()).save(any());
        verify(childRepository, never()).save(any());
    }

    @Test
    void 이미_가입된_이메일이면_회원가입에_실패한다() {
        SignUpRequest request = new SignUpRequest("dup@mieumon.com", "password1234", "닉네임", ADULT_BIRTH_DATE);
        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> authService.signUp(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 이메일과_비밀번호가_일치하면_토큰을_발급한다() {
        User user = activeUser(1L, "user@mieumon.com", "encoded-password");
        LoginRequest request = new LoginRequest("user@mieumon.com", "raw-password");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(true);
        when(jwtTokenProvider.generateAccessToken(1L, "USER")).thenReturn("access-token");
        when(jwtTokenProvider.generateRefreshToken(1L)).thenReturn("refresh-token");
        when(jwtTokenProvider.getExpiration("refresh-token")).thenReturn(Instant.now().plusSeconds(3600));

        TokenResponse response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
    }

    @Test
    void 존재하지_않는_이메일이면_로그인에_실패한다() {
        LoginRequest request = new LoginRequest("unknown@mieumon.com", "raw-password");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void 비밀번호가_일치하지_않으면_로그인에_실패한다() {
        User user = activeUser(1L, "user@mieumon.com", "encoded-password");
        LoginRequest request = new LoginRequest("user@mieumon.com", "wrong-password");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void 비밀번호가_없는_OAuth_전용_계정은_비밀번호_로그인에_실패한다() {
        User user = User.builder().email("oauth-only@mieumon.com").nickname("닉네임").build();
        ReflectionTestUtils.setField(user, "id", 1L);
        LoginRequest request = new LoginRequest("oauth-only@mieumon.com", "raw-password");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    /**
     * 탈퇴하면 이메일·비밀번호가 비식별화돼 원래 이메일로는 찾을 수조차 없다. 그래도 비식별화되지 않은
     * 탈퇴 계정(수동 DB 작업 등)이 남아 있을 수 있어 로그인 경로의 상태 확인을 유지한다.
     */
    @Test
    void 비식별화되지_않은_탈퇴_계정도_비밀번호가_맞아도_로그인에_실패한다() {
        User user = activeUser(1L, "withdrawn@mieumon.com", "encoded-password");
        ReflectionTestUtils.setField(user, "status", UserStatus.WITHDRAWN);
        LoginRequest request = new LoginRequest("withdrawn@mieumon.com", "raw-password");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.WITHDRAWN_USER);
    }

    private User activeUser(Long id, String email, String encodedPassword) {
        User user = User.builder()
                .email(email)
                .password(encodedPassword)
                .nickname("닉네임")
                .build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
