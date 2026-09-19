package org.example.mieumonserver.domain.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AiExplanationResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.global.ai.AiExplanationClient;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AiExplanationServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long CHILD_ID = 1L;
    private static final Long PRODUCT_ID = 100L;

    @Mock
    private AnalysisService analysisService;

    @Mock
    private AiExplanationClient aiExplanationClient;

    @Mock
    private AiExplanationRepository aiExplanationRepository;

    private AiExplanationService aiExplanationService;

    @BeforeEach
    void setUp() {
        aiExplanationService = new AiExplanationService(analysisService, aiExplanationClient, aiExplanationRepository);
    }

    @Test
    void 캐시가_없으면_AI를_호출하고_결과를_저장한다() {
        AnalysisResponse analysis = analysisOf();
        when(analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID)).thenReturn(analysis);
        when(aiExplanationRepository.findByAnalysisHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());
        when(aiExplanationClient.explain(any(AiExplanationPrompt.class))).thenReturn("설명 텍스트");
        when(aiExplanationRepository.save(any(AiExplanation.class))).thenAnswer(invocation -> {
            AiExplanation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        AiExplanationResponse response = aiExplanationService.explain(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.explanationText()).isEqualTo("설명 텍스트");
        assertThat(response.cached()).isFalse();
        verify(aiExplanationRepository).save(any(AiExplanation.class));
    }

    @Test
    void 캐시가_있으면_AI를_호출하지_않는다() {
        AnalysisResponse analysis = analysisOf();
        when(analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID)).thenReturn(analysis);
        AiExplanation cached = AiExplanation.builder()
                .productId(PRODUCT_ID)
                .analysisHash("hash")
                .explanationText("캐시된 설명")
                .build();
        ReflectionTestUtils.setField(cached, "id", 5L);
        when(aiExplanationRepository.findByAnalysisHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.of(cached));

        AiExplanationResponse response = aiExplanationService.explain(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.explanationText()).isEqualTo("캐시된 설명");
        assertThat(response.cached()).isTrue();
        verify(aiExplanationClient, never()).explain(any());
    }

    private AnalysisResponse analysisOf() {
        return new AnalysisResponse(
                "제품",
                "아이",
                Severity.GREEN,
                false,
                new AgeAnalysisResponse(12, null, false, List.of()),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                "disclaimer");
    }
}
