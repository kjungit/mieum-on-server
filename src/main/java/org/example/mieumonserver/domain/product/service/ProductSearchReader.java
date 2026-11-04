package org.example.mieumonserver.domain.product.service;

import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.common.SliceResponse;
import org.example.mieumonserver.global.config.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 키워드·카테고리 검색 한 페이지를 읽는다. 앞 {@value #CACHED_PAGES}페이지만
 * {@link CacheConfig#PRODUCT_SEARCH}에 캐시한다 — 사용자는 거의 첫 페이지에서 제품을 고르고, 뒤 페이지까지
 * 담으면 "검색어 × 카테고리 × 페이지" 조합만큼 메모리를 쓰는데 대부분 한 번 보고 끝나는 항목이다.
 *
 * <p>{@code ProductService}와 빈을 나눈 이유: 같은 클래스 안에서 부르면 프록시를 거치지 않아 {@code @Cacheable}이
 * 걸리지 않는다. 바코드 검색은 여기로 오지 않는다 — 제품 하나를 특정하는 조회라 캐시할 이유가 없고,
 * 없으면 푸드QR 임포트가 이어진다.
 *
 * <p>정합성: 제품을 쓰는 모든 경로({@code ProductService.create}/{@code update},
 * {@code FoodQrProductWriter.save}/{@code refresh})가 커밋 뒤 이 캐시 전체를 비운다. 어떤 검색어에 걸릴지
 * 알 수 없어 항목 단위로는 못 비운다. 페이지들이 함께 비워지므로 0페이지는 옛 값, 1페이지는 새 값이 되는
 * 일도 없다. 응답({@code SliceResponse}·{@code ProductSummaryResponse})은 불변 레코드라 캐시에서 꺼내
 * 그대로 돌려줘도 안전하다.
 */
@Component
public class ProductSearchReader {

    /** 0부터 이 값 앞까지의 페이지만 캐시한다. */
    public static final int CACHED_PAGES = 3;

    private final ProductRepository productRepository;

    public ProductSearchReader(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * {@code keyword}/{@code category}는 빈 값이면 null로 맞춰서 넘긴다 — 캐시 키에 "" 와 null이 따로 잡히지
     * 않게 한다. {@code size}도 상한으로 줄인 값을 넘긴다.
     */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.PRODUCT_SEARCH, condition = "#page < " + CACHED_PAGES)
    public SliceResponse<ProductSummaryResponse> search(String keyword, String category, int page, int size) {
        // 정렬 기준이 없으면 페이지를 넘길 때 같은 제품이 두 번 나오거나 빠질 수 있다.
        Pageable pageable = SliceResponse.pageable(page, size, Sort.by("name", "id"));
        return SliceResponse.from(productRepository.search(keyword, category, pageable), ProductSummaryResponse::from);
    }
}
