package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.common.SliceResponse;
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
 * 다른 테스트가 남긴 제품과 섞이지 않게 검색어는 이 테스트에서만 쓰는 이름으로 둔다.
 */
@SpringBootTest
class ProductSearchCacheTest {

    private static final String KEYWORD = "검색캐시테스트";

    @Autowired
    private ProductService productService;

    @Autowired
    private FoodQrProductWriter foodQrProductWriter;

    @Autowired
    private CacheManager cacheManager;

    @MockitoSpyBean
    private ProductRepository productRepository;

    private final List<Long> productIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        cacheManager.getCache(CacheConfig.PRODUCT_SEARCH).clear();
    }

    @AfterEach
    void tearDown() {
        productRepository.deleteAllById(productIds);
    }

    @Test
    void 앞_페이지_검색은_두_번째_호출부터_DB를_읽지_않는다() {
        create(KEYWORD + " 쌀과자");

        SliceResponse<ProductSummaryResponse> first = search(0);
        SliceResponse<ProductSummaryResponse> second = search(0);

        assertThat(names(first)).containsExactly(KEYWORD + " 쌀과자");
        assertThat(second).isEqualTo(first);
        verify(productRepository, times(1)).search(eq(KEYWORD), isNull(), any());
    }

    @Test
    void 빈_문자열과_null_파라미터는_같은_캐시_항목을_쓴다() {
        create(KEYWORD + " 쌀과자");

        productService.list(KEYWORD, null, null, 0, 20);
        productService.list(KEYWORD, "", "", 0, 20);

        verify(productRepository, times(1)).search(eq(KEYWORD), isNull(), any());
    }

    @Test
    void 세_번째_페이지부터는_캐시하지_않는다() {
        create(KEYWORD + " 쌀과자");

        search(ProductSearchReader.CACHED_PAGES);
        search(ProductSearchReader.CACHED_PAGES);

        verify(productRepository, times(2)).search(eq(KEYWORD), isNull(), any());
    }

    @Test
    void 바코드_검색은_캐시하지_않는다() {
        Long id = create(KEYWORD + " 쌀과자");
        productService.update(
                id, new ProductUpdateRequest("8809999000021", KEYWORD + " 쌀과자", "미음", null, null, null, null));

        productService.list(null, "8809999000021", null, 0, 20);
        productService.list(null, "8809999000021", null, 0, 20);

        verify(productRepository, times(2)).findByBarcode("8809999000021");
    }

    @Test
    void 제품을_등록하거나_수정하면_검색_캐시가_비워진다() {
        create(KEYWORD + " 쌀과자");
        search(0);

        Long added = create(KEYWORD + " 떡뻥");
        // 순서는 보지 않는다 — CI의 PostgreSQL은 테스트에서 V17의 COLLATE "C"를 안 타서 H2와 한글 정렬이 다르다.
        assertThat(names(search(0))).containsExactlyInAnyOrder(KEYWORD + " 떡뻥", KEYWORD + " 쌀과자");

        productService.update(added, new ProductUpdateRequest(null, KEYWORD + " 퍼프", "미음", null, null, null, null));
        assertThat(names(search(0))).containsExactlyInAnyOrder(KEYWORD + " 쌀과자", KEYWORD + " 퍼프");
    }

    @Test
    void 푸드QR_저장도_검색_캐시를_비운다() {
        create(KEYWORD + " 쌀과자");
        search(0);

        Product saved = foodQrProductWriter.save(
                Product.builder()
                        .barcode("8809999000038")
                        .name(KEYWORD + " 소고기죽")
                        .manufacturer("미음")
                        .source(ProductSource.MFDS_API)
                        .externalId("search-cache-test-1")
                        .build(),
                List.of(),
                null);
        productIds.add(saved.getId());

        assertThat(names(search(0))).containsExactlyInAnyOrder(KEYWORD + " 소고기죽", KEYWORD + " 쌀과자");
    }

    private SliceResponse<ProductSummaryResponse> search(int page) {
        return productService.list(KEYWORD, null, null, page, 20);
    }

    private Long create(String name) {
        Long id = productService.create(new ProductCreateRequest(null, name, "미음", null, null, null, null)).id();
        productIds.add(id);
        return id;
    }

    private static List<String> names(SliceResponse<ProductSummaryResponse> response) {
        return response.items().stream().map(ProductSummaryResponse::name).toList();
    }
}
