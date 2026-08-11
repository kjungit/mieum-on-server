package org.example.mieumonserver.domain.ingredient.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.AnalysisEvidenceCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.AnalysisEvidenceResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientRuleResponse;
import org.example.mieumonserver.domain.ingredient.service.AnalysisEvidenceService;
import org.example.mieumonserver.domain.ingredient.service.IngredientRuleService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IngredientRuleController {

    private final IngredientRuleService ingredientRuleService;
    private final AnalysisEvidenceService analysisEvidenceService;

    public IngredientRuleController(
            IngredientRuleService ingredientRuleService, AnalysisEvidenceService analysisEvidenceService) {
        this.ingredientRuleService = ingredientRuleService;
        this.analysisEvidenceService = analysisEvidenceService;
    }

    @PostMapping("/api/ingredients/{ingredientId}/rules")
    public ResponseEntity<ApiResponse<IngredientRuleResponse>> create(
            @PathVariable Long ingredientId, @Valid @RequestBody IngredientRuleCreateRequest request) {
        IngredientRuleResponse response = ingredientRuleService.create(ingredientId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/api/ingredients/{ingredientId}/rules")
    public ResponseEntity<ApiResponse<List<IngredientRuleResponse>>> list(@PathVariable Long ingredientId) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientRuleService.list(ingredientId)));
    }

    @PutMapping("/api/ingredient-rules/{ruleId}")
    public ResponseEntity<ApiResponse<IngredientRuleResponse>> update(
            @PathVariable Long ruleId, @Valid @RequestBody IngredientRuleUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientRuleService.update(ruleId, request)));
    }

    @DeleteMapping("/api/ingredient-rules/{ruleId}")
    public ResponseEntity<Void> delete(@PathVariable Long ruleId) {
        ingredientRuleService.delete(ruleId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/ingredient-rules/{ruleId}/evidences")
    public ResponseEntity<ApiResponse<AnalysisEvidenceResponse>> createEvidence(
            @PathVariable Long ruleId, @Valid @RequestBody AnalysisEvidenceCreateRequest request) {
        AnalysisEvidenceResponse response = analysisEvidenceService.create(ruleId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/api/ingredient-rules/{ruleId}/evidences")
    public ResponseEntity<ApiResponse<List<AnalysisEvidenceResponse>>> listEvidences(@PathVariable Long ruleId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisEvidenceService.list(ruleId)));
    }

    @DeleteMapping("/api/ingredient-rules/{ruleId}/evidences/{evidenceId}")
    public ResponseEntity<Void> deleteEvidence(@PathVariable Long ruleId, @PathVariable Long evidenceId) {
        analysisEvidenceService.delete(ruleId, evidenceId);
        return ResponseEntity.noContent().build();
    }
}
