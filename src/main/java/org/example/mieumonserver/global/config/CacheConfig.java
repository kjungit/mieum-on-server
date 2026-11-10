package org.example.mieumonserver.global.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 인메모리(Caffeine) 캐시. 값이 거의 바뀌지 않는데 호출마다 무거운 쿼리를 도는 곳에만 쓴다.
 *
 * <p>캐시 대상은 상수로 하나씩 등록한다. 즐겨찾기·최근 본 제품처럼 사용자 행동 직후 바로 반영돼야 하는
 * 목록은 캐시하지 않는다 — 삭제했는데 남아 보이는 버그가 성능 이득보다 크다.
 *
 * <p><b>다중 인스턴스 주의</b>: 인스턴스 안에서만 공유된다. 서버를 2대 이상 띄우면 한 대에서 비운 캐시가
 * 다른 대에는 남으므로 TTL이 지날 때까지 어긋난다. 그때는 Redis 같은 공유 캐시로 바꾼다.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * {@code GET /api/products/categories}. 제품이 추가·수정될 때 비우고({@code ProductService},
     * {@code FoodQrProductWriter}), 비우는 쪽을 놓쳐도 TTL 안에 따라잡도록 만료를 둔다.
     */
    public static final String PRODUCT_CATEGORIES = "productCategories";

    static final Duration PRODUCT_CATEGORIES_TTL = Duration.ofMinutes(10);

    /**
     * {@code GET /api/products?keyword=…&category=…}의 앞 몇 페이지({@code ProductSearchReader.CACHED_PAGES}).
     * 키는 (keyword, category, page, size). 비우는 쪽은 카테고리와 같고 — 어떤 검색어에 걸릴지 알 수 없어
     * 전체를 비운다 — TTL은 안전망이다. 항목 수 상한은 검색어·카테고리 조합이 늘어도 메모리가 한정되게 둔다.
     */
    public static final String PRODUCT_SEARCH = "productSearch";

    static final Duration PRODUCT_SEARCH_TTL = Duration.ofMinutes(5);
    static final long PRODUCT_SEARCH_MAX_ENTRIES = 2_000;

    /**
     * 트랜잭션 안에서 비우면 커밋 뒤로 미룬다({@link TransactionAwareCacheManagerProxy}). 미루지 않으면
     * 비운 직후·커밋 전에 들어온 조회가 옛 값을 다시 채운다.
     */
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.registerCustomCache(
                PRODUCT_CATEGORIES,
                Caffeine.newBuilder().expireAfterWrite(PRODUCT_CATEGORIES_TTL).maximumSize(1).build());
        manager.registerCustomCache(
                PRODUCT_SEARCH,
                Caffeine.newBuilder()
                        .expireAfterWrite(PRODUCT_SEARCH_TTL)
                        .maximumSize(PRODUCT_SEARCH_MAX_ENTRIES)
                        .build());
        return new TransactionAwareCacheManagerProxy(manager);
    }
}
