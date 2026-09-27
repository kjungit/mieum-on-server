package org.example.mieumonserver.domain.analysis.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.ai.AiExplanationClient;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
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
 * 클래스 레벨 {@code @Transactional}을 달지 않는다 — {@code AiExplanationService.explain}은 LLM 호출
 * 동안 커넥션을 잡지 않도록 트랜잭션 없이(NOT_SUPPORTED) 돌아서, 테스트 트랜잭션 안에서 만든 커밋되지
 * 않은 픽스처를 볼 수 없다. 대신 만든 데이터를 {@link #tearDown()}에서 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AiExplanationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private AiExplanationRepository aiExplanationRepository;

    @Autowired
    private ChildRepository childRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> childIds = new ArrayList<>();
    private final List<Long> productIds = new ArrayList<>();

    @MockitoBean
    private AiExplanationClient aiExplanationClient;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("ai-explanation-tester@mieumon.com").password("x").nickname("테스터").build());
        userIds.add(user.getId());
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), "USER");
        // 성분·제품 같은 운영 데이터 쓰기는 ADMIN 전용이라, 픽스처 생성에만 별도 토큰을 쓴다.
        User admin = userRepository.save(User.builder()
                .email("admin-" + user.getId() + "@mieumon.com")
                .password("x")
                .nickname("운영자")
                .role(UserRole.ADMIN)
                .build());
        userIds.add(admin.getId());
        adminToken = jwtTokenProvider.generateAccessToken(admin.getId(), UserRole.ADMIN.name());
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            aiExplanationRepository.findAll().stream()
                    .filter(explanation -> productIds.contains(explanation.getProductId()))
                    .forEach(aiExplanationRepository::delete);
            childRepository.deleteAllById(childIds);
            productRepository.deleteAllById(productIds);
            userRepository.deleteAllById(userIds);
        });
    }

    @Test
    void 토큰_없이_설명을_요청하면_401이다() {
        mvcTester
                .get()
                .uri("/api/analysis/explanation?childId=1&productId=1")
                .exchange()
                .assertThat()
                .hasStatus(401);
    }

    @Test
    void 같은_조건으로_다시_요청하면_캐시를_재사용하고_AI를_다시_호출하지_않는다() throws Exception {
        when(aiExplanationClient.explain(any(AiExplanationPrompt.class))).thenReturn("생성된 설명 텍스트");
        Long childId = createChild();
        Long productId = createProduct();

        mvcTester
                .get()
                .uri("/api/analysis/explanation?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.explanationText")
                .isEqualTo("생성된 설명 텍스트");

        mvcTester
                .get()
                .uri("/api/analysis/explanation?childId={childId}&productId={productId}", childId, productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.cached")
                .isEqualTo(true);

        verify(aiExplanationClient, times(1)).explain(any(AiExplanationPrompt.class));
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
        Long childId = readLong(result, "$.data.id");
        childIds.add(childId);
        return childId;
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
        Long productId = readLong(result, "$.data.id");
        productIds.add(productId);
        return productId;
    }

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
