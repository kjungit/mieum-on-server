package org.example.mieumonserver.domain.ingredient.dto.response;

import java.math.BigDecimal;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;

public record NutritionThresholdResponse(
        Long id,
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

    public static NutritionThresholdResponse from(NutritionThreshold threshold) {
        return new NutritionThresholdResponse(
                threshold.getId(),
                threshold.getNutrient(),
                threshold.getBasis(),
                threshold.getMinAgeMonth(),
                threshold.getMaxAgeMonth(),
                threshold.getThresholdValue(),
                threshold.getSeverity(),
                threshold.getSourceOrg(),
                threshold.getSourceTitle(),
                threshold.getSourceUrl(),
                threshold.getDescription());
    }
}
