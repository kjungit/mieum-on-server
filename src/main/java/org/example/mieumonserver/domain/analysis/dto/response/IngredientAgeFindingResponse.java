package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

public record IngredientAgeFindingResponse(
        Long ingredientId,
        String ingredientName,
        Integer minAgeMonth,
        Severity severity,
        List<EvidenceResponse> evidences) {}
