package org.example.mieumonserver.domain.ingredient.repository;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

    boolean existsByName(String name);

    List<Ingredient> findAllByNameContainingIgnoreCase(String name);
}
