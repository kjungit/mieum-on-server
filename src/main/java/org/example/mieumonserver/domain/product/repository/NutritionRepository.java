package org.example.mieumonserver.domain.product.repository;

import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NutritionRepository extends JpaRepository<Nutrition, Long> {}
