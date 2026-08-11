package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

public record IngredientRuleUpdateRequest(
        @PositiveOrZero Integer minAgeMonth, String thresholdValue, @NotNull Severity severity, String description) {}
