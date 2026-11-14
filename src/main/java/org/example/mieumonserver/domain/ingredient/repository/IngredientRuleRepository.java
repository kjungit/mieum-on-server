package org.example.mieumonserver.domain.ingredient.repository;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientRuleRepository extends JpaRepository<IngredientRule, Long> {

    List<IngredientRule> findAllByIngredient(Ingredient ingredient);

    List<IngredientRule> findAllByIngredient_IdIn(List<Long> ingredientIds);
}
