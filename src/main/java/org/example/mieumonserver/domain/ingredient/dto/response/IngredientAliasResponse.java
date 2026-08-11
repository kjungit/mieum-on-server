package org.example.mieumonserver.domain.ingredient.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;

public record IngredientAliasResponse(Long id, String aliasName) {

    public static IngredientAliasResponse from(IngredientAlias alias) {
        return new IngredientAliasResponse(alias.getId(), alias.getAliasName());
    }
}
