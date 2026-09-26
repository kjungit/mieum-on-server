package org.example.mieumonserver.domain.ingredient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 영양(나트륨/당류) 임계치. {@link IngredientRule}과 달리 특정 성분에 매달리지 않는다 — 판정
 * 근거가 원재료 목록이 아니라 제품의 영양성분 수치이기 때문이다.
 *
 * <p>출처(sourceOrg/sourceTitle)를 NOT NULL로 둔 이유: 근거를 함께 보여줄 수 없는 임계치는
 * 애초에 넣지 않는다는 방침을 스키마로 강제한다 (domain/ingredient/CLAUDE.md).
 */
@Entity
@Table(name = "nutrition_thresholds")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NutritionThreshold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "nutrient", nullable = false, length = 20)
    private Nutrient nutrient;

    @Enumerated(EnumType.STRING)
    @Column(name = "basis", nullable = false, length = 20)
    private ThresholdBasis basis;

    @Column(name = "min_age_month", nullable = false)
    private Integer minAgeMonth;

    /** null이면 상한이 없다. 적용 구간은 [minAgeMonth, maxAgeMonth) 반개구간이다. */
    @Column(name = "max_age_month")
    private Integer maxAgeMonth;

    @Column(name = "threshold_value", nullable = false, precision = 8, scale = 2)
    private BigDecimal thresholdValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 10)
    private Severity severity;

    @Column(name = "source_org", nullable = false)
    private String sourceOrg;

    @Column(name = "source_title", nullable = false)
    private String sourceTitle;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Builder
    private NutritionThreshold(
            Nutrient nutrient,
            ThresholdBasis basis,
            Integer minAgeMonth,
            Integer maxAgeMonth,
            BigDecimal thresholdValue,
            Severity severity,
            String sourceOrg,
            String sourceTitle,
            String sourceUrl,
            String description) {
        this.nutrient = nutrient;
        this.basis = basis;
        this.minAgeMonth = minAgeMonth;
        this.maxAgeMonth = maxAgeMonth;
        this.thresholdValue = thresholdValue;
        this.severity = severity;
        this.sourceOrg = sourceOrg;
        this.sourceTitle = sourceTitle;
        this.sourceUrl = sourceUrl;
        this.description = description;
    }

    public boolean appliesTo(int ageMonths) {
        return ageMonths >= minAgeMonth && (maxAgeMonth == null || ageMonths < maxAgeMonth);
    }

    /** 운영자가 고치는 값은 임계치·등급·설명뿐이다. 영양소/분모/연령 구간은 규칙의 정체성이라 바꾸지 않는다. */
    public void updateThreshold(BigDecimal thresholdValue, Severity severity, String description) {
        this.thresholdValue = thresholdValue;
        this.severity = severity;
        this.description = description;
    }
}
