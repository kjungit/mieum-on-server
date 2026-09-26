package org.example.mieumonserver.domain.analysis.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.ai.AiExplanationClient;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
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
class AiExplanationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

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
        return readLong(result, "$.data.id");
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

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
