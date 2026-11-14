package org.example.mieumonserver.domain.ingredient.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;

public record AnalysisEvidenceResponse(
        Long id, Long ingredientRuleId, String title, String sourceOrg, String sourceUrl, String description) {

    public static AnalysisEvidenceResponse from(AnalysisEvidence evidence) {
        return new AnalysisEvidenceResponse(
                evidence.getId(),
                evidence.getIngredientRule().getId(),
                evidence.getTitle(),
                evidence.getSourceOrg(),
                evidence.getSourceUrl(),
                evidence.getDescription());
    }
}
