package org.example.mieumonserver.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.oauth.OAuth2Client;
import org.example.mieumonserver.global.oauth.OAuthUserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean(name = "KAKAO")
    private OAuth2Client kakaoClient;

    private MockMvcTester mvcTester;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
    }

    @Test
    void 회원가입에_성공하면_201과_회원_정보를_반환한다() {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"signup@mieumon.com","password":"password1234","nickname":"닉네임","birthDate":"1990-01-01"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.data.email")
                .isEqualTo("signup@mieumon.com");
    }

    @Test
    void 이메일_형식이_아니면_회원가입에_실패한다() {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"invalid-email","password":"password1234","nickname":"닉네임","birthDate":"1990-01-01"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    @Test
    void 이미_가입된_이메일이면_회원가입에_실패한다() {
        signUp("dup@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"dup@mieumon.com","password":"password1234","nickname":"닉네임2","birthDate":"1990-01-01"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(409);
    }

    @Test
    void 가입한_이메일과_비밀번호로_로그인하면_토큰을_발급한다() {
        signUp("login@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"login@mieumon.com","password":"password1234"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.tokenType")
                .isEqualTo("Bearer");
    }

    @Test
    void 비밀번호가_틀리면_로그인에_실패한다() {
        signUp("wrongpw@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"wrongpw@mieumon.com","password":"wrong-password"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(401);
    }

    @Test
    void 지원하지_않는_provider로_인가_URL을_요청하면_400이다() {
        mvcTester.get().uri("/api/auth/oauth/naver/authorize-url").exchange().assertThat().hasStatus(400);
    }

    /** 외부 연동을 쓸 수 없으면 500이 아니라 503(E002)이다 — 클라이언트가 "잠시 후 다시 시도"를 안내한다. */
    @Test
    void 소셜_로그인_연동을_쓸_수_없으면_503이다() {
        when(kakaoClient.buildAuthorizationUrl(any(), any()))
                .thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "카카오 로그인 연동이 아직 설정되지 않았습니다."));

        var result = mvcTester.get().uri("/api/auth/oauth/kakao/authorize-url").exchange();

        result.assertThat().hasStatus(503);
        result.assertThat().bodyJson().extractingPath("$.code").isEqualTo("E002");
        // 벤더 쪽 사정은 응답에 싣지 않고 화면에 그대로 띄울 수 있는 안내만 준다.
        result.assertThat()
                .bodyJson()
                .extractingPath("$.message")
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE.getMessage());
    }

    @Test
    void 카카오_웹뷰_로그인_전체_흐름이_동작한다() {
        when(kakaoClient.buildAuthorizationUrl(any(), any())).thenReturn("https://kauth.kakao.com/authorize");

        mvcTester
                .get()
                .uri("/api/auth/oauth/kakao/authorize-url")
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.authorizationUrl")
                .isEqualTo("https://kauth.kakao.com/authorize");

        ArgumentCaptor<String> stateCaptor = ArgumentCaptor.forClass(String.class);
        verify(kakaoClient).buildAuthorizationUrl(stateCaptor.capture(), any());
        String state = stateCaptor.getValue();

        when(kakaoClient.fetchUserInfo(eq("auth-code"), any()))
                .thenReturn(new OAuthUserInfo("provider-1", "webview-tester@mieumon.com", true, "웹뷰테스터"));

        var callbackResult = mvcTester
                .get()
                .uri("/api/auth/oauth/kakao/callback?code=auth-code&state={state}", state)
                .exchange();
        callbackResult.assertThat().hasStatus(302);
        String location = callbackResult.getResponse().getHeader("Location");
        assertThat(location).startsWith("mieumon://oauth-callback?code=");

        String exchangeCode = location.substring(location.indexOf("code=") + "code=".length());

        mvcTester
                .post()
                .uri("/api/auth/oauth/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}
                        """.formatted(exchangeCode))
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.tokenType")
                .isEqualTo("Bearer");
    }

    @Test
    void state_없이_콜백하면_400이다() {
        mvcTester
                .get()
                .uri("/api/auth/oauth/kakao/callback?code=auth-code&state=unknown-state")
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    @Test
    void 사용자가_동의를_거부하면_에러와_함께_앱으로_리다이렉트한다() {
        var result = mvcTester
                .get()
                .uri("/api/auth/oauth/kakao/callback?error=access_denied")
                .exchange();

        result.assertThat().hasStatus(302);
        assertThat(result.getResponse().getHeader("Location")).isEqualTo("mieumon://oauth-callback?error=access_denied");
    }

    @Test
    void 존재하지_않는_교환코드로_토큰을_요청하면_400이다() {
        mvcTester
                .post()
                .uri("/api/auth/oauth/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"unknown-code"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    private void signUp(String email) {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"%s","password":"password1234","nickname":"닉네임","birthDate":"1990-01-01"}
                        """
                                .formatted(email))
                .exchange()
                .assertThat()
                .hasStatus(201);
    }
}
