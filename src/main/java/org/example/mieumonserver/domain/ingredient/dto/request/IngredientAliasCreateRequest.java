package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotBlank;

public record IngredientAliasCreateRequest(@NotBlank String aliasName) {}
