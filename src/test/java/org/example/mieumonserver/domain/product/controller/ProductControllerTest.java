package org.example.mieumonserver.domain.product.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private FoodQrClient foodQrClient;

    private MockMvcTester mvcTester;
    private String accessToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        // 이 컨트롤러의 쓰기 API는 ADMIN 전용이다 (global/security/SecurityConfig).
        User user = userRepository.save(User.builder()
                .email("product-tester@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), UserRole.ADMIN.name());
    }

    @Test
    void 토큰_없이_제품_목록을_조회하면_401이다() {
        mvcTester.get().uri("/api/products").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 이미_등록된_바코드면_409다() throws Exception {
        createProduct("8801111111111", "중복제품");

        mvcTester
                .post()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"barcode":"8801111111111","name":"다른이름","manufacturer":"제조사"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(409);
    }

    @Test
    void 제품_등록부터_원재료_영양정보까지_전체_흐름이_동작한다() throws Exception {
        Long productId = createProduct("8802222222222", "아기 과자");

        mvcTester
                .get()
                .uri("/api/products?keyword=과자")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .get()
                .uri("/api/products?barcode=8802222222222")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .get()
                .uri("/api/products/{id}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.nutrition")
                .isNull();

        mvcTester
                .put()
                .uri("/api/products/{id}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"barcode":"8802222222222","name":"아기 과자(수정)","manufacturer":"제조사"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.name")
                .isEqualTo("아기 과자(수정)");

        Ingredient ingredient = ingredientRepository.save(
                Ingredient.builder().name("밀").type(IngredientType.ALLERGEN).build());

        var addResult = mvcTester
                .post()
                .uri("/api/products/{id}/ingredients", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"ingredientId":%d,"displayOrder":0}
                        """
                                .formatted(ingredient.getId()))
                .exchange();
        addResult.assertThat().hasStatus(201);
        Long productIngredientId = readLong(addResult, "$.data.id");

        mvcTester
                .get()
                .uri("/api/products/{id}/ingredients", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        mvcTester
                .delete()
                .uri("/api/products/{id}/ingredients/{piId}", productId, productIngredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);

        mvcTester
                .put()
                .uri("/api/products/{id}/nutrition", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"basis":"PER_100G","calories":120,"sugar":5}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.calories")
                .isEqualTo(120);

        mvcTester
                .get()
                .uri("/api/products/{id}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.nutrition.calories")
                .isEqualTo(120);
    }

    // FoodQrImportService는 REQUIRES_NEW로 별도 트랜잭션에 커밋하므로, 이 테스트가 저장하는
    // 제품은 클래스 레벨 @Transactional 롤백 대상이 아니다 — 다른 바코드를 써서 충돌을 피한다.
    @Test
    void 자체_DB에_없는_바코드는_푸드QR_조회_결과로_대체된다() {
        FoodQrProduct data = new FoodQrProduct(
                "외부 조회 제품",
                "외부 제조사",
                "소스",
                "ext-1",
                "설탕, 고추장",
                List.of(),
                List.of(new FoodQrNutrient("열량", BigDecimal.valueOf(100), "kcal")),
                BigDecimal.valueOf(90),
                "g");
        when(foodQrClient.findByBarcode(any())).thenReturn(Optional.of(data));

        mvcTester
                .get()
                .uri("/api/products?barcode=9990000000000")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data[0].name")
                .isEqualTo("외부 조회 제품");
    }

    private Long createProduct(String barcode, String name) throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"barcode":"%s","name":"%s","manufacturer":"제조사"}
                        """
                                .formatted(barcode, name))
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
