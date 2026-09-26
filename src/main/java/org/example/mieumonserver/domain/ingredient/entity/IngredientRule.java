package org.example.mieumonserver.domain.ingredient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 성분 단위 분석 규칙(알레르기, 연령 기준, 주의 성분). 하드코딩하지 않고 DB로 관리해 운영자가
 * 값을 수정할 수 있게 한다 — 기획서 v1 §11.1 이슈#3.
 *
 * <p>나트륨/당류의 수치 임계치는 여기 두지 않는다. 그 판정은 원재료 목록이 아니라 제품의
 * 영양성분 수치로 내리는 것이라 걸어둘 {@code ingredient}가 없어서, {@link NutritionThreshold}를
 * 따로 쓴다. 이 엔티티의 {@code thresholdValue}는 수치 비교용이 아니라 설명용 문자열이다.
 */
@Entity
@Table(name = "ingredient_rules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IngredientRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 20)
    private RuleType ruleType;

    @Column(name = "min_age_month")
    private Integer minAgeMonth;

    @Column(name = "threshold_value")
    private String thresholdValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 10)
    private Severity severity;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Builder
    private IngredientRule(
            Ingredient ingredient,
            RuleType ruleType,
            Integer minAgeMonth,
            String thresholdValue,
            Severity severity,
            String description) {
        this.ingredient = ingredient;
        this.ruleType = ruleType;
        this.minAgeMonth = minAgeMonth;
        this.thresholdValue = thresholdValue;
        this.severity = severity;
        this.description = description;
    }

    public void updateRule(Integer minAgeMonth, String thresholdValue, Severity severity, String description) {
        this.minAgeMonth = minAgeMonth;
        this.thresholdValue = thresholdValue;
        this.severity = severity;
        this.description = description;
    }
}
