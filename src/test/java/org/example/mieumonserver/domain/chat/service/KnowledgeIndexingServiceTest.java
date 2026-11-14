package org.example.mieumonserver.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.example.mieumonserver.domain.chat.entity.KnowledgeChunk;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.global.ai.EmbeddingClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class KnowledgeIndexingServiceTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    @Mock
    private IngredientRuleRepository ingredientRuleRepository;

    @Mock
    private AnalysisEvidenceRepository analysisEvidenceRepository;

    @Mock
    private KnowledgeChunkRepository knowledgeChunkRepository;

    @Mock
    private KnowledgeChunkSearchRepository knowledgeChunkSearchRepository;

    @Mock
    private EmbeddingClient embeddingClient;

    private KnowledgeIndexingService knowledgeIndexingService;

    @BeforeEach
    void setUp() {
        knowledgeIndexingService = new KnowledgeIndexingService(
                ingredientRepository,
                ingredientAliasRepository,
                ingredientRuleRepository,
                analysisEvidenceRepository,
                knowledgeChunkRepository,
                knowledgeChunkSearchRepository,
                embeddingClient);
    }

    @Test
    void 성분_규칙_근거를_각각_하나의_청크로_만들고_임베딩을_채운다() {
        Ingredient ingredient = Ingredient.builder().name("우유").type(IngredientType.ALLERGEN).description("유제품 알레르기 유발 성분").build();
        ReflectionTestUtils.setField(ingredient, "id", 1L);
        IngredientAlias alias = IngredientAlias.builder().ingredient(ingredient).aliasName("유단백").build();
        IngredientRule rule =
                IngredientRule.builder().ingredient(ingredient).ruleType(RuleType.ALLERGY).severity(Severity.RED).build();
        ReflectionTestUtils.setField(rule, "id", 10L);
        AnalysisEvidence evidence = AnalysisEvidence.builder()
                .ingredientRule(rule)
                .title("식품 알레르기 유발물질 표시 기준")
                .sourceOrg("식품의약품안전처")
                .build();
        ReflectionTestUtils.setField(evidence, "id", 100L);

        when(ingredientRepository.findAll()).thenReturn(List.of(ingredient));
        when(ingredientAliasRepository.findAll()).thenReturn(List.of(alias));
        when(ingredientRuleRepository.findAll()).thenReturn(List.of(rule));
        when(analysisEvidenceRepository.findAll()).thenReturn(List.of(evidence));
        when(knowledgeChunkRepository.saveAll(any())).thenAnswer(invocation -> {
            List<KnowledgeChunk> chunks = invocation.getArgument(0);
            long id = 1L;
            for (KnowledgeChunk chunk : chunks) {
                ReflectionTestUtils.setField(chunk, "id", id++);
            }
            return chunks;
        });
        when(embeddingClient.embed(anyString())).thenReturn(new float[] {0.1f});

        int indexedCount = knowledgeIndexingService.reindexAll();

        assertThat(indexedCount).isEqualTo(3);
        verify(knowledgeChunkRepository).deleteAllInBatch();
        verify(embeddingClient, times(3)).embed(anyString());
        verify(knowledgeChunkSearchRepository, times(3)).updateEmbedding(anyLong(), any(float[].class));

        InOrder order = inOrder(embeddingClient, knowledgeChunkRepository);
        order.verify(embeddingClient, times(3)).embed(anyString());
        order.verify(knowledgeChunkRepository).deleteAllInBatch();
    }

    /**
     * 임베딩 호출이 실패하면 기존 코퍼스를 지우기 전에 멈춰야 한다 — 지우고 나서 실패하면
     * 기존 데이터도 잃고 새 데이터도 반쪽짜리로 남는, 되돌릴 수 없는 상태가 된다.
     */
    @Test
    void 임베딩_호출이_실패하면_기존_코퍼스를_지우지_않는다() {
        Ingredient ingredient = Ingredient.builder().name("우유").type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", 1L);
        when(ingredientRepository.findAll()).thenReturn(List.of(ingredient));
        when(ingredientAliasRepository.findAll()).thenReturn(List.of());
        when(ingredientRuleRepository.findAll()).thenReturn(List.of());
        when(analysisEvidenceRepository.findAll()).thenReturn(List.of());
        when(embeddingClient.embed(anyString())).thenThrow(new RuntimeException("OpenAI 레이트리밋"));

        assertThatThrownBy(() -> knowledgeIndexingService.reindexAll()).isInstanceOf(RuntimeException.class);

        verify(knowledgeChunkRepository, never()).deleteAllInBatch();
        verify(knowledgeChunkRepository, never()).saveAll(any());
    }
}
