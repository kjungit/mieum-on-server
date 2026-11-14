package org.example.mieumonserver.domain.ingredient.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

public record IngredientRuleResponse(
        Long id,
        Long ingredientId,
        RuleType ruleType,
        Integer minAgeMonth,
        String thresholdValue,
        Severity severity,
        String description) {

    public static IngredientRuleResponse from(IngredientRule rule) {
        return new IngredientRuleResponse(
                rule.getId(),
                rule.getIngredient().getId(),
                rule.getRuleType(),
                rule.getMinAgeMonth(),
                rule.getThresholdValue(),
                rule.getSeverity(),
                rule.getDescription());
    }
}
