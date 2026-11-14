package org.example.mieumonserver.domain.product.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ProductIngredientAddRequest(@NotNull Long ingredientId, @NotNull @PositiveOrZero Integer displayOrder) {}
