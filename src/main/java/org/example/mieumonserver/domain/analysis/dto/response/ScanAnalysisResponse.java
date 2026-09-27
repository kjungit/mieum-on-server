package org.example.mieumonserver.domain.analysis.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

/**
 * 원재료 촬영(OCR 스캔) 기준 분석 결과. 제품 분석({@link AnalysisResponse})과 같은 규칙으로 판정하되,
 * 스캔에는 제조사 권장연령·영양정보가 없어 그 두 항목은 없다.
 *
 * <p>{@code unmatchedTexts}는 성분 DB에 매칭되지 않아 판정하지 못한 원재료 표기다. 하나라도 있으면
 * {@code needsReview}가 true다 — 판정하지 못한 원재료에 알레르기 유발 성분이 섞여 있을 수 있다.
 */
public record ScanAnalysisResponse(
        Long scanId,
        String childName,
        Severity overallGrade,
        boolean needsReview,
        AgeAnalysisResponse age,
        List<AllergyFindingResponse> allergyWarnings,
        List<AllergyFindingResponse> allergyNeedsReview,
        List<CautionFindingResponse> cautionFindings,
        List<ParentCautionFindingResponse> parentCautionFindings,
        List<String> unmatchedTexts,
        String disclaimer) {}
