package org.example.mieumonserver.domain.activity.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.activity.dto.response.RecentViewResponse;
import org.example.mieumonserver.domain.activity.entity.RecentView;
import org.example.mieumonserver.domain.activity.repository.RecentViewRepository;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RecentViewService {

    private final RecentViewRepository recentViewRepository;
    private final ProductService productService;

    public RecentViewService(RecentViewRepository recentViewRepository, ProductService productService) {
        this.recentViewRepository = recentViewRepository;
        this.productService = productService;
    }

    @Transactional
    public RecentViewResponse upsert(Long userId, Long productId) {
        ProductSummaryResponse product = getProductSummary(productId);
        RecentView recentView = recentViewRepository
                .findByUserIdAndProductId(userId, productId)
                .map(existing -> {
                    existing.refreshViewedAt();
                    return existing;
                })
                .orElseGet(() -> recentViewRepository.save(
                        RecentView.builder().userId(userId).productId(productId).build()));
        return new RecentViewResponse(recentView.getId(), product, recentView.getViewedAt());
    }

    public List<RecentViewResponse> list(Long userId) {
        List<RecentView> recentViews = recentViewRepository.findTop20ByUserIdOrderByViewedAtDesc(userId);
        Map<Long, ProductSummaryResponse> productsById = productService
                .getSummaries(recentViews.stream().map(RecentView::getProductId).toList())
                .stream()
                .collect(Collectors.toMap(ProductSummaryResponse::id, product -> product));
        return recentViews.stream()
                .map(recentView -> new RecentViewResponse(
                        recentView.getId(), productsById.get(recentView.getProductId()), recentView.getViewedAt()))
                .toList();
    }

    private ProductSummaryResponse getProductSummary(Long productId) {
        return productService.getSummaries(List.of(productId)).stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "제품을 찾을 수 없습니다."));
    }
}
