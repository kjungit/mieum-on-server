package org.example.mieumonserver.domain.ocr.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RawIngredientScanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private OcrClient ocrClient;

    @MockitoBean
    private ImageStorage imageStorage;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("ocr-tester@mieumon.com").password("x").nickname("테스터").build());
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
    void 토큰_없이_스캔_목록을_조회하면_401이다() {
        mvcTester.get().uri("/api/ocr/scans").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 이미지를_업로드하면_성분을_매칭해서_스캔을_생성한다() throws Exception {
        createIngredient("우유");
        when(imageStorage.upload(any())).thenReturn("/uploads/fake.jpg");
        when(ocrClient.extractText(any())).thenReturn("정제수, 우유, XX농축액");

        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", "fake-image".getBytes());
        MvcTestResult result = mvcTester
                .post()
                .uri("/api/ocr/scans")
                .multipart()
                .file(image)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();

        result.assertThat().hasStatus(201);
        result.assertThat().bodyJson().extractingPath("$.data.items.length()").isEqualTo(3);
        result.assertThat().bodyJson().extractingPath("$.data.items[1].ingredientName").isEqualTo("우유");
        result.assertThat().bodyJson().extractingPath("$.data.items[1].matchStatus").isEqualTo("MATCHED");
        result.assertThat().bodyJson().extractingPath("$.data.items[0].matchStatus").isEqualTo("UNMATCHED");

        Long scanId = readLong(result, "$.data.id");

        mvcTester
                .get()
                .uri("/api/ocr/scans/{id}", scanId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200);

        mvcTester
                .get()
                .uri("/api/ocr/scans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.length()")
                .isEqualTo(1);

        User otherUser = userRepository.save(
                User.builder().email("other-ocr@mieumon.com").password("x").nickname("타인").build());
        String otherToken = jwtTokenProvider.generateAccessToken(otherUser.getId(), "USER");
        mvcTester
                .get()
                .uri("/api/ocr/scans/{id}", scanId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    private void createIngredient(String name) {
        mvcTester
                .post()
                .uri("/api/ingredients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","type":"ALLERGEN"}
                        """.formatted(name))
                .exchange()
                .assertThat()
                .hasStatus(201);
    }

    private Long readLong(MvcTestResult result, String path) throws Exception {
        String content = result.getResponse().getContentAsString();
        Integer value = JsonPath.read(content, path);
        return value.longValue();
    }
}
