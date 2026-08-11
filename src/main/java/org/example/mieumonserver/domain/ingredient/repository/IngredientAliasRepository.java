package org.example.mieumonserver.domain.ingredient.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientAliasRepository extends JpaRepository<IngredientAlias, Long> {

    List<IngredientAlias> findAllByIngredient(Ingredient ingredient);

    boolean existsByAliasName(String aliasName);

    Optional<IngredientAlias> findByIdAndIngredient(Long id, Ingredient ingredient);
}
