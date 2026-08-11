package org.example.mieumonserver.domain.ingredient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.dto.request.AnalysisEvidenceCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.AnalysisEvidenceResponse;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AnalysisEvidenceServiceTest {

    @Mock
    private IngredientRuleService ingredientRuleService;

    @Mock
    private AnalysisEvidenceRepository analysisEvidenceRepository;

    private AnalysisEvidenceService analysisEvidenceService;

    @BeforeEach
    void setUp() {
        analysisEvidenceService = new AnalysisEvidenceService(ingredientRuleService, analysisEvidenceRepository);
    }

    @Test
    void 근거_자료를_등록할_수_있다() {
        IngredientRule rule = ruleOf(100L);
        when(ingredientRuleService.getRule(100L)).thenReturn(rule);
        when(analysisEvidenceRepository.save(any(AnalysisEvidence.class))).thenAnswer(invocation -> {
            AnalysisEvidence saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });
        AnalysisEvidenceCreateRequest request = new AnalysisEvidenceCreateRequest(
                "영유아 알레르기 표시 기준", "식품의약품안전처", "https://mfds.go.kr", "설명");

        AnalysisEvidenceResponse response = analysisEvidenceService.create(100L, request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.ingredientRuleId()).isEqualTo(100L);
        assertThat(response.sourceOrg()).isEqualTo("식품의약품안전처");
    }

    @Test
    void 근거_목록을_조회한다() {
        IngredientRule rule = ruleOf(100L);
        when(ingredientRuleService.getRule(100L)).thenReturn(rule);
        when(analysisEvidenceRepository.findAllByIngredientRule(rule)).thenReturn(List.of(AnalysisEvidence.builder()
                .ingredientRule(rule)
                .title("근거")
                .sourceOrg("식약처")
                .build()));

        List<AnalysisEvidenceResponse> responses = analysisEvidenceService.list(100L);

        assertThat(responses).hasSize(1);
    }

    @Test
    void 존재하지_않는_근거를_삭제하면_실패한다() {
        IngredientRule rule = ruleOf(100L);
        when(ingredientRuleService.getRule(100L)).thenReturn(rule);
        when(analysisEvidenceRepository.findByIdAndIngredientRule(999L, rule)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> analysisEvidenceService.delete(100L, 999L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    private IngredientRule ruleOf(Long id) {
        Ingredient ingredient =
                Ingredient.builder().name("우유").type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", 1L);
        IngredientRule rule = IngredientRule.builder()
                .ingredient(ingredient)
                .ruleType(RuleType.AGE)
                .severity(Severity.RED)
                .build();
        ReflectionTestUtils.setField(rule, "id", id);
        return rule;
    }
}
