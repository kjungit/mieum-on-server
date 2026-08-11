package org.example.mieumonserver.domain.ingredient.service;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientRuleResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class IngredientRuleService {

    private final IngredientService ingredientService;
    private final IngredientRuleRepository ingredientRuleRepository;
    private final AnalysisEvidenceRepository analysisEvidenceRepository;

    public IngredientRuleService(
            IngredientService ingredientService,
            IngredientRuleRepository ingredientRuleRepository,
            AnalysisEvidenceRepository analysisEvidenceRepository) {
        this.ingredientService = ingredientService;
        this.ingredientRuleRepository = ingredientRuleRepository;
        this.analysisEvidenceRepository = analysisEvidenceRepository;
    }

    @Transactional
    public IngredientRuleResponse create(Long ingredientId, IngredientRuleCreateRequest request) {
        Ingredient ingredient = ingredientService.getIngredient(ingredientId);
        IngredientRule rule = IngredientRule.builder()
                .ingredient(ingredient)
                .ruleType(request.ruleType())
                .minAgeMonth(request.minAgeMonth())
                .thresholdValue(request.thresholdValue())
                .severity(request.severity())
                .description(request.description())
                .build();
        return IngredientRuleResponse.from(ingredientRuleRepository.save(rule));
    }

    public List<IngredientRuleResponse> list(Long ingredientId) {
        Ingredient ingredient = ingredientService.getIngredient(ingredientId);
        return ingredientRuleRepository.findAllByIngredient(ingredient).stream()
                .map(IngredientRuleResponse::from)
                .toList();
    }

    @Transactional
    public IngredientRuleResponse update(Long ruleId, IngredientRuleUpdateRequest request) {
        IngredientRule rule = getRule(ruleId);
        rule.updateRule(request.minAgeMonth(), request.thresholdValue(), request.severity(), request.description());
        return IngredientRuleResponse.from(rule);
    }

    @Transactional
    public void delete(Long ruleId) {
        IngredientRule rule = getRule(ruleId);
        analysisEvidenceRepository.deleteAllByIngredientRule(rule);
        ingredientRuleRepository.delete(rule);
    }

    IngredientRule getRule(Long ruleId) {
        return ingredientRuleRepository
                .findById(ruleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "분석 규칙을 찾을 수 없습니다."));
    }
}
