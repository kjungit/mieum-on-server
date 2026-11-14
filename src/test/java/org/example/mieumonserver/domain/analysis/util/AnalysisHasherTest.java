package org.example.mieumonserver.domain.analysis.util;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AllergyFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.CautionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.ParentCautionFindingResponse;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.global.common.Sha256;
import org.junit.jupiter.api.Test;

class AnalysisHasherTest {

    @Test
    void 같은_입력이면_같은_해시를_반환한다() {
        AnalysisResponse analysis = analysisOf(List.of(1L, 2L), List.of());

        String hash1 = AnalysisHasher.hash(100L, analysis);
        String hash2 = AnalysisHasher.hash(100L, analysis);

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void 제품이_다르면_다른_해시를_반환한다() {
        AnalysisResponse analysis = analysisOf(List.of(1L), List.of());

        String hash1 = AnalysisHasher.hash(100L, analysis);
        String hash2 = AnalysisHasher.hash(200L, analysis);

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void 알레르기_경고_목록의_순서만_다르면_같은_해시다() {
        AnalysisResponse analysis1 = analysisOf(List.of(1L, 2L), List.of());
        AnalysisResponse analysis2 = analysisOf(List.of(2L, 1L), List.of());

        assertThat(AnalysisHasher.hash(100L, analysis1)).isEqualTo(AnalysisHasher.hash(100L, analysis2));
    }

    @Test
    void 알레르기_경고_성분이_다르면_다른_해시다() {
        AnalysisResponse analysis1 = analysisOf(List.of(1L), List.of());
        AnalysisResponse analysis2 = analysisOf(List.of(2L), List.of());

        assertThat(AnalysisHasher.hash(100L, analysis1)).isNotEqualTo(AnalysisHasher.hash(100L, analysis2));
    }

    /**
     * 보호자 지정 주의 성분 항목은 나중에 추가됐다. 해당 항목이 비어 있는 분석 결과는 추가 이전과 같은
     * 해시여야 이미 저장된 AI 설명·챗봇 캐시를 계속 쓸 수 있다 — 추가 이전의 정규화 문자열을 고정해 비교한다.
     */
    @Test
    void 보호자_지정_주의_성분이_없으면_기존_캐시_키와_같은_해시다() {
        AnalysisResponse analysis = analysisOf(List.of(2L, 1L), List.of(9L));
        String legacyCanonical = "product=100;grade=GREEN;needsReview=true;manufacturerWarning=false"
                + ";ageFindings=;allergyWarnings=1,2;allergyNeedsReview=9;cautionFindings=;nutritionFindings=";

        assertThat(AnalysisHasher.hash(100L, analysis)).isEqualTo(Sha256.hex(legacyCanonical));
    }

    @Test
    void 보호자_지정_주의_성분이_있으면_다른_해시다() {
        AnalysisResponse without = analysisOf(List.of(), List.of());
        AnalysisResponse with = withParentCautions(without, List.of(new ParentCautionFindingResponse(5L, "복숭아")));

        assertThat(AnalysisHasher.hash(100L, with)).isNotEqualTo(AnalysisHasher.hash(100L, without));
    }

    @Test
    void 알레르기_확인필요_여부가_다르면_다른_해시다() {
        AnalysisResponse withoutReview = analysisOf(List.of(), List.of());
        AnalysisResponse withReview = analysisOf(List.of(), List.of(9L));

        assertThat(AnalysisHasher.hash(100L, withoutReview)).isNotEqualTo(AnalysisHasher.hash(100L, withReview));
    }

    private AnalysisResponse analysisOf(List<Long> allergyWarningIds, List<Long> allergyNeedsReviewIds) {
        List<AllergyFindingResponse> warnings =
                allergyWarningIds.stream().map(id -> new AllergyFindingResponse(id, "성분" + id, List.of())).toList();
        List<AllergyFindingResponse> needsReview = allergyNeedsReviewIds.stream()
                .map(id -> new AllergyFindingResponse(id, "성분" + id, List.of()))
                .toList();
        AgeAnalysisResponse age = new AgeAnalysisResponse(12, null, false, List.of());
        List<CautionFindingResponse> cautionFindings = List.of();

        return new AnalysisResponse(
                "제품",
                "아이",
                ProfileRelation.CHILD, Severity.GREEN,
                !needsReview.isEmpty(),
                age,
                warnings,
                needsReview,
                cautionFindings,
                List.of(),
                List.of(),
                List.of(),
                null,
                "disclaimer");
    }

    private AnalysisResponse withParentCautions(AnalysisResponse base, List<ParentCautionFindingResponse> parentCautions) {
        return new AnalysisResponse(
                base.productName(),
                base.childName(),
                ProfileRelation.CHILD, base.overallGrade(),
                base.needsReview(),
                base.age(),
                base.allergyWarnings(),
                base.allergyNeedsReview(),
                base.cautionFindings(),
                parentCautions,
                base.nutritionFindings(),
                base.evaluatedNutrients(),
                base.nutrition(),
                base.disclaimer());
    }
}
