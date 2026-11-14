package org.example.mieumonserver.domain.product.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;

public record NutritionUpsertRequest(
        @NotNull NutritionBasis basis,
        @PositiveOrZero Integer calories,
        @PositiveOrZero BigDecimal carbohydrate,
        @PositiveOrZero BigDecimal sugar,
        @PositiveOrZero BigDecimal protein,
        @PositiveOrZero BigDecimal fat,
        @PositiveOrZero BigDecimal sodium) {}
