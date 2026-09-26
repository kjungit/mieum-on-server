package org.example.mieumonserver.domain.ingredient.repository;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NutritionThresholdRepository extends JpaRepository<NutritionThreshold, Long> {

    /**
     * 적용 구간은 [minAgeMonth, maxAgeMonth) 반개구간이다. 경계에서 두 구간이 겹쳐 같은 영양소가
     * 두 번 잡히지 않도록 상한은 미포함으로 본다.
     */
    @Query(
            """
            select t from NutritionThreshold t
            where t.minAgeMonth <= :ageMonths
              and (t.maxAgeMonth is null or t.maxAgeMonth > :ageMonths)
            """)
    List<NutritionThreshold> findApplicable(@Param("ageMonths") int ageMonths);

    List<NutritionThreshold> findAllByOrderByMinAgeMonthAscNutrientAscBasisAsc();
}
