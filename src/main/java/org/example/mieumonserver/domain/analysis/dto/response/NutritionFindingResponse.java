package org.example.mieumonserver.domain.analysis.dto.response;

import java.math.BigDecimal;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;

/**
 * 영양 임계치를 넘은 항목. 측정값과 임계치를 함께 돌려줘서 "얼마나 넘었는지"를 프론트가 그대로
 * 보여줄 수 있게 한다 — 기획서의 "기준을 함께 제공한다"(기능정의서 v2 §6.4) 원칙.
 */
public record NutritionFindingResponse(
        Nutrient nutrient,
        ThresholdBasis basis,
        BigDecimal measuredValue,
        BigDecimal thresholdValue,
        Severity severity,
        String description,
        String sourceOrg,
        String sourceTitle,
        String sourceUrl) {}
