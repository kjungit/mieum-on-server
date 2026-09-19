package org.example.mieumonserver.domain.product.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.product.entity.Product;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByBarcode(String barcode);

    Optional<Product> findByBarcode(String barcode);

    List<Product> findByCategoryAndIdNot(String category, Long id, Pageable pageable);

    /**
     * keyword와 category 둘 다 선택이다. null이면 그 조건을 걸지 않으므로 keyword만 넘기면
     * 기존 검색과 동일하게 동작한다.
     */
    @Query("SELECT p FROM Product p WHERE "
            + "(:keyword IS NULL OR "
            + "  LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
            + "  LOWER(p.manufacturer) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
            + "  LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "AND (:category IS NULL OR p.category = :category)")
    List<Product> search(@Param("keyword") String keyword, @Param("category") String category);

    /**
     * 카테고리가 비어 있는 제품은 목록에 넣지 않는다 — 푸드QR로 임포트한 제품은 카테고리가
     * 없을 수 있는데, 이름 없는 카테고리를 화면에 노출할 이유가 없다.
     */
    @Query("SELECT p.category AS category, COUNT(p) AS productCount FROM Product p "
            + "WHERE p.category IS NOT NULL AND p.category <> '' "
            + "GROUP BY p.category ORDER BY p.category")
    List<ProductCategoryCount> findCategoryCounts();
}
