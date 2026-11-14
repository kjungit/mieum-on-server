package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;

public record AgeAnalysisResponse(
        int childAgeMonths,
        Integer manufacturerRecommendedAgeMonth,
        boolean manufacturerWarning,
        List<IngredientAgeFindingResponse> ingredientFindings) {}
