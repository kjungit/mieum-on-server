package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;

public record AnalysisResponse(
        String productName,
        String childName,
        Severity overallGrade,
        boolean needsReview,
        AgeAnalysisResponse age,
        List<AllergyFindingResponse> allergyWarnings,
        List<AllergyFindingResponse> allergyNeedsReview,
        List<CautionFindingResponse> cautionFindings,
        List<ParentCautionFindingResponse> parentCautionFindings,
        List<NutritionFindingResponse> nutritionFindings,
        NutritionResponse nutrition,
        String disclaimer) {}
