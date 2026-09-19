package org.example.mieumonserver.domain.child.controller;

import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.user.entity.User;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChildControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String otherAccessToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);

        User user = userRepository.save(
                User.builder().email("child-owner@mieumon.com").password("x").nickname("소유자").build());
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), "USER");

        User otherUser = userRepository.save(
                User.builder().email("other-user@mieumon.com").password("x").nickname("타인").build());
        otherAccessToken = jwtTokenProvider.generateAccessToken(otherUser.getId(), "USER");
    }

    @Test
    void 토큰_없이_아이_목록을_조회하면_401이다() {
        mvcTester.get().uri("/api/children").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 아이_등록부터_삭제까지_전체_흐름이_동작한다() throws Exception {
        Long childId = registerChild(accessToken, "첫째");

        mvcTester
                .get()
                .uri("/api/children")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .get()
                .uri("/api/children/{id}", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.name")
                .isEqualTo("첫째");

        mvcTester
                .put()
                .uri("/api/children/{id}", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"name":"첫째(수정)","birthDate":"2025-01-01","gender":"FEMALE"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.name")
                .isEqualTo("첫째(수정)");

        Ingredient ingredient = ingredientRepository.save(
                Ingredient.builder().name("우유").type(IngredientType.ALLERGEN).build());

        mvcTester
                .put()
                .uri("/api/children/{childId}/allergies/{ingredientId}", childId, ingredient.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status":"HAS"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.ingredientName")
                .isEqualTo("우유");

        mvcTester
                .get()
                .uri("/api/children/{childId}/allergies", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        Ingredient sugar =
                ingredientRepository.save(Ingredient.builder().name("설탕").type(IngredientType.ADDITIVE).build());

        mvcTester
                .post()
                .uri("/api/children/{childId}/caution-ingredients/{ingredientId}", childId, sugar.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.data.ingredientName")
                .isEqualTo("설탕");

        mvcTester
                .post()
                .uri("/api/children/{childId}/caution-ingredients/{ingredientId}", childId, sugar.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(409);

        mvcTester
                .get()
                .uri("/api/children/{childId}/caution-ingredients", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .delete()
                .uri("/api/children/{childId}/caution-ingredients/{ingredientId}", childId, sugar.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);

        mvcTester
                .delete()
                .uri("/api/children/{id}", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);
    }

    @Test
    void 다른_사용자의_아이는_조회할_수_없다() throws Exception {
        Long childId = registerChild(accessToken, "남의아이");

        mvcTester
                .get()
                .uri("/api/children/{id}", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAccessToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    @Test
    void 생년월일_없이_등록하면_400이다() {
        mvcTester
                .post()
                .uri("/api/children")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"아이"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    private Long registerChild(String token, String name) throws java.io.UnsupportedEncodingException {
        var result = mvcTester
                .post()
                .uri("/api/children")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"name":"%s","birthDate":"2025-01-01","gender":"MALE"}
                        """
                                .formatted(name))
                .exchange();
        result.assertThat().hasStatus(201);
        String content = result.getResponse().getContentAsString();
        Integer id = JsonPath.read(content, "$.data.id");
        return id.longValue();
    }
}
