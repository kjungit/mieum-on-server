package org.example.mieumonserver.domain.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.ScanAnalysisResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;
import org.example.mieumonserver.domain.child.entity.Gender;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.example.mieumonserver.domain.child.service.ChildAllergyService;
import org.example.mieumonserver.domain.child.service.ChildCautionIngredientService;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.domain.ingredient.repository.NutritionThresholdRepository;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanItemResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.entity.MatchStatus;
import org.example.mieumonserver.domain.ocr.service.RawIngredientScanService;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductDetailResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AnalysisServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long CHILD_ID = 1L;
    private static final Long PRODUCT_ID = 100L;
    private static final Long PRODUCT_ID_2 = 200L;
    private static final Long INGREDIENT_ID = 1000L;
    private static final Long SCAN_ID = 500L;

    @Mock
    private ChildService childService;

    @Mock
    private ChildAllergyService childAllergyService;

    @Mock
    private ChildCautionIngredientService childCautionIngredientService;

    @Mock
    private ProductService productService;

    @Mock
    private RawIngredientScanService rawIngredientScanService;

    @Mock
    private IngredientRuleRepository ingredientRuleRepository;

    @Mock
    private AnalysisEvidenceRepository analysisEvidenceRepository;

    @Mock
    private NutritionThresholdRepository nutritionThresholdRepository;

    private AnalysisService analysisService;

    @BeforeEach
    void setUp() {
        analysisService = new AnalysisService(
                childService,
                childAllergyService,
                childCautionIngredientService,
                productService,
                rawIngredientScanService,
                ingredientRuleRepository,
                analysisEvidenceRepository,
                nutritionThresholdRepository);
    }

    @Test
    void 매칭되는_규칙이_없으면_GREEN이다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(null);

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        assertThat(response.needsReview()).isFalse();
        assertThat(response.allergyWarnings()).isEmpty();
        assertThat(response.cautionFindings()).isEmpty();
    }

    @Test
    void 알레르기_HAS면_RED이고_경고_목록에_들어간다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "우유", AllergyStatus.HAS)));
        IngredientRule rule = allergyRule(1L);
        givenProductWithIngredients(null, List.of(rule), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
        assertThat(response.allergyWarnings()).hasSize(1);
        assertThat(response.allergyWarnings().get(0).ingredientId()).isEqualTo(INGREDIENT_ID);
        assertThat(response.needsReview()).isFalse();
    }

    /**
     * 법정 알레르기 유발 성분 밖의 성분(ALLERGY 규칙 없음)에 보호자가 알레르기를 등록한 경우다 —
     * 규칙 유무와 상관없이 경고해야 한다. 근거 문서는 규칙에서만 오므로 비어 있다.
     */
    @Test
    void ALLERGY_규칙이_없는_성분도_아이가_알레르기로_등록했으면_경고한다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "복숭아", AllergyStatus.HAS)));
        givenProductWithIngredients(null, List.of(), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
        assertThat(response.allergyWarnings()).hasSize(1);
        assertThat(response.allergyWarnings().get(0).ingredientId()).isEqualTo(INGREDIENT_ID);
        assertThat(response.allergyWarnings().get(0).evidences()).isEmpty();
    }

    @Test
    void ALLERGY_규칙이_없는_성분의_UNKNOWN도_확인필요로_표시한다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "복숭아", AllergyStatus.UNKNOWN)));
        givenProductWithIngredients(null, List.of(), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.needsReview()).isTrue();
        assertThat(response.allergyNeedsReview()).hasSize(1);
    }

    @Test
    void 알레르기_NONE이면_규칙이_있어도_경고하지_않는다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "우유", AllergyStatus.NONE)));
        givenProductWithIngredients(null, List.of(allergyRule(1L)), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        assertThat(response.allergyWarnings()).isEmpty();
        assertThat(response.allergyNeedsReview()).isEmpty();
    }

    @Test
    void 보호자_지정_주의_성분이_들어있으면_YELLOW이고_목록에_들어간다() {
        givenChild(12, List.of());
        givenParentCaution(INGREDIENT_ID);
        givenProductWithIngredients(null, List.of(), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.YELLOW);
        assertThat(response.parentCautionFindings()).hasSize(1);
        assertThat(response.parentCautionFindings().get(0).ingredientId()).isEqualTo(INGREDIENT_ID);
    }

    @Test
    void 보호자_지정_주의_성분은_RED를_낮추지_않는다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "우유", AllergyStatus.HAS)));
        givenParentCaution(INGREDIENT_ID);
        givenProductWithIngredients(null, List.of(allergyRule(1L)), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
    }

    @Test
    void 스캔_분석은_매칭된_원재료로_판정하고_매칭_실패가_있으면_확인필요다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "우유", AllergyStatus.HAS)));
        givenScan(
                matchedItem(INGREDIENT_ID, "우유"),
                unmatchedItem("XX농축액"));
        when(ingredientRuleRepository.findAllByIngredient_IdIn(List.of(INGREDIENT_ID))).thenReturn(List.of());

        ScanAnalysisResponse response = analysisService.analyzeScan(USER_ID, CHILD_ID, SCAN_ID);

        assertThat(response.scanId()).isEqualTo(SCAN_ID);
        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
        assertThat(response.allergyWarnings()).hasSize(1);
        assertThat(response.unmatchedTexts()).containsExactly("XX농축액");
        assertThat(response.needsReview()).isTrue();
        // 스캔에는 제조사 권장연령이 없다.
        assertThat(response.age().manufacturerWarning()).isFalse();
        assertThat(response.age().manufacturerRecommendedAgeMonth()).isNull();
    }

    @Test
    void 스캔의_원재료가_모두_매칭되고_문제가_없으면_GREEN이고_확인필요가_아니다() {
        givenChild(12, List.of());
        givenScan(matchedItem(INGREDIENT_ID, "정제수"));
        when(ingredientRuleRepository.findAllByIngredient_IdIn(List.of(INGREDIENT_ID))).thenReturn(List.of());

        ScanAnalysisResponse response = analysisService.analyzeScan(USER_ID, CHILD_ID, SCAN_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        assertThat(response.needsReview()).isFalse();
        assertThat(response.unmatchedTexts()).isEmpty();
    }

    /** 흐릿한 사진처럼 OCR이 원재료를 하나도 분리하지 못한 경우 — "문제 없음"이 아니라 "확인 못 함"이다. */
    @Test
    void 원재료가_하나도_분리되지_않은_스캔은_GREEN이어도_확인필요다() {
        givenChild(12, List.of());
        givenScan();

        ScanAnalysisResponse response = analysisService.analyzeScan(USER_ID, CHILD_ID, SCAN_ID);

        assertThat(response.needsReview()).isTrue();
        assertThat(response.unmatchedTexts()).isEmpty();
    }

    @Test
    void 매칭된_원재료가_하나도_없는_스캔은_규칙을_조회하지_않고_확인필요다() {
        givenChild(12, List.of());
        givenScan(unmatchedItem("판독불가"));

        ScanAnalysisResponse response = analysisService.analyzeScan(USER_ID, CHILD_ID, SCAN_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        assertThat(response.needsReview()).isTrue();
        verify(ingredientRuleRepository, never()).findAllByIngredient_IdIn(any());
    }

    @Test
    void 알레르기_UNKNOWN이면_등급에는_안_섞이고_확인필요로만_표시된다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "계란", AllergyStatus.UNKNOWN)));
        IngredientRule rule = allergyRule(1L);
        givenProductWithIngredients(null, List.of(rule), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        assertThat(response.needsReview()).isTrue();
        assertThat(response.allergyNeedsReview()).hasSize(1);
        assertThat(response.allergyWarnings()).isEmpty();
    }

    @Test
    void 제조사_권장연령보다_아이가_어리면_RED이다() {
        givenChild(10, List.of());
        givenProductWithoutIngredients(12);

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
        assertThat(response.age().manufacturerWarning()).isTrue();
    }

    @Test
    void 아이_월령이_권장연령과_정확히_같으면_경고가_아니다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(12);

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.age().manufacturerWarning()).isFalse();
        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
    }

    @Test
    void 성분_연령_규칙보다_아이가_어리면_규칙의_심각도를_따른다() {
        givenChild(6, List.of());
        IngredientRule rule = ageRule(1L, 12, Severity.YELLOW);
        givenProductWithIngredients(null, List.of(rule), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.age().ingredientFindings()).hasSize(1);
        assertThat(response.age().ingredientFindings().get(0).severity()).isEqualTo(Severity.YELLOW);
        assertThat(response.overallGrade()).isEqualTo(Severity.YELLOW);
    }

    @Test
    void 주의_성분_규칙이_있으면_캐션_목록에_포함되고_등급에_반영된다() {
        givenChild(24, List.of());
        IngredientRule rule = cautionRule(1L, RuleType.SODIUM, Severity.YELLOW);
        givenProductWithIngredients(null, List.of(rule), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.cautionFindings()).hasSize(1);
        assertThat(response.cautionFindings().get(0).ruleType()).isEqualTo(RuleType.SODIUM);
        assertThat(response.overallGrade()).isEqualTo(Severity.YELLOW);
    }

    @Test
    void 여러_항목_중_가장_심각한_등급이_종합등급이_된다() {
        givenChild(24, List.of());
        IngredientRule yellowRule = cautionRule(1L, RuleType.SUGAR, Severity.YELLOW);
        IngredientRule redRule = cautionRule(2L, RuleType.SODIUM, Severity.RED);
        givenProductWithIngredients(null, List.of(yellowRule, redRule), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
    }

    @Test
    void 근거_자료가_있으면_해당_규칙의_finding에_포함된다() {
        givenChild(24, List.of());
        IngredientRule rule = cautionRule(1L, RuleType.SODIUM, Severity.YELLOW);
        AnalysisEvidence evidence = AnalysisEvidence.builder()
                .ingredientRule(rule)
                .title("나트륨 섭취 기준")
                .sourceOrg("식품의약품안전처")
                .build();
        givenProductWithIngredients(null, List.of(rule), List.of(evidence));

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.cautionFindings().get(0).evidences()).hasSize(1);
        assertThat(response.cautionFindings().get(0).evidences().get(0).sourceOrg()).isEqualTo("식품의약품안전처");
    }

    @Test
    void 두_제품을_비교하면_요청_순서대로_결과를_반환한다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(PRODUCT_ID, null);
        givenProductWithoutIngredients(PRODUCT_ID_2, null);

        List<AnalysisResponse> responses = analysisService.compare(USER_ID, CHILD_ID, List.of(PRODUCT_ID, PRODUCT_ID_2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).productName()).isEqualTo("제품");
        assertThat(responses.get(1).productName()).isEqualTo("제품");
    }

    @Test
    void 여러_제품을_비교해도_아이_정보는_한_번만_조회한다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(PRODUCT_ID, null);
        givenProductWithoutIngredients(PRODUCT_ID_2, null);

        analysisService.compare(USER_ID, CHILD_ID, List.of(PRODUCT_ID, PRODUCT_ID_2));

        verify(childService, times(1)).getChild(USER_ID, CHILD_ID);
        verify(childAllergyService, times(1)).getAllergies(USER_ID, CHILD_ID);
    }

    @Test
    void 중복된_제품id는_제거하고_비교한다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(PRODUCT_ID, null);
        givenProductWithoutIngredients(PRODUCT_ID_2, null);

        List<AnalysisResponse> responses =
                analysisService.compare(USER_ID, CHILD_ID, List.of(PRODUCT_ID, PRODUCT_ID, PRODUCT_ID_2));

        assertThat(responses).hasSize(2);
    }

    @Test
    void 비교_제품이_1개면_예외다() {
        assertThatThrownBy(() -> analysisService.compare(USER_ID, CHILD_ID, List.of(PRODUCT_ID)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 비교_제품이_6개면_예외다() {
        List<Long> productIds = List.of(1L, 2L, 3L, 4L, 5L, 6L);

        assertThatThrownBy(() -> analysisService.compare(USER_ID, CHILD_ID, productIds))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 같은_카테고리의_안전한_제품만_대체_제품으로_추천한다() {
        Long triggerId = 100L;
        Long safeCandidateId = 200L;
        Long riskyCandidateId = 300L;
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "우유", AllergyStatus.HAS)));
        givenTriggerProduct(triggerId, "과자");
        when(productService.findSameCategoryProductIds("과자", triggerId, 20))
                .thenReturn(List.of(safeCandidateId, riskyCandidateId));
        givenProductWithoutIngredients(safeCandidateId, null);
        givenProductWithIngredients(riskyCandidateId, null, List.of(allergyRule(1L)), List.of());
        List<ProductSummaryResponse> summaries = List.of(summaryOf(safeCandidateId));
        when(productService.getSummaries(List.of(safeCandidateId))).thenReturn(summaries);

        List<ProductSummaryResponse> result = analysisService.recommendAlternatives(USER_ID, CHILD_ID, triggerId);

        assertThat(result).isEqualTo(summaries);
    }

    @Test
    void 알레르기_확인이_필요한_제품은_대체_제품에서_제외한다() {
        Long triggerId = 100L;
        Long needsReviewCandidateId = 400L;
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "계란", AllergyStatus.UNKNOWN)));
        givenTriggerProduct(triggerId, "과자");
        when(productService.findSameCategoryProductIds("과자", triggerId, 20))
                .thenReturn(List.of(needsReviewCandidateId));
        givenProductWithIngredients(needsReviewCandidateId, null, List.of(allergyRule(1L)), List.of());

        List<ProductSummaryResponse> result = analysisService.recommendAlternatives(USER_ID, CHILD_ID, triggerId);

        assertThat(result).isEmpty();
    }

    @Test
    void 트리거_제품의_카테고리가_없으면_후보를_조회하지_않고_빈_리스트를_반환한다() {
        Long triggerId = 100L;
        when(childService.getChild(USER_ID, CHILD_ID))
                .thenReturn(new ChildResponse(CHILD_ID, "아이", LocalDate.now().minusMonths(12), 12, Gender.MALE, ProfileRelation.CHILD));
        givenTriggerProduct(triggerId, null);

        List<ProductSummaryResponse> result = analysisService.recommendAlternatives(USER_ID, CHILD_ID, triggerId);

        assertThat(result).isEmpty();
        verify(productService, never()).findSameCategoryProductIds(any(), any(), anyInt());
    }

    @Test
    void 소유하지_않은_아이로_대체_제품을_요청하면_예외다() {
        when(childService.getChild(USER_ID, CHILD_ID))
                .thenThrow(new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "프로필을 찾을 수 없습니다."));

        assertThatThrownBy(() -> analysisService.recommendAlternatives(USER_ID, CHILD_ID, 100L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 나트륨이_임계치를_넘으면_주의_항목으로_잡히고_등급에_반영된다() {
        givenChild(12, List.of());
        givenProductWithNutrition(per100g(60, BigDecimal.valueOf(80)));
        when(nutritionThresholdRepository.findApplicable(12)).thenReturn(List.of(sodiumThreshold(50)));

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.nutritionFindings()).hasSize(1);
        assertThat(response.nutritionFindings().getFirst().nutrient()).isEqualTo(Nutrient.SODIUM);
        assertThat(response.overallGrade()).isEqualTo(Severity.YELLOW);
    }

    @Test
    void 나트륨이_임계치_이하면_GREEN을_유지한다() {
        givenChild(12, List.of());
        givenProductWithNutrition(per100g(60, BigDecimal.valueOf(50)));
        when(nutritionThresholdRepository.findApplicable(12)).thenReturn(List.of(sodiumThreshold(50)));

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.nutritionFindings()).isEmpty();
        assertThat(response.overallGrade()).isEqualTo(Severity.GREEN);
        // finding이 없어도 비교는 했다 — 화면이 "기준 이하"라고 말할 수 있는 근거다.
        assertThat(response.evaluatedNutrients()).containsExactly(Nutrient.SODIUM);
    }

    @Test
    void 비교할_수_있는_임계치가_없으면_평가한_영양소가_비어_있다() {
        givenChild(12, List.of());
        givenProductWithNutrition(per100g(60, BigDecimal.valueOf(50)));
        when(nutritionThresholdRepository.findApplicable(12)).thenReturn(List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.nutritionFindings()).isEmpty();
        assertThat(response.evaluatedNutrients()).isEmpty();
    }

    @Test
    void 영양정보가_없는_제품은_임계치를_조회하지_않는다() {
        givenChild(12, List.of());
        givenProductWithoutIngredients(null);

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.nutritionFindings()).isEmpty();
        assertThat(response.evaluatedNutrients()).isEmpty();
        verify(nutritionThresholdRepository, never()).findApplicable(anyInt());
    }

    @Test
    void 알레르기_경고가_있으면_영양_주의가_있어도_RED가_유지된다() {
        givenChild(12, List.of(new ChildAllergyResponse(INGREDIENT_ID, "성분", AllergyStatus.HAS)));
        givenProductWithIngredients(null, List.of(allergyRule(1L)), List.of());

        AnalysisResponse response = analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID);

        assertThat(response.overallGrade()).isEqualTo(Severity.RED);
    }

    private void givenChild(int ageMonths, List<ChildAllergyResponse> allergies) {
        ChildResponse child = new ChildResponse(
                CHILD_ID, "아이", LocalDate.now().minusMonths(ageMonths), ageMonths, Gender.MALE, ProfileRelation.CHILD);
        when(childService.getChild(USER_ID, CHILD_ID)).thenReturn(child);
        when(childAllergyService.getAllergies(USER_ID, CHILD_ID)).thenReturn(allergies);
    }

    private void givenParentCaution(Long ingredientId) {
        when(childCautionIngredientService.list(USER_ID, CHILD_ID))
                .thenReturn(List.of(new ChildCautionIngredientResponse(1L, ingredientId, "성분", LocalDateTime.now())));
    }

    private void givenScan(RawIngredientScanItemResponse... items) {
        when(rawIngredientScanService.getScan(USER_ID, SCAN_ID))
                .thenReturn(new RawIngredientScanResponse(
                        SCAN_ID, null, "/uploads/scan.jpg", "원문", List.of(items), LocalDateTime.now()));
    }

    private RawIngredientScanItemResponse matchedItem(Long ingredientId, String name) {
        return new RawIngredientScanItemResponse(1L, name, ingredientId, name, MatchStatus.MATCHED, 0);
    }

    private RawIngredientScanItemResponse unmatchedItem(String rawText) {
        return new RawIngredientScanItemResponse(2L, rawText, null, null, MatchStatus.UNMATCHED, 1);
    }

    private void givenProductWithoutIngredients(Integer recommendedAgeMonth) {
        givenProductWithoutIngredients(PRODUCT_ID, recommendedAgeMonth);
    }

    private void givenProductWithoutIngredients(Long productId, Integer recommendedAgeMonth) {
        ProductDetailResponse product = new ProductDetailResponse(
                productId, null, "제품", "제조사", null, null, null, recommendedAgeMonth, ProductSource.SELF, List.of(), null);
        when(productService.getDetail(productId)).thenReturn(product);
    }

    private void givenProductWithIngredients(
            Integer recommendedAgeMonth, List<IngredientRule> rules, List<AnalysisEvidence> evidences) {
        givenProductWithIngredients(PRODUCT_ID, recommendedAgeMonth, rules, evidences);
    }

    private void givenProductWithIngredients(
            Long productId, Integer recommendedAgeMonth, List<IngredientRule> rules, List<AnalysisEvidence> evidences) {
        ProductIngredientResponse productIngredient = new ProductIngredientResponse(1L, INGREDIENT_ID, "성분", 0);
        ProductDetailResponse product = new ProductDetailResponse(
                productId,
                null,
                "제품",
                "제조사",
                null,
                null,
                null,
                recommendedAgeMonth,
                ProductSource.SELF,
                List.of(productIngredient),
                null);
        when(productService.getDetail(productId)).thenReturn(product);
        when(ingredientRuleRepository.findAllByIngredient_IdIn(List.of(INGREDIENT_ID))).thenReturn(rules);
        if (!rules.isEmpty()) {
            List<Long> ruleIds = rules.stream().map(IngredientRule::getId).toList();
            when(analysisEvidenceRepository.findAllByIngredientRule_IdIn(ruleIds)).thenReturn(evidences);
        }
    }

    private void givenProductWithNutrition(NutritionResponse nutrition) {
        ProductDetailResponse product = new ProductDetailResponse(
                PRODUCT_ID, null, "제품", "제조사", null, null, null, null, ProductSource.SELF, List.of(), nutrition);
        when(productService.getDetail(PRODUCT_ID)).thenReturn(product);
    }

    private NutritionResponse per100g(Integer calories, BigDecimal sodium) {
        return new NutritionResponse(NutritionBasis.PER_100G, calories, null, null, null, null, sodium, null, null);
    }

    private NutritionThreshold sodiumThreshold(double value) {
        return NutritionThreshold.builder()
                .nutrient(Nutrient.SODIUM)
                .basis(ThresholdBasis.PER_100G)
                .minAgeMonth(0)
                .maxAgeMonth(36)
                .thresholdValue(BigDecimal.valueOf(value))
                .severity(Severity.YELLOW)
                .sourceOrg("WHO Regional Office for Europe")
                .sourceTitle("Ending inappropriate promotion of commercially available complementary foods (2019)")
                .sourceUrl("https://example.org")
                .description("100g당 나트륨 50mg을 넘습니다.")
                .build();
    }

    private void givenTriggerProduct(Long productId, String category) {
        ProductDetailResponse product = new ProductDetailResponse(
                productId, null, "제품", "제조사", null, category, null, null, ProductSource.SELF, List.of(), null);
        when(productService.getDetail(productId)).thenReturn(product);
    }

    private ProductSummaryResponse summaryOf(Long productId) {
        return new ProductSummaryResponse(productId, null, "제품", "제조사", null, "과자", null, null);
    }

    private IngredientRule allergyRule(Long ruleId) {
        return buildRule(ruleId, RuleType.ALLERGY, null, Severity.RED, null);
    }

    private IngredientRule ageRule(Long ruleId, int minAgeMonth, Severity severity) {
        return buildRule(ruleId, RuleType.AGE, minAgeMonth, severity, null);
    }

    private IngredientRule cautionRule(Long ruleId, RuleType ruleType, Severity severity) {
        return buildRule(ruleId, ruleType, null, severity, "500mg");
    }

    private IngredientRule buildRule(Long ruleId, RuleType ruleType, Integer minAgeMonth, Severity severity, String thresholdValue) {
        Ingredient ingredient =
                Ingredient.builder().name("성분").type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", INGREDIENT_ID);
        IngredientRule rule = IngredientRule.builder()
                .ingredient(ingredient)
                .ruleType(ruleType)
                .minAgeMonth(minAgeMonth)
                .thresholdValue(thresholdValue)
                .severity(severity)
                .description("설명")
                .build();
        ReflectionTestUtils.setField(rule, "id", ruleId);
        return rule;
    }
}
