package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;

public record AllergyFindingResponse(Long ingredientId, String ingredientName, List<EvidenceResponse> evidences) {}
