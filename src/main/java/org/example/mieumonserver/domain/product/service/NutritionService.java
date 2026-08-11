package org.example.mieumonserver.domain.product.service;

import org.example.mieumonserver.domain.product.dto.request.NutritionUpsertRequest;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NutritionService {

    private final ProductService productService;
    private final NutritionRepository nutritionRepository;

    public NutritionService(ProductService productService, NutritionRepository nutritionRepository) {
        this.productService = productService;
        this.nutritionRepository = nutritionRepository;
    }

    @Transactional
    public NutritionResponse upsert(Long productId, NutritionUpsertRequest request) {
        Product product = productService.getProduct(productId);

        Nutrition nutrition = nutritionRepository
                .findById(productId)
                .map(existing -> {
                    existing.updateValues(
                            request.basis(),
                            request.calories(),
                            request.carbohydrate(),
                            request.sugar(),
                            request.protein(),
                            request.fat(),
                            request.sodium());
                    return existing;
                })
                .orElseGet(() -> nutritionRepository.save(Nutrition.builder()
                        .product(product)
                        .basis(request.basis())
                        .calories(request.calories())
                        .carbohydrate(request.carbohydrate())
                        .sugar(request.sugar())
                        .protein(request.protein())
                        .fat(request.fat())
                        .sodium(request.sodium())
                        .build()));

        return NutritionResponse.from(nutrition);
    }
}
