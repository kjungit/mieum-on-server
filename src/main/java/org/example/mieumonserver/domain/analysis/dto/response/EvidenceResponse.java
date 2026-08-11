package org.example.mieumonserver.domain.analysis.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;

public record EvidenceResponse(Long id, String title, String sourceOrg, String sourceUrl) {

    public static EvidenceResponse from(AnalysisEvidence evidence) {
        return new EvidenceResponse(evidence.getId(), evidence.getTitle(), evidence.getSourceOrg(), evidence.getSourceUrl());
    }
}
