package org.example.mieumonserver.domain.ocr.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 클래스 레벨 {@code @Transactional}을 달지 않는다 — 스캔 생성은 OCR·업로드 동안 커넥션을 잡지 않도록
 * 트랜잭션 없이(NOT_SUPPORTED) 돌아서, 테스트 트랜잭션 안에서 만든 커밋되지 않은 성분 픽스처를 볼 수
 * 없다. 대신 만든 데이터를 {@link #tearDown()}에서 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RawIngredientScanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private IngredientRepository ingredientRepository;

    @Autowired
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Autowired
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private OcrClient ocrClient;

    @MockitoBean
    private ImageStorage imageStorage;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String adminToken;
    private final List<Long> userIds = new ArrayList<>();
    private final List<String> ingredientNames = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("ocr-tester@mieumon.com").password("x").nickname("테스터").build());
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
            for (Long userId : userIds) {
                List<RawIngredientScan> scans = rawIngredientScanRepository.findAllByUserId(userId);
                if (!scans.isEmpty()) {
                    rawIngredientScanItemRepository.deleteAllByRawIngredientScanIn(scans);
                    rawIngredientScanRepository.deleteAllByUserId(userId);
                }
            }
            ingredientRepository.findAll().stream()
                    .filter(ingredient -> ingredientNames.contains(ingredient.getName()))
                    .forEach(ingredientRepository::delete);
            userRepository.deleteAllById(userIds);
        });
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

        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1});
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
                .extractingPath("$.data.items.length()")
                .isEqualTo(1);

        User otherUser = userRepository.save(
                User.builder().email("other-ocr@mieumon.com").password("x").nickname("타인").build());
        userIds.add(otherUser.getId());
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
        ingredientNames.add(name);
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
