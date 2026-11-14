package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

public record CautionFindingResponse(
        Long ingredientId,
        String ingredientName,
        RuleType ruleType,
        Severity severity,
        String thresholdValue,
        String description,
        List<EvidenceResponse> evidences) {}
