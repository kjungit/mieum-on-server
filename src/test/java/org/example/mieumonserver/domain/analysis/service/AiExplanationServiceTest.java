package org.example.mieumonserver.domain.analysis.service;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;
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
import org.springframework.dao.DataIntegrityViolationException;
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
        aiExplanationService = new AiExplanationService(
                analysisService,
                aiExplanationClient,
                aiExplanationRepository,
                new AiExplanationCacheWriter(aiExplanationRepository));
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

    /**
     * 같은 분석 조건의 요청 두 개가 동시에 캐시 미스를 보고, 이 요청이 저장 경쟁에서 진 경우다 —
     * 500이 아니라 먼저 저장된 설명을 돌려줘야 한다.
     */
    @Test
    void 동시_요청이_먼저_저장했으면_저장된_설명을_돌려준다() {
        AnalysisResponse analysis = analysisOf();
        when(analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID)).thenReturn(analysis);
        AiExplanation winner = AiExplanation.builder()
                .productId(PRODUCT_ID)
                .analysisHash("hash")
                .explanationText("먼저 저장된 설명")
                .build();
        ReflectionTestUtils.setField(winner, "id", 7L);
        when(aiExplanationRepository.findByAnalysisHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(aiExplanationClient.explain(any(AiExplanationPrompt.class))).thenReturn("늦게 만든 설명");
        when(aiExplanationRepository.save(any(AiExplanation.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate analysis_hash"));

        AiExplanationResponse response = aiExplanationService.explain(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.explanationText()).isEqualTo("먼저 저장된 설명");
        assertThat(response.cached()).isTrue();
    }

    /** 유니크 위반이 아닌 다른 제약으로 저장만 실패한 경우 — 500 대신 방금 만든 설명을 캐시 없이 준다. */
    @Test
    void 저장에_실패했는데_저장된_설명도_없으면_생성한_설명을_캐시_없이_돌려준다() {
        AnalysisResponse analysis = analysisOf();
        when(analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID)).thenReturn(analysis);
        when(aiExplanationRepository.findByAnalysisHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());
        when(aiExplanationClient.explain(any(AiExplanationPrompt.class))).thenReturn("생성한 설명");
        when(aiExplanationRepository.save(any(AiExplanation.class)))
                .thenThrow(new DataIntegrityViolationException("fk violation"));

        AiExplanationResponse response = aiExplanationService.explain(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.id()).isNull();
        assertThat(response.explanationText()).isEqualTo("생성한 설명");
        assertThat(response.cached()).isFalse();
    }

    private AnalysisResponse analysisOf() {
        return new AnalysisResponse(
                "제품",
                "아이",
                ProfileRelation.CHILD, Severity.GREEN,
                false,
                new AgeAnalysisResponse(12, null, false, List.of()),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                "disclaimer");
    }
}
