package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;

public record IngredientUpdateRequest(@NotBlank String name, @NotNull IngredientType type, String description) {}
