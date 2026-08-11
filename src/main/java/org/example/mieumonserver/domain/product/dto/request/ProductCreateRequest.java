package org.example.mieumonserver.domain.product.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record ProductCreateRequest(
        String barcode,
        @NotBlank String name,
        @NotBlank String manufacturer,
        String brand,
        String category,
        String imageUrl,
        @PositiveOrZero Integer recommendedAgeMonth) {}
