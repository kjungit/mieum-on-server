package org.example.mieumonserver.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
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

/**
 * 회원가입 → 로그인 → 재발급 → 로그아웃 → 탈퇴로 이어지는 인증 수명주기를 검증한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthLifecycleTest {

    private static final String EMAIL = "lifecycle@mieumon.com";
    private static final String PASSWORD = "password1234";

    @Autowired
    private MockMvc mockMvc;

    private MockMvcTester mvcTester;

    private Number userId;

    @BeforeEach
    void setUp() throws Exception {
        mvcTester = create(mockMvc);
        MvcTestResult result = signUp();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        userId = JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
    }

    private MvcTestResult login() {
        return mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}")
                .exchange();
    }

    private String read(MvcTestResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private MvcTestResult reissue(String refreshToken) {
        return mvcTester
                .post()
                .uri("/api/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}")
                .exchange();
    }

    @Test
    void 리프레시_토큰으로_새_토큰을_발급받는다() throws Exception {
        String refreshToken = read(login(), "$.data.refreshToken");

        MvcTestResult result = reissue(refreshToken);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(read(result, "$.data.accessToken")).isNotBlank();
    }

    @Test
    void 재발급하면_쓰던_리프레시_토큰은_무효가_된다() throws Exception {
        String refreshToken = read(login(), "$.data.refreshToken");
        reissue(refreshToken).assertThat().hasStatus(HttpStatus.OK);

        assertThat(reissue(refreshToken)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 로그아웃하면_리프레시_토큰을_더_쓸_수_없다() throws Exception {
        String refreshToken = read(login(), "$.data.refreshToken");

        mvcTester
                .post()
                .uri("/api/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}")
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.OK);

        assertThat(reissue(refreshToken)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 발급받지_않은_리프레시_토큰으로는_재발급할_수_없다() {
        assertThat(reissue("not-a-real-token")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult signUp() {
        return mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\",\"nickname\":\"보호자\",\"birthDate\":\"1990-01-01\"}")
                .exchange();
    }

    private void withdraw(String accessToken) {
        mvcTester
                .delete()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    /** 탈퇴하면 이메일이 비식별화돼 그 이메일로 된 계정 자체가 없다(기획서 v1 §11.1 이슈#13). */
    @Test
    void 탈퇴하면_다시_로그인할_수_없다() throws Exception {
        withdraw(read(login(), "$.data.accessToken"));

        assertThat(login()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 탈퇴한_이메일로_바로_다시_가입할_수_있다() throws Exception {
        withdraw(read(login(), "$.data.accessToken"));

        MvcTestResult result = signUp();

        assertThat(result).hasStatus(HttpStatus.CREATED);
        Number newUserId = JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        assertThat(newUserId.longValue()).isNotEqualTo(userId.longValue());
        assertThat(login()).hasStatus(HttpStatus.OK);
    }

    @Test
    void 탈퇴하면_발급해둔_리프레시_토큰도_무효가_된다() throws Exception {
        MvcTestResult loginResult = login();
        String accessToken = read(loginResult, "$.data.accessToken");
        String refreshToken = read(loginResult, "$.data.refreshToken");

        mvcTester
                .delete()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(reissue(refreshToken)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 토큰_없이_탈퇴하면_401이다() {
        assertThat(mvcTester.delete().uri("/api/users/me").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
