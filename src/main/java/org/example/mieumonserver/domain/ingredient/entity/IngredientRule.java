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
 * 분석 규칙(연령별 기준, 나트륨/당류 임계치 등). 하드코딩하지 않고 DB로 관리해 운영자가 값을
 * 수정할 수 있게 한다 — 기획서 v1 §11.1 이슈#3. 임계치의 실제 출처(식약처 고시 등)는 아직
 * 확보 전이므로 시드 데이터에 근거 없는 값을 그대로 배포하지 않는다 — §11.3 참고.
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
