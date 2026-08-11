package org.example.mieumonserver.domain.ingredient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientRuleUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientRuleResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class IngredientRuleServiceTest {

    @Mock
    private IngredientService ingredientService;

    @Mock
    private IngredientRuleRepository ingredientRuleRepository;

    @Mock
    private AnalysisEvidenceRepository analysisEvidenceRepository;

    private IngredientRuleService ingredientRuleService;

    @BeforeEach
    void setUp() {
        ingredientRuleService =
                new IngredientRuleService(ingredientService, ingredientRuleRepository, analysisEvidenceRepository);
    }

    @Test
    void 분석_규칙을_생성할_수_있다() {
        Ingredient ingredient = ingredientOf(1L);
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientRuleRepository.save(any(IngredientRule.class))).thenAnswer(invocation -> {
            IngredientRule saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
        IngredientRuleCreateRequest request =
                new IngredientRuleCreateRequest(RuleType.AGE, 12, null, Severity.RED, "12개월 미만 주의");

        IngredientRuleResponse response = ingredientRuleService.create(1L, request);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.ingredientId()).isEqualTo(1L);
        assertThat(response.severity()).isEqualTo(Severity.RED);
    }

    @Test
    void 규칙_목록을_조회한다() {
        Ingredient ingredient = ingredientOf(1L);
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientRuleRepository.findAllByIngredient(ingredient)).thenReturn(List.of(ruleOf(100L, ingredient)));

        List<IngredientRuleResponse> responses = ingredientRuleService.list(1L);

        assertThat(responses).hasSize(1);
    }

    @Test
    void 규칙을_수정할_수_있다() {
        IngredientRule rule = ruleOf(100L, ingredientOf(1L));
        when(ingredientRuleRepository.findById(100L)).thenReturn(Optional.of(rule));
        IngredientRuleUpdateRequest request =
                new IngredientRuleUpdateRequest(24, "2000mg", Severity.YELLOW, "수정된 설명");

        IngredientRuleResponse response = ingredientRuleService.update(100L, request);

        assertThat(response.minAgeMonth()).isEqualTo(24);
        assertThat(response.severity()).isEqualTo(Severity.YELLOW);
    }

    @Test
    void 규칙을_삭제하면_근거를_먼저_지운다() {
        IngredientRule rule = ruleOf(100L, ingredientOf(1L));
        when(ingredientRuleRepository.findById(100L)).thenReturn(Optional.of(rule));

        ingredientRuleService.delete(100L);

        InOrder order = inOrder(analysisEvidenceRepository, ingredientRuleRepository);
        order.verify(analysisEvidenceRepository).deleteAllByIngredientRule(rule);
        order.verify(ingredientRuleRepository).delete(rule);
    }

    @Test
    void 존재하지_않는_규칙_수정은_실패한다() {
        when(ingredientRuleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ingredientRuleService.update(
                        999L, new IngredientRuleUpdateRequest(null, null, Severity.GREEN, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    private Ingredient ingredientOf(Long id) {
        Ingredient ingredient =
                Ingredient.builder().name("우유").type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
    }

    private IngredientRule ruleOf(Long id, Ingredient ingredient) {
        IngredientRule rule = IngredientRule.builder()
                .ingredient(ingredient)
                .ruleType(RuleType.AGE)
                .minAgeMonth(12)
                .severity(Severity.RED)
                .description("설명")
                .build();
        ReflectionTestUtils.setField(rule, "id", id);
        return rule;
    }
}
