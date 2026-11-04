package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.ProductCategoryResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.config.CacheConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * 클래스 레벨 {@code @Transactional}을 달지 않는다 — 캐시 비우기는 커밋 뒤로 미뤄지므로(CacheConfig)
 * 테스트 트랜잭션이 롤백되면 비워지지 않는다. 만든 데이터는 {@link #tearDown()}에서 직접 지운다.
 */
@SpringBootTest
class ProductCategoryCacheTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private FoodQrProductWriter foodQrProductWriter;

    @Autowired
    private CacheManager cacheManager;

    @MockitoSpyBean
    private ProductRepository productRepository;

    // 다른 테스트가 남긴 제품이 있을 수 있어 전체를 지우지 않고, 만든 것만 지운다. 카테고리 이름도 겹치지 않게 둔다.
    private final List<Long> productIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        cacheManager.getCache(CacheConfig.PRODUCT_CATEGORIES).clear();
    }

    @AfterEach
    void tearDown() {
        productRepository.deleteAllById(productIds);
    }

    @Test
    void 카테고리_목록은_두_번째_호출부터_DB를_읽지_않는다() {
        create("쌀과자", "캐시테스트-간식");

        List<ProductCategoryResponse> first = productService.listCategories();
        List<ProductCategoryResponse> second = productService.listCategories();

        assertThat(categories(first)).contains("캐시테스트-간식");
        assertThat(second).isEqualTo(first);
        verify(productRepository, times(1)).findCategoryCounts();
    }

    @Test
    void 제품을_등록하거나_수정하면_캐시가_비워져_새_카테고리가_보인다() {
        create("쌀과자", "캐시테스트-간식");
        productService.listCategories();

        Long created = create("사과주스", "캐시테스트-음료");
        assertThat(categories(productService.listCategories())).contains("캐시테스트-간식", "캐시테스트-음료");

        productService.update(
                created, new ProductUpdateRequest(null, "사과주스", "미음", null, "캐시테스트-퓨레", null, null));
        assertThat(categories(productService.listCategories()))
                .contains("캐시테스트-퓨레")
                .doesNotContain("캐시테스트-음료");
    }

    @Test
    void 푸드QR_저장도_캐시를_비운다() {
        create("쌀과자", "캐시테스트-간식");
        productService.listCategories();

        Product saved = foodQrProductWriter.save(
                Product.builder()
                        .barcode("8809999000011")
                        .name("소고기죽")
                        .manufacturer("미음")
                        .category("캐시테스트-이유식")
                        .source(ProductSource.MFDS_API)
                        .externalId("cache-test-1")
                        .build(),
                List.of(),
                null);
        productIds.add(saved.getId());

        assertThat(categories(productService.listCategories())).contains("캐시테스트-간식", "캐시테스트-이유식");
    }

    private Long create(String name, String category) {
        Long id = productService.create(new ProductCreateRequest(null, name, "미음", null, category, null, null)).id();
        productIds.add(id);
        return id;
    }

    private static List<String> categories(List<ProductCategoryResponse> responses) {
        return responses.stream().map(ProductCategoryResponse::category).toList();
    }
}
