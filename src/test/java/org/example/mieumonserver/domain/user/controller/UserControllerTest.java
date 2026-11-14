package org.example.mieumonserver.domain.user.controller;

import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입 → 로그인으로 실제 토큰을 받아 내 정보 API를 호출한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest {

    private static final String EMAIL = "me@mieumon.com";
    private static final String PASSWORD = "password1234";

    @Autowired
    private MockMvc mockMvc;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String refreshToken;

    @BeforeEach
    void setUp() throws Exception {
        mvcTester = create(mockMvc);
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\",\"nickname\":\"보호자\",\"birthDate\":\"1990-01-01\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult login = mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}")
                .exchange();
        accessToken = read(login, "$.data.accessToken");
        refreshToken = read(login, "$.data.refreshToken");
    }

    @Test
    void 토큰_없이_내_정보를_조회하면_401이다() {
        mvcTester.get().uri("/api/users/me").exchange().assertThat().hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 내_정보를_조회하면_비밀번호_해시는_내려오지_않는다() {
        MvcTestResult result = mvcTester
                .get()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(HttpStatus.OK);
        result.assertThat().bodyJson().extractingPath("$.data.email").isEqualTo(EMAIL);
        result.assertThat().bodyJson().extractingPath("$.data.hasPassword").isEqualTo(true);
        result.assertThat().bodyJson().doesNotHavePath("$.data.password");
    }

    @Test
    void 닉네임을_바꿀_수_있다() {
        mvcTester
                .patch()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"새닉네임\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.OK)
                .bodyJson()
                .extractingPath("$.data.nickname")
                .isEqualTo("새닉네임");
    }

    @Test
    void 빈_닉네임은_400이다() {
        mvcTester
                .patch()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\" \"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 비밀번호를_바꾸면_새_비밀번호로만_로그인되고_기존_refresh_토큰은_무효가_된다() {
        mvcTester
                .patch()
                .uri("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"newpassword1\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.OK)
                .bodyJson()
                .extractingPath("$.data.refreshToken")
                .isNotNull();

        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.UNAUTHORIZED);
        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"newpassword1\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.OK);
        mvcTester
                .post()
                .uri("/api/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /** 401이면 클라이언트가 세션 만료로 보고 강제 로그아웃시키므로, 현재 비밀번호 불일치는 400이어야 한다. */
    @Test
    void 현재_비밀번호가_틀리면_401이_아니라_400이다() {
        mvcTester
                .patch()
                .uri("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"wrongpassword\",\"newPassword\":\"newpassword1\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("U007");
    }

    private String read(MvcTestResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }
}
