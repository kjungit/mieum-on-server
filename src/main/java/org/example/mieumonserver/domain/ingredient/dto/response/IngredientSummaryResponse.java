package org.example.mieumonserver.domain.ingredient.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;

public record IngredientSummaryResponse(Long id, String name, IngredientType type) {

    public static IngredientSummaryResponse from(Ingredient ingredient) {
        return new IngredientSummaryResponse(ingredient.getId(), ingredient.getName(), ingredient.getType());
    }
}
