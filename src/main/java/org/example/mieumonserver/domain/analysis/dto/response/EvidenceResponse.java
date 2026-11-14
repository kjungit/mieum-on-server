package org.example.mieumonserver.domain.analysis.dto.response;

import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;

/** {@code description}은 근거 요약 문구다. 챗봇 인용처럼 요약이 없는 출처는 null이다. */
public record EvidenceResponse(Long id, String title, String sourceOrg, String sourceUrl, String description) {

    public static EvidenceResponse from(AnalysisEvidence evidence) {
        return new EvidenceResponse(
                evidence.getId(),
                evidence.getTitle(),
                evidence.getSourceOrg(),
                evidence.getSourceUrl(),
                evidence.getDescription());
    }
}
