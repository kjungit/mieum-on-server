package org.example.mieumonserver.domain.product.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 클래스 레벨 {@code @Transactional}을 달지 않는다 — 제품 목록 조회({@code ProductService.list})는 푸드QR
 * 외부 호출 동안 커넥션을 잡지 않도록 트랜잭션 없이(NOT_SUPPORTED) 돌아서, 테스트 트랜잭션 안에서 만든
 * 커밋되지 않은 제품을 볼 수 없다. 대신 만든 데이터를 {@link #tearDown()}에서 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

    private static final String FOOD_QR_BARCODE = "9990000000000";


    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private NutritionRepository nutritionRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ProductIngredientRepository productIngredientRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private FoodQrClient foodQrClient;

    private MockMvcTester mvcTester;
    private String accessToken;
    private Long userId;
    private final List<Long> productIds = new ArrayList<>();
    private final List<Long> ingredientIds = new ArrayList<>();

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
        userId = user.getId();
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), UserRole.ADMIN.name());
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            productRepository.findByBarcode(FOOD_QR_BARCODE).ifPresent(product -> productIds.add(product.getId()));
            productRepository.findAllById(productIds).forEach(product -> {
                productIngredientRepository.deleteAll(productIngredientRepository.findAllByProduct(product));
                nutritionRepository.findById(product.getId()).ifPresent(nutritionRepository::delete);
                productRepository.delete(product);
            });
            ingredientRepository.deleteAllById(ingredientIds);
            userRepository.deleteById(userId);
        });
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
                .extractingPath("$.data.items.length()")
                .isEqualTo(1);

        mvcTester
                .get()
                .uri("/api/products?barcode=8802222222222")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.items.length()")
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
        ingredientIds.add(ingredient.getId());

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

    @Test
    void 카테고리_목록을_제품_수와_함께_돌려준다() throws Exception {
        createProduct("8803000000001", "쌀과자", "과자");
        createProduct("8803000000002", "야채과자", "과자");
        createProduct("8803000000003", "사과주스", "음료");

        MvcTestResult result = getWithToken("/api/products/categories");

        result.assertThat().hasStatus(200);
        // 카테고리명 오름차순이라 '과자'가 '음료'보다 앞이다.
        result.assertThat().bodyJson().extractingPath("$.data[0].category").isEqualTo("과자");
        result.assertThat().bodyJson().extractingPath("$.data[0].productCount").isEqualTo(2);
        result.assertThat().bodyJson().extractingPath("$.data[1].category").isEqualTo("음료");
        result.assertThat().bodyJson().extractingPath("$.data[1].productCount").isEqualTo(1);
    }

    @Test
    void 카테고리가_없는_제품은_카테고리_목록에_나오지_않는다() throws Exception {
        // 푸드QR로 임포트한 제품은 카테고리가 비어 있을 수 있다.
        createProduct("8803000000004", "카테고리없음");

        getWithToken("/api/products/categories")
                .assertThat()
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(0);
    }

    @Test
    void 검색_결과를_페이지로_나누고_다음_페이지가_있는지_알려준다() throws Exception {
        createProduct("8803000000011", "페이지과자 가", "과자");
        createProduct("8803000000012", "페이지과자 나", "과자");
        createProduct("8803000000013", "페이지과자 다", "과자");

        MvcTestResult first = getWithToken("/api/products?keyword=페이지과자&size=2");
        MvcTestResult second = getWithToken("/api/products?keyword=페이지과자&size=2&page=1");

        first.assertThat().bodyJson().extractingPath("$.data.items.length()").isEqualTo(2);
        first.assertThat().bodyJson().extractingPath("$.data.hasNext").isEqualTo(true);
        second.assertThat().bodyJson().extractingPath("$.data.items[0].name").isEqualTo("페이지과자 다");
        second.assertThat().bodyJson().extractingPath("$.data.hasNext").isEqualTo(false);
    }

    @Test
    void 음수_페이지는_400이다() {
        assertThat(getWithToken("/api/products?page=-1")).hasStatus(400);
    }

    @Test
    void 카테고리로_제품_목록을_거를_수_있다() throws Exception {
        createProduct("8803000000005", "쌀과자", "과자");
        createProduct("8803000000006", "사과주스", "음료");

        MvcTestResult result = getWithToken("/api/products?category=과자");

        result.assertThat().hasStatus(200);
        result.assertThat().bodyJson().extractingPath("$.data.items.length()").isEqualTo(1);
        result.assertThat().bodyJson().extractingPath("$.data.items[0].name").isEqualTo("쌀과자");
    }

    @Test
    void 카테고리와_검색어를_함께_걸_수_있다() throws Exception {
        createProduct("8803000000007", "쌀과자", "과자");
        createProduct("8803000000008", "야채과자", "과자");
        createProduct("8803000000009", "쌀음료", "음료");

        MvcTestResult result = getWithToken("/api/products?category=과자&keyword=쌀");

        result.assertThat().bodyJson().extractingPath("$.data.items.length()").isEqualTo(1);
        result.assertThat().bodyJson().extractingPath("$.data.items[0].name").isEqualTo("쌀과자");
    }

    @Test
    void 빈_문자열_파라미터는_조건으로_걸지_않는다() throws Exception {
        // 프론트가 입력값을 비웠을 때 결과가 0건이 되면 안 된다.
        createProduct("8803000000010", "쌀과자", "과자");

        getWithToken("/api/products?category=&keyword=")
                .assertThat()
                .bodyJson()
                .extractingPath("$.data.items.length()")
                .isEqualTo(1);
    }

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
                "g",
                null);
        when(foodQrClient.findByBarcode(any())).thenReturn(Optional.of(data));

        mvcTester
                .get()
                .uri("/api/products?barcode=" + FOOD_QR_BARCODE)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.items[0].name")
                .isEqualTo("외부 조회 제품");
    }

    private Long createProduct(String barcode, String name) throws Exception {
        return createProduct(barcode, name, null);
    }

    private Long createProduct(String barcode, String name, String category) throws Exception {
        String categoryField = category == null ? "" : ",\"category\":\"%s\"".formatted(category);
        var result = mvcTester
                .post()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"barcode":"%s","name":"%s","manufacturer":"제조사"%s}
                        """
                                .formatted(barcode, name, categoryField))
                .exchange();
        result.assertThat().hasStatus(201);
        Long productId = readLong(result, "$.data.id");
        productIds.add(productId);
        return productId;
    }

    private MvcTestResult getWithToken(String uri) {
        return mvcTester
                .get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();
    }

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
