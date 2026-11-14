package org.example.mieumonserver.domain.ingredient.controller;

import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IngredientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String accessToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        // 이 컨트롤러의 쓰기 API는 ADMIN 전용이다 (global/security/SecurityConfig).
        User user = userRepository.save(User.builder()
                .email("ingredient-tester@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), UserRole.ADMIN.name());
    }

    @Test
    void 토큰_없이_성분_목록을_조회하면_401이다() {
        mvcTester.get().uri("/api/ingredients").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 이름_없이_조회하면_전체_성분_목록을_반환한다() throws Exception {
        createIngredient("우유");
        createIngredient("계란");

        mvcTester
                .get()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(2);
    }

    @Test
    void 이름으로_부분_일치_검색을_한다() throws Exception {
        createIngredient("우유");
        createIngredient("계란");

        mvcTester
                .get()
                .uri("/api/ingredients?name=우유")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);
    }

    @Test
    void 이미_등록된_이름이면_409다() throws Exception {
        createIngredient("중복성분");

        mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"중복성분","type":"ALLERGEN"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(409);
    }

    @Test
    void 잘못된_enum_값이면_400이다() {
        mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"성분","type":"NOT_A_REAL_TYPE"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    @Test
    void 성분_동의어_규칙_근거_전체_흐름이_동작한다() throws Exception {
        Long ingredientId = createIngredient("우유");

        mvcTester
                .get()
                .uri("/api/ingredients/{id}", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.aliases.length()")
                .isEqualTo(0);

        mvcTester
                .put()
                .uri("/api/ingredients/{id}", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"우유","type":"ALLERGEN","description":"수정됨"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.description")
                .isEqualTo("수정됨");

        var aliasResult = mvcTester
                .post()
                .uri("/api/ingredients/{id}/aliases", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"aliasName":"밀크"}
                        """)
                .exchange();
        aliasResult.assertThat().hasStatus(201);
        Long aliasId = readLong(aliasResult, "$.data.id");

        mvcTester
                .get()
                .uri("/api/ingredients/{id}/aliases", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .delete()
                .uri("/api/ingredients/{id}/aliases/{aliasId}", ingredientId, aliasId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);

        var ruleResult = mvcTester
                .post()
                .uri("/api/ingredients/{id}/rules", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"ruleType":"AGE","minAgeMonth":12,"severity":"RED","description":"12개월 미만 주의"}
                        """)
                .exchange();
        ruleResult.assertThat().hasStatus(201);
        Long ruleId = readLong(ruleResult, "$.data.id");

        mvcTester
                .get()
                .uri("/api/ingredients/{id}/rules", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .put()
                .uri("/api/ingredient-rules/{ruleId}", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"minAgeMonth":24,"severity":"YELLOW"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.severity")
                .isEqualTo("YELLOW");

        var evidenceResult = mvcTester
                .post()
                .uri("/api/ingredient-rules/{ruleId}/evidences", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"title":"영유아 알레르기 기준","sourceOrg":"식품의약품안전처"}
                        """)
                .exchange();
        evidenceResult.assertThat().hasStatus(201);
        Long evidenceId = readLong(evidenceResult, "$.data.id");

        mvcTester
                .get()
                .uri("/api/ingredient-rules/{ruleId}/evidences", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .delete()
                .uri("/api/ingredient-rules/{ruleId}/evidences/{evidenceId}", ruleId, evidenceId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);
    }

    @Test
    void 규칙을_삭제하면_근거도_함께_사라진다() throws Exception {
        Long ingredientId = createIngredient("계란");

        var ruleResult = mvcTester
                .post()
                .uri("/api/ingredients/{id}/rules", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ruleType":"ALLERGY","severity":"RED"}
                        """)
                .exchange();
        ruleResult.assertThat().hasStatus(201);
        Long ruleId = readLong(ruleResult, "$.data.id");

        mvcTester
                .post()
                .uri("/api/ingredient-rules/{ruleId}/evidences", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"근거","sourceOrg":"식약처"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(201);

        mvcTester
                .delete()
                .uri("/api/ingredient-rules/{ruleId}", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);

        mvcTester
                .get()
                .uri("/api/ingredient-rules/{ruleId}/evidences", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    private Long createIngredient(String name) throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"name":"%s","type":"ALLERGEN","description":"설명"}
                        """
                                .formatted(name))
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
