package org.example.mieumonserver.domain.product.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductIngredientRepository extends JpaRepository<ProductIngredient, Long> {

    List<ProductIngredient> findAllByProduct(Product product);

    boolean existsByProductAndIngredientId(Product product, Long ingredientId);

    Optional<ProductIngredient> findByIdAndProduct(Long id, Product product);

    /** 바로 DELETE를 실행한다 — 같은 트랜잭션에서 새 원재료를 넣기 전에 지워져 있어야 한다. */
    @Modifying
    @Query("DELETE FROM ProductIngredient pi WHERE pi.product.id = :productId")
    void deleteAllByProductId(@Param("productId") Long productId);
}
