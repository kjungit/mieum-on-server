package org.example.mieumonserver.domain.analysis.service;

import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AiExplanationResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AllergyFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.CautionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.NutritionFindingResponse;
import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.example.mieumonserver.domain.analysis.util.AnalysisHasher;
import org.example.mieumonserver.global.ai.AiExplanationClient;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 설명 생성은 구조화된 분석 결과({@link AnalysisService})를 문장으로 바꾸는 역할만 한다
 * (기획서 v1 3장). 호출 전 항상 캐시({@code AI_EXPLANATIONS})를 먼저 조회한다 — 기획서 v1
 * §11.1 이슈#9.
 */
@Service
@Transactional(readOnly = true)
public class AiExplanationService {

    private final AnalysisService analysisService;
    private final AiExplanationClient aiExplanationClient;
    private final AiExplanationRepository aiExplanationRepository;

    public AiExplanationService(
            AnalysisService analysisService,
            AiExplanationClient aiExplanationClient,
            AiExplanationRepository aiExplanationRepository) {
        this.analysisService = analysisService;
        this.aiExplanationClient = aiExplanationClient;
        this.aiExplanationRepository = aiExplanationRepository;
    }

    @Transactional
    public AiExplanationResponse explain(Long userId, Long childId, Long productId) {
        AnalysisResponse analysis = analysisService.analyze(userId, childId, productId);
        String analysisHash = AnalysisHasher.hash(productId, analysis);

        return aiExplanationRepository
                .findByAnalysisHash(analysisHash)
                .map(cached ->
                        new AiExplanationResponse(cached.getId(), cached.getExplanationText(), true, cached.getCreatedAt()))
                .orElseGet(() -> generateAndCache(productId, analysisHash, analysis));
    }

    private AiExplanationResponse generateAndCache(Long productId, String analysisHash, AnalysisResponse analysis) {
        String explanationText = aiExplanationClient.explain(buildPrompt(analysis));
        AiExplanation saved = aiExplanationRepository.save(AiExplanation.builder()
                .productId(productId)
                .analysisHash(analysisHash)
                .explanationText(explanationText)
                .build());
        return new AiExplanationResponse(saved.getId(), saved.getExplanationText(), false, saved.getCreatedAt());
    }

    private AiExplanationPrompt buildPrompt(AnalysisResponse analysis) {
        return new AiExplanationPrompt(
                analysis.productName(),
                analysis.overallGrade().name(),
                analysis.needsReview(),
                analysis.allergyWarnings().stream().map(AllergyFindingResponse::ingredientName).toList(),
                analysis.allergyNeedsReview().stream().map(AllergyFindingResponse::ingredientName).toList(),
                buildAgeWarnings(analysis.age()),
                analysis.cautionFindings().stream().map(CautionFindingResponse::ingredientName).toList(),
                analysis.nutritionFindings().stream()
                        .map(NutritionFindingResponse::description)
                        .toList());
    }

    private List<String> buildAgeWarnings(AgeAnalysisResponse age) {
        List<String> warnings = new ArrayList<>();
        if (age.manufacturerWarning()) {
            warnings.add("제조사 권장 연령(" + age.manufacturerRecommendedAgeMonth() + "개월 이상) 미만");
        }
        age.ingredientFindings().forEach(finding -> warnings.add(finding.ingredientName()));
        return warnings;
    }
}
