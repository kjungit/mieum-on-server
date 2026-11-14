package org.example.mieumonserver.domain.analysis.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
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
class AnalysisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Autowired
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    private Long userId;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("analysis-tester@mieumon.com").password("x").nickname("테스터").build());
        userId = user.getId();
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), "USER");
        // 성분·제품 같은 운영 데이터 쓰기는 ADMIN 전용이라, 픽스처 생성에만 별도 토큰을 쓴다.
        User admin = userRepository.save(User.builder()
                .email("admin-" + user.getId() + "@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        adminToken = jwtTokenProvider.generateAccessToken(admin.getId(), UserRole.ADMIN.name());
    }

    @Test
    void 토큰_없이_분석을_요청하면_401이다() {
        mvcTester.get().uri("/api/analysis?childId=1&productId=1").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 다른_사용자의_아이로_분석을_요청하면_404다() throws Exception {
        Long childId = createChild();

        User otherUser = userRepository.save(
                User.builder().email("other@mieumon.com").password("x").nickname("타인").build());
        String otherToken = jwtTokenProvider.generateAccessToken(otherUser.getId(), "USER");

        mvcTester
                .get()
                .uri("/api/analysis?childId={childId}&productId=1", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    @Test
    void 알레르기_HAS_성분이_포함된_제품은_종합등급이_RED다() throws Exception {
        Long childId = createChild();
        Long ingredientId = createIngredient("우유");
        Long ruleId = createAllergyRule(ingredientId);
        createEvidence(ruleId);
        Long productId = createProduct();
        linkProductIngredient(productId, ingredientId);
        registerAllergy(childId, ingredientId, "HAS");

        mvcTester
                .get()
                .uri("/api/analysis?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.overallGrade")
                .isEqualTo("RED");
    }

    @Test
    void 분석_근거에_요약_문구가_함께_내려온다() throws Exception {
        Long childId = createChild();
        Long ingredientId = createIngredient("우유");
        createEvidence(createAllergyRule(ingredientId));
        Long productId = createProduct();
        linkProductIngredient(productId, ingredientId);
        registerAllergy(childId, ingredientId, "HAS");

        mvcTester
                .get()
                .uri("/api/analysis?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.allergyWarnings[0].evidences[0].description")
                .isEqualTo("우유는 표시 대상 알레르기 유발물질이다");
    }

    @Test
    void 토큰_없이_스캔_분석을_요청하면_401이다() {
        mvcTester.get().uri("/api/analysis/scans/1?childId=1").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 스캔을_아이_기준으로_분석하고_매칭_실패_원재료를_함께_돌려준다() throws Exception {
        Long childId = createChild();
        Long ingredientId = createIngredient("우유");
        registerAllergy(childId, ingredientId, "HAS");
        Long scanId = createScan(userId, ingredientId, "우유", "XX농축액");

        MvcTestResult result = mvcTester
                .get()
                .uri("/api/analysis/scans/{scanId}?childId={childId}", scanId, childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(200);
        result.assertThat().bodyJson().extractingPath("$.data.overallGrade").isEqualTo("RED");
        result.assertThat().bodyJson().extractingPath("$.data.needsReview").isEqualTo(true);
        result.assertThat().bodyJson().extractingPath("$.data.allergyWarnings[0].ingredientName").isEqualTo("우유");
        result.assertThat().bodyJson().extractingPath("$.data.unmatchedTexts[0]").isEqualTo("XX농축액");
    }

    @Test
    void 다른_사용자의_스캔을_분석하면_404다() throws Exception {
        Long childId = createChild();
        User otherUser = userRepository.save(
                User.builder().email("scan-owner@mieumon.com").password("x").nickname("타인").build());
        Long othersScanId = createScan(otherUser.getId(), null, null, "정제수");

        mvcTester
                .get()
                .uri("/api/analysis/scans/{scanId}?childId={childId}", othersScanId, childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    @Test
    void 알레르기가_없으면_종합등급이_GREEN이다() throws Exception {
        Long childId = createChild();
        Long productId = createProduct();

        mvcTester
                .get()
                .uri("/api/analysis?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.overallGrade")
                .isEqualTo("GREEN");
    }

    @Test
    void 토큰_없이_비교를_요청하면_401이다() {
        mvcTester.get().uri("/api/analysis/compare?childId=1&productIds=1,2").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 서로_다른_두_제품을_비교하면_배열로_반환한다() throws Exception {
        Long childId = createChild();
        // 바코드 없는 제품은 (이름, 제조사)로 구분되므로 이름이 달라야 서로 다른 제품이다.
        Long productId1 = createProduct("A 과자", "과자");
        Long productId2 = createProduct("B 과자", "과자");

        var result = mvcTester
                .get()
                .uri("/api/analysis/compare?childId={childId}&productIds={p1},{p2}", childId, productId1, productId2)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(200);
        List<?> data = JsonPath.read(result.getResponse().getContentAsString(), "$.data");
        assertThat(data).hasSize(2);
    }

    @Test
    void 제품을_1개만_넘기면_400이다() throws Exception {
        Long childId = createChild();
        Long productId = createProduct();

        mvcTester
                .get()
                .uri("/api/analysis/compare?childId={childId}&productIds={p1}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    @Test
    void 토큰_없이_대체_제품을_요청하면_401이다() {
        mvcTester
                .get()
                .uri("/api/analysis/alternatives?childId=1&productId=1")
                .exchange()
                .assertThat()
                .hasStatus(401);
    }

    @Test
    void 같은_카테고리의_안전한_제품만_대체_제품으로_반환한다() throws Exception {
        Long childId = createChild();
        Long ingredientId = createIngredient("우유");
        Long ruleId = createAllergyRule(ingredientId);
        createEvidence(ruleId);
        Long riskyProductId = createProduct("A 과자", "과자");
        linkProductIngredient(riskyProductId, ingredientId);
        registerAllergy(childId, ingredientId, "HAS");
        Long safeProductId = createProduct("B 과자", "과자");

        var result = mvcTester
                .get()
                .uri("/api/analysis/alternatives?childId={childId}&productId={productId}", childId, riskyProductId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(200);
        String content = result.getResponse().getContentAsString();
        List<?> data = JsonPath.read(content, "$.data");
        assertThat(data).hasSize(1);
        Integer alternativeId = JsonPath.read(content, "$.data[0].id");
        assertThat(alternativeId.longValue()).isEqualTo(safeProductId);
    }

    @Test
    void 카테고리가_없는_제품은_대체_제품_목록이_비어있다() throws Exception {
        Long childId = createChild();
        Long productId = createProduct();

        var result = mvcTester
                .get()
                .uri("/api/analysis/alternatives?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(200);
        List<?> data = JsonPath.read(result.getResponse().getContentAsString(), "$.data");
        assertThat(data).isEmpty();
    }

    private Long createChild() throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/children")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"아이","birthDate":"2025-01-01"}
                        """)
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private Long createIngredient(String name) throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","type":"ALLERGEN"}
                        """.formatted(name))
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private Long createAllergyRule(Long ingredientId) throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/ingredients/{id}/rules", ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ruleType":"ALLERGY","severity":"RED"}
                        """)
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private void createEvidence(Long ruleId) {
        mvcTester
                .post()
                .uri("/api/ingredient-rules/{ruleId}/evidences", ruleId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"title":"식품 알레르기 유발물질 표시 기준","sourceOrg":"식품의약품안전처","description":"우유는 표시 대상 알레르기 유발물질이다"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(201);
    }

    private Long createProduct() throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"아기 과자","manufacturer":"제조사"}
                        """)
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private Long createProduct(String name, String category) throws Exception {
        var result = mvcTester
                .post()
                .uri("/api/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","manufacturer":"제조사","category":"%s"}
                        """.formatted(name, category))
                .exchange();
        result.assertThat().hasStatus(201);
        return readLong(result, "$.data.id");
    }

    private void linkProductIngredient(Long productId, Long ingredientId) {
        mvcTester
                .post()
                .uri("/api/products/{id}/ingredients", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"ingredientId":%d,"displayOrder":0}
                        """
                                .formatted(ingredientId))
                .exchange()
                .assertThat()
                .hasStatus(201);
    }

    private void registerAllergy(Long childId, Long ingredientId, String status) {
        mvcTester
                .put()
                .uri("/api/children/{childId}/allergies/{ingredientId}", childId, ingredientId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status":"%s"}
                        """.formatted(status))
                .exchange()
                .assertThat()
                .hasStatus(200);
    }

    /**
     * 스캔은 OCR 업로드 API 대신 저장소로 직접 만든다 — 업로드 API는 트랜잭션 없이 돌아 이 클래스의
     * 테스트 트랜잭션 안에서 만든(커밋 안 된) 성분을 볼 수 없다. matchedText가 null이면 매칭 항목 없이
     * unmatchedText만 넣는다.
     */
    private Long createScan(Long ownerId, Long matchedIngredientId, String matchedText, String unmatchedText) {
        RawIngredientScan scan = rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(ownerId)
                .imageUrl("/uploads/scan.jpg")
                .ocrRawText("원문")
                .build());
        int order = 0;
        if (matchedText != null) {
            rawIngredientScanItemRepository.save(RawIngredientScanItem.builder()
                    .rawIngredientScan(scan)
                    .rawText(matchedText)
                    .ingredientId(matchedIngredientId)
                    .displayOrder(order++)
                    .build());
        }
        rawIngredientScanItemRepository.save(RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText(unmatchedText)
                .displayOrder(order)
                .build());
        return scan.getId();
    }

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
