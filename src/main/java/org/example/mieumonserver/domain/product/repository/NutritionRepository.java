package org.example.mieumonserver.domain.product.repository;

import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NutritionRepository extends JpaRepository<Nutrition, Long> {

    /**
     * 바로 DELETE를 실행한다. 파생 삭제({@code deleteById})는 flush 때 INSERT보다 늦게 나가서, 같은
     * 트랜잭션에서 같은 {@code product_id}(PK)로 새 영양정보를 넣으면 PK 충돌이 난다.
     */
    @Modifying
    @Query("DELETE FROM Nutrition n WHERE n.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
