package org.example.mieumonserver.domain.analysis.dto.response;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import java.util.List;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;

public record AnalysisResponse(
        String productName,
        String childName,
        // 분석 기준 프로필의 관계. AI 설명·챗봇 프롬프트에 "누구 기준"을 적는 데 쓴다(AnalysisSubject).
        ProfileRelation profileRelation,
        Severity overallGrade,
        boolean needsReview,
        AgeAnalysisResponse age,
        List<AllergyFindingResponse> allergyWarnings,
        List<AllergyFindingResponse> allergyNeedsReview,
        List<CautionFindingResponse> cautionFindings,
        List<ParentCautionFindingResponse> parentCautionFindings,
        List<NutritionFindingResponse> nutritionFindings,
        // 실제로 영양 임계치와 비교한 영양소(나트륨·당류). 여기 없는 영양소는 finding이 없어도 "기준 이하"가
        // 아니라 "평가하지 못함"이다.
        List<Nutrient> evaluatedNutrients,
        NutritionResponse nutrition,
        String disclaimer) {}
