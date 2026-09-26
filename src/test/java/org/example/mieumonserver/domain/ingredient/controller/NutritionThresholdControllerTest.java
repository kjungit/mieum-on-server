package org.example.mieumonserver.domain.ingredient.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import java.math.BigDecimal;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;
import org.example.mieumonserver.domain.ingredient.repository.NutritionThresholdRepository;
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

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NutritionThresholdControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NutritionThresholdRepository nutritionThresholdRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String userToken;
    private String adminToken;
    private Long thresholdId;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("threshold-user@mieumon.com").password("x").nickname("보호자").build());
        User admin = userRepository.save(User.builder()
                .email("threshold-admin@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        userToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getRole().name());
        adminToken = jwtTokenProvider.generateAccessToken(admin.getId(), admin.getRole().name());

        thresholdId = nutritionThresholdRepository
                .save(NutritionThreshold.builder()
                        .nutrient(Nutrient.SODIUM)
                        .basis(ThresholdBasis.PER_100G)
                        .minAgeMonth(0)
                        .maxAgeMonth(36)
                        .thresholdValue(BigDecimal.valueOf(50))
                        .severity(Severity.YELLOW)
                        .sourceOrg("WHO Regional Office for Europe")
                        .sourceTitle("Ending inappropriate promotion of commercially available complementary foods (2019)")
                        .sourceUrl("https://example.org")
                        .description("100g당 나트륨 50mg을 넘습니다.")
                        .build())
                .getId();
    }

    @Test
    void 일반_사용자도_임계치와_그_출처를_조회할_수_있다() {
        MvcTestResult result = mvcTester
                .get()
                .uri("/api/nutrition-thresholds")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.data[0].sourceOrg")
                .isEqualTo("WHO Regional Office for Europe");
    }

    @Test
    void 일반_사용자는_임계치를_수정할_수_없다() {
        assertThat(update(userToken, "999.00")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 관리자는_임계치를_수정할_수_있다() {
        assertThat(update(adminToken, "70.00")).hasStatus(HttpStatus.OK);
        assertThat(nutritionThresholdRepository
                        .findById(thresholdId)
                        .orElseThrow()
                        .getThresholdValue())
                .isEqualByComparingTo("70.00");
    }

    @Test
    void 사용자에게_그대로_노출되는_설명은_비워둘_수_없다() {
        MvcTestResult result = mvcTester
                .put()
                .uri("/api/nutrition-thresholds/{id}", thresholdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"thresholdValue\":70.00,\"severity\":\"YELLOW\",\"description\":\"  \"}")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult update(String token, String value) {
        return mvcTester
                .put()
                .uri("/api/nutrition-thresholds/{id}", thresholdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"thresholdValue\":" + value + ",\"severity\":\"YELLOW\",\"description\":\"수정된 설명\"}")
                .exchange();
    }
}
