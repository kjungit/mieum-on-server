package org.example.mieumonserver.domain.analysis.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AiExplanationResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AllergyFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.NutritionFindingResponse;
import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.example.mieumonserver.domain.analysis.util.AnalysisHasher;
import org.example.mieumonserver.global.ai.AiExplanationClient;
import org.example.mieumonserver.domain.analysis.util.AnalysisSubject;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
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
    private final AiExplanationCacheWriter aiExplanationCacheWriter;

    public AiExplanationService(
            AnalysisService analysisService,
            AiExplanationClient aiExplanationClient,
            AiExplanationRepository aiExplanationRepository,
            AiExplanationCacheWriter aiExplanationCacheWriter) {
        this.analysisService = analysisService;
        this.aiExplanationClient = aiExplanationClient;
        this.aiExplanationRepository = aiExplanationRepository;
        this.aiExplanationCacheWriter = aiExplanationCacheWriter;
    }

    /**
     * 외부 LLM 호출은 수 초가 걸릴 수 있어 그동안 DB 커넥션을 잡고 있지 않도록 트랜잭션 없이 실행한다
     * ({@code ChatQueryService.ask}와 같은 이유). 분석·캐시 조회·저장은 각자 자기 트랜잭션을 연다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public AiExplanationResponse explain(Long userId, Long childId, Long productId) {
        AnalysisResponse analysis = analysisService.analyze(userId, childId, productId);
        String analysisHash = AnalysisHasher.hash(productId, analysis);

        return aiExplanationRepository
                .findByAnalysisHash(analysisHash)
                .map(AiExplanationService::cachedResponse)
                .orElseGet(() -> generateAndCache(productId, analysisHash, analysis));
    }

    private AiExplanationResponse generateAndCache(Long productId, String analysisHash, AnalysisResponse analysis) {
        String explanationText = aiExplanationClient.explain(buildPrompt(analysis));
        return aiExplanationCacheWriter
                .saveIfAbsent(AiExplanation.builder()
                        .productId(productId)
                        .analysisHash(analysisHash)
                        .explanationText(explanationText)
                        .build())
                .map(saved -> new AiExplanationResponse(
                        saved.getId(), saved.getExplanationText(), false, saved.getCreatedAt()))
                // 동시 요청이 먼저 저장했다 — 같은 분석 조건이면 같은 설명을 보여주는 게 캐시의 계약이므로
                // 방금 만든 문장 대신 저장된 쪽을 돌려준다. 저장된 행이 없다면 유니크 위반이 아닌 다른
                // 제약(예: LLM 호출 중 제품 삭제로 인한 FK) 때문에 저장만 못 한 것이라, 이미 만든 설명은
                // 캐시 없이 그대로 보여준다 — 저장되지 않았으므로 id는 없다.
                .orElseGet(() -> aiExplanationRepository
                        .findByAnalysisHash(analysisHash)
                        .map(AiExplanationService::cachedResponse)
                        .orElseGet(() -> new AiExplanationResponse(null, explanationText, false, LocalDateTime.now())));
    }

    private static AiExplanationResponse cachedResponse(AiExplanation cached) {
        return new AiExplanationResponse(cached.getId(), cached.getExplanationText(), true, cached.getCreatedAt());
    }

    private AiExplanationPrompt buildPrompt(AnalysisResponse analysis) {
        return new AiExplanationPrompt(AnalysisSubject.describe(analysis.childName(), analysis.profileRelation(), analysis.age().childAgeMonths()), 
                analysis.productName(),
                analysis.overallGrade().name(),
                analysis.needsReview(),
                analysis.allergyWarnings().stream().map(AllergyFindingResponse::ingredientName).toList(),
                analysis.allergyNeedsReview().stream().map(AllergyFindingResponse::ingredientName).toList(),
                buildAgeWarnings(analysis.age()),
                cautionWarnings(analysis),
                analysis.nutritionFindings().stream()
                        .map(NutritionFindingResponse::description)
                        .toList());
    }

    /** 사용자가 직접 지정한 주의 성분은 규칙 기반 주의 성분과 구분되도록 표시를 붙여 함께 넘긴다. */
    private List<String> cautionWarnings(AnalysisResponse analysis) {
        List<String> warnings = new ArrayList<>();
        analysis.cautionFindings().forEach(finding -> warnings.add(finding.ingredientName()));
        analysis.parentCautionFindings()
                .forEach(finding -> warnings.add(finding.ingredientName() + "(사용자가 직접 지정한 주의 성분)"));
        return warnings;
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
