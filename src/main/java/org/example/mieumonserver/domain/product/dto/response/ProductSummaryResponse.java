package org.example.mieumonserver.domain.product.dto.response;

import org.example.mieumonserver.domain.product.entity.Product;

public record ProductSummaryResponse(
        Long id,
        String barcode,
        String name,
        String manufacturer,
        String brand,
        String category,
        String imageUrl,
        Integer recommendedAgeMonth) {

    public static ProductSummaryResponse from(Product product) {
        return new ProductSummaryResponse(
                product.getId(),
                product.getBarcode(),
                product.getName(),
                product.getManufacturer(),
                product.getBrand(),
                product.getCategory(),
                product.getImageUrl(),
                product.getRecommendedAgeMonth());
    }
}
