package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

public record IngredientRuleCreateRequest(
        @NotNull RuleType ruleType,
        @PositiveOrZero Integer minAgeMonth,
        String thresholdValue,
        @NotNull Severity severity,
        String description) {}
