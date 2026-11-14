package org.example.mieumonserver.domain.product.service;

import java.util.List;
import java.util.Map;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.product.dto.request.ProductIngredientAddRequest;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductIngredientService {

    private final ProductService productService;
    private final ProductIngredientRepository productIngredientRepository;
    private final IngredientService ingredientService;

    public ProductIngredientService(
            ProductService productService,
            ProductIngredientRepository productIngredientRepository,
            IngredientService ingredientService) {
        this.productService = productService;
        this.productIngredientRepository = productIngredientRepository;
        this.ingredientService = ingredientService;
    }

    @Transactional
    public ProductIngredientResponse add(Long productId, ProductIngredientAddRequest request) {
        Product product = productService.getProduct(productId);
        IngredientSummaryResponse ingredient = ingredientService.getSummary(request.ingredientId());
        if (productIngredientRepository.existsByProductAndIngredientId(product, request.ingredientId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 연결된 성분입니다.");
        }
        ProductIngredient productIngredient = ProductIngredient.builder()
                .product(product)
                .ingredientId(request.ingredientId())
                .displayOrder(request.displayOrder())
                .build();
        ProductIngredient saved = productIngredientRepository.save(productIngredient);
        return new ProductIngredientResponse(
                saved.getId(), ingredient.id(), ingredient.name(), saved.getDisplayOrder());
    }

    public List<ProductIngredientResponse> list(Long productId) {
        Product product = productService.getProduct(productId);
        List<ProductIngredient> productIngredients = productIngredientRepository.findAllByProduct(product);

        List<Long> ingredientIds =
                productIngredients.stream().map(ProductIngredient::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientService.getNamesByIds(ingredientIds);

        return productIngredients.stream()
                .map(pi -> new ProductIngredientResponse(
                        pi.getId(), pi.getIngredientId(), ingredientNames.get(pi.getIngredientId()), pi.getDisplayOrder()))
                .toList();
    }

    @Transactional
    public void remove(Long productId, Long productIngredientId) {
        Product product = productService.getProduct(productId);
        ProductIngredient productIngredient = productIngredientRepository
                .findByIdAndProduct(productIngredientId, product)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "연결된 성분을 찾을 수 없습니다."));
        productIngredientRepository.delete(productIngredient);
    }
}
