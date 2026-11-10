package org.example.mieumonserver.domain.product.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.product.entity.Product;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByBarcode(String barcode);

    /** 바코드 있는 제품은 바코드로 식별하므로, (name, manufacturer) 중복은 바코드 없는 제품끼리만 본다. */
    boolean existsByNameAndManufacturerAndBarcodeIsNull(String name, String manufacturer);

    boolean existsByNameAndManufacturerAndBarcodeIsNullAndIdNot(String name, String manufacturer, Long id);

    Optional<Product> findByBarcode(String barcode);

    List<Product> findAllByBarcodeIn(Collection<String> barcodes);

    List<Product> findByCategoryAndIdNot(String category, Long id, Pageable pageable);

    /**
     * keyword와 category 둘 다 선택이다. null이면 그 조건을 걸지 않으므로 keyword만 넘기면
     * 기존 검색과 동일하게 동작한다. category도 keyword처럼 대소문자를 가리지 않는다 —
     * 같은 요청 안에서 한쪽만 대소문자를 가리면 사용자가 이해하기 어렵다.
     *
     * <p>파라미터를 {@code CAST(... AS String)}으로 감싼다. null을 넘기면 PostgreSQL이 타입을 bytea로 추론해
     * {@code lower(bytea) does not exist}로 실패한다(키워드만 넣고 카테고리를 비운 평범한 검색이 그랬다).
     * H2는 이 경우를 문제 삼지 않아 PostgreSQL에서만 드러난다.
     */
    @Query("SELECT p FROM Product p WHERE "
            + "(CAST(:keyword AS String) IS NULL OR "
            + "  LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS String), '%')) OR "
            + "  LOWER(p.manufacturer) LIKE LOWER(CONCAT('%', CAST(:keyword AS String), '%')) OR "
            + "  LOWER(p.brand) LIKE LOWER(CONCAT('%', CAST(:keyword AS String), '%'))) "
            + "AND (CAST(:category AS String) IS NULL OR LOWER(p.category) = LOWER(CAST(:category AS String)))")
    Slice<Product> search(
            @Param("keyword") String keyword, @Param("category") String category, Pageable pageable);

    /**
     * 카테고리가 비어 있는 제품은 목록에 넣지 않는다 — 푸드QR로 임포트한 제품은 카테고리가
     * 없을 수 있는데, 이름 없는 카테고리를 화면에 노출할 이유가 없다. 공백만 있는 값도 "비어
     * 있음"으로 본다 — {@code ProductService.blankToNull}이 공백을 "필터 없음"으로 보는 것과
     * 기준을 맞춰야, 공백 카테고리가 목록엔 나오는데 그 값으로는 걸러지지 않는 모순이 안 생긴다.
     */
    @Query("SELECT p.category AS category, COUNT(p) AS productCount FROM Product p "
            + "WHERE p.category IS NOT NULL AND TRIM(p.category) <> '' "
            + "GROUP BY p.category ORDER BY p.category")
    List<ProductCategoryCount> findCategoryCounts();
}
