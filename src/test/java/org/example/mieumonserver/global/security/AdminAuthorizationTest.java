package org.example.mieumonserver.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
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
 * 운영 데이터 쓰기가 ADMIN에게만 열려 있는지 검증한다. 이 규칙이 없던 시절에는 회원가입만
 * 하면 누구나 성분 별칭을 지워 알레르기 경고를 누락시킬 수 있었다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String userToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("normal@mieumon.com").password("x").nickname("보호자").build());
        User admin = userRepository.save(User.builder()
                .email("admin@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        userToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getRole().name());
        adminToken = jwtTokenProvider.generateAccessToken(admin.getId(), admin.getRole().name());
    }

    private MvcTestResult createIngredient(String token) {
        return mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"권한테스트성분\",\"type\":\"ETC\"}")
                .exchange();
    }

    @Test
    void 일반_사용자는_성분을_등록할_수_없다() {
        assertThat(createIngredient(userToken)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 권한_거부_응답도_공통_에러_포맷을_따른다() {
        assertThat(createIngredient(userToken))
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("U006");
    }

    @Test
    void 관리자는_성분을_등록할_수_있다() {
        assertThat(createIngredient(adminToken)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void 일반_사용자도_성분_조회는_할_수_있다() {
        assertThat(mvcTester
                        .get()
                        .uri("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .exchange())
                .hasStatus(HttpStatus.OK);
    }

    @Test
    void 일반_사용자는_제품을_등록할_수_없다() {
        assertThat(mvcTester
                        .post()
                        .uri("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"권한테스트제품\",\"source\":\"SELF\"}")
                        .exchange())
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 리프레시_토큰으로는_API를_호출할_수_없다() {
        String refreshToken = jwtTokenProvider.generateRefreshToken(1L);

        assertThat(mvcTester
                        .get()
                        .uri("/api/ingredients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken)
                        .exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
