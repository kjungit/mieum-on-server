package org.example.mieumonserver.domain.ingredient.repository;

import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {}
