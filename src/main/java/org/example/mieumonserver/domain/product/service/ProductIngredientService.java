package org.example.mieumonserver.domain.product.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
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
    private final IngredientRepository ingredientRepository;

    public ProductIngredientService(
            ProductService productService,
            ProductIngredientRepository productIngredientRepository,
            IngredientRepository ingredientRepository) {
        this.productService = productService;
        this.productIngredientRepository = productIngredientRepository;
        this.ingredientRepository = ingredientRepository;
    }

    @Transactional
    public ProductIngredientResponse add(Long productId, ProductIngredientAddRequest request) {
        Product product = productService.getProduct(productId);
        Ingredient ingredient = ingredientRepository
                .findById(request.ingredientId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "성분을 찾을 수 없습니다."));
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
                saved.getId(), ingredient.getId(), ingredient.getName(), saved.getDisplayOrder());
    }

    public List<ProductIngredientResponse> list(Long productId) {
        Product product = productService.getProduct(productId);
        List<ProductIngredient> productIngredients = productIngredientRepository.findAllByProduct(product);

        List<Long> ingredientIds =
                productIngredients.stream().map(ProductIngredient::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientRepository.findAllById(ingredientIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));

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
