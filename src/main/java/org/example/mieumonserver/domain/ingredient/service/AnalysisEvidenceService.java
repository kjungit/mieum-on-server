package org.example.mieumonserver.domain.ingredient.service;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.AnalysisEvidenceCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.AnalysisEvidenceResponse;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AnalysisEvidenceService {

    private final IngredientRuleService ingredientRuleService;
    private final AnalysisEvidenceRepository analysisEvidenceRepository;

    public AnalysisEvidenceService(
            IngredientRuleService ingredientRuleService, AnalysisEvidenceRepository analysisEvidenceRepository) {
        this.ingredientRuleService = ingredientRuleService;
        this.analysisEvidenceRepository = analysisEvidenceRepository;
    }

    @Transactional
    public AnalysisEvidenceResponse create(Long ruleId, AnalysisEvidenceCreateRequest request) {
        IngredientRule rule = ingredientRuleService.getRule(ruleId);
        AnalysisEvidence evidence = AnalysisEvidence.builder()
                .ingredientRule(rule)
                .title(request.title())
                .sourceOrg(request.sourceOrg())
                .sourceUrl(request.sourceUrl())
                .description(request.description())
                .build();
        return AnalysisEvidenceResponse.from(analysisEvidenceRepository.save(evidence));
    }

    public List<AnalysisEvidenceResponse> list(Long ruleId) {
        IngredientRule rule = ingredientRuleService.getRule(ruleId);
        return analysisEvidenceRepository.findAllByIngredientRule(rule).stream()
                .map(AnalysisEvidenceResponse::from)
                .toList();
    }

    @Transactional
    public void delete(Long ruleId, Long evidenceId) {
        IngredientRule rule = ingredientRuleService.getRule(ruleId);
        AnalysisEvidence evidence = analysisEvidenceRepository
                .findByIdAndIngredientRule(evidenceId, rule)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "근거 자료를 찾을 수 없습니다."));
        analysisEvidenceRepository.delete(evidence);
    }
}
