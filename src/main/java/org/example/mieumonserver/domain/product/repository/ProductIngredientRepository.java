package org.example.mieumonserver.domain.product.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductIngredientRepository extends JpaRepository<ProductIngredient, Long> {

    List<ProductIngredient> findAllByProduct(Product product);

    boolean existsByProductAndIngredientId(Product product, Long ingredientId);

    Optional<ProductIngredient> findByIdAndProduct(Long id, Product product);
}
