package org.example.mieumonserver.domain.product.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;

public record ProductDetailResponse(
        Long id,
        String barcode,
        String name,
        String manufacturer,
        String brand,
        String category,
        String imageUrl,
        Integer recommendedAgeMonth,
        ProductSource source,
        List<ProductIngredientResponse> ingredients,
        NutritionResponse nutrition) {

    public static ProductDetailResponse from(
            Product product, List<ProductIngredientResponse> ingredients, NutritionResponse nutrition) {
        return new ProductDetailResponse(
                product.getId(),
                product.getBarcode(),
                product.getName(),
                product.getManufacturer(),
                product.getBrand(),
                product.getCategory(),
                product.getImageUrl(),
                product.getRecommendedAgeMonth(),
                product.getSource(),
                ingredients,
                nutrition);
    }
}
