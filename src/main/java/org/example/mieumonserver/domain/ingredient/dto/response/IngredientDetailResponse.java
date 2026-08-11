package org.example.mieumonserver.domain.ingredient.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;

public record IngredientDetailResponse(
        Long id, String name, IngredientType type, String description, List<IngredientAliasResponse> aliases) {

    public static IngredientDetailResponse from(Ingredient ingredient, List<IngredientAliasResponse> aliases) {
        return new IngredientDetailResponse(
                ingredient.getId(), ingredient.getName(), ingredient.getType(), ingredient.getDescription(), aliases);
    }
}
