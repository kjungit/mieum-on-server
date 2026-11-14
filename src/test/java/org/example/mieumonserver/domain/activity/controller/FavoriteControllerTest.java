package org.example.mieumonserver.domain.activity.controller;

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
class FavoriteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String accessToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user = userRepository.save(
                User.builder().email("favorite-tester@mieumon.com").password("x").nickname("테스터").build());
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
    void 토큰_없이_즐겨찾기_목록을_조회하면_401이다() {
        mvcTester.get().uri("/api/favorites").exchange().assertThat().hasStatus(401);
    }

    @Test
    void 존재하지_않는_제품을_즐겨찾기에_추가하면_404다() {
        mvcTester
                .post()
                .uri("/api/favorites/{productId}", 99999)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(404);
    }

    @Test
    void 즐겨찾기_추가_목록_삭제_전체_흐름이_동작한다() throws Exception {
        Long productId = createProduct();

        var addResult = mvcTester
                .post()
                .uri("/api/favorites/{productId}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange();
        addResult.assertThat().hasStatus(201);

        mvcTester
                .post()
                .uri("/api/favorites/{productId}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(409);

        mvcTester
                .get()
                .uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.items.length()")
                .isEqualTo(1);

        mvcTester
                .get()
                .uri("/api/favorites/product-ids")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data[0]")
                .isEqualTo(productId.intValue());

        mvcTester
                .delete()
                .uri("/api/favorites/{productId}", productId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(204);

        mvcTester
                .get()
                .uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.items.length()")
                .isEqualTo(0);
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
