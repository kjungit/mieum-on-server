package org.example.mieumonserver.domain.activity.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.activity.dto.response.FavoriteResponse;
import org.example.mieumonserver.domain.activity.entity.Favorite;
import org.example.mieumonserver.domain.activity.repository.FavoriteRepository;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.common.SliceResponse;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final ProductService productService;

    public FavoriteService(FavoriteRepository favoriteRepository, ProductService productService) {
        this.favoriteRepository = favoriteRepository;
        this.productService = productService;
    }

    @Transactional
    public FavoriteResponse add(Long userId, Long productId) {
        ProductSummaryResponse product = getProductSummary(productId);
        if (favoriteRepository.existsByUserIdAndProductId(userId, productId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 즐겨찾기에 등록된 제품입니다.");
        }
        Favorite favorite = favoriteRepository.save(
                Favorite.builder().userId(userId).productId(productId).build());
        return new FavoriteResponse(favorite.getId(), product, favorite.getCreatedAt());
    }

    @Transactional
    public void remove(Long userId, Long productId) {
        Favorite favorite = favoriteRepository
                .findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "즐겨찾기를 찾을 수 없습니다."));
        favoriteRepository.delete(favorite);
    }

    public SliceResponse<FavoriteResponse> list(Long userId, int page, int size) {
        Slice<Favorite> favorites = favoriteRepository.findByUserId(
                userId, SliceResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        Map<Long, ProductSummaryResponse> productsById =
                productService.getSummaries(favorites.stream().map(Favorite::getProductId).toList()).stream()
                        .collect(Collectors.toMap(ProductSummaryResponse::id, product -> product));
        return SliceResponse.from(
                favorites,
                favorite -> new FavoriteResponse(
                        favorite.getId(), productsById.get(favorite.getProductId()), favorite.getCreatedAt()));
    }

    /**
     * 즐겨찾기한 제품 ID 전체. 화면이 "이 제품을 즐겨찾기했는지"를 표시할 때 쓴다 — 목록 API는 페이지로 나뉘어
     * 첫 페이지 밖의 제품을 알 수 없다. ID만이라 즐겨찾기가 많아도 가볍다.
     */
    public List<Long> listProductIds(Long userId) {
        return favoriteRepository.findProductIdsByUserId(userId);
    }

    private ProductSummaryResponse getProductSummary(Long productId) {
        return productService.getSummaries(List.of(productId)).stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "제품을 찾을 수 없습니다."));
    }
}
