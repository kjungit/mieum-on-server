package org.example.mieumonserver.domain.analysis.service;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.analysis.AnalysisDisclaimer;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AllergyFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.CautionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.EvidenceResponse;
import org.example.mieumonserver.domain.analysis.dto.response.IngredientAgeFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.NutritionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.ParentCautionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.ScanAnalysisResponse;
import org.example.mieumonserver.domain.analysis.util.NutritionEvaluator;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;
import org.example.mieumonserver.domain.child.service.ChildAllergyService;
import org.example.mieumonserver.domain.child.service.ChildCautionIngredientService;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.domain.ingredient.repository.NutritionThresholdRepository;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanItemResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.entity.MatchStatus;
import org.example.mieumonserver.domain.ocr.service.RawIngredientScanService;
import org.example.mieumonserver.domain.product.dto.response.ProductDetailResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * child/ingredient/product 세 도메인을 조합하는 유일한 지점 (domain/analysis/CLAUDE.md). 아이와 제품은
 * 각 도메인의 공개 Service 메서드로 가져오고, 규칙·근거·영양 임계치는 이 엔진이 평가하는 입력 그
 * 자체라 ingredient 도메인의 Repository에서 직접 배치 조회한다.
 *
 * <p>아이에 대한 입력(프로필·알레르기·보호자 지정 주의 성분·영양 임계치)은 {@link ChildContext}로 한 번만 읽는다 —
 * compare/alternatives가 제품마다 같은 아이를 다시 조회하지 않게 하기 위해서다.
 */
@Service
@Transactional(readOnly = true)
public class AnalysisService {

    private static final Set<RuleType> CAUTION_RULE_TYPES =
            EnumSet.of(RuleType.SODIUM, RuleType.SUGAR, RuleType.CAFFEINE, RuleType.ADDITIVE);
    private static final int MIN_COMPARE_SIZE = 2;
    private static final int MAX_COMPARE_SIZE = 5;
    private static final int MAX_CANDIDATE_SCAN = 20;
    private static final int MAX_ALTERNATIVES = 5;

    private final ChildService childService;
    private final ChildAllergyService childAllergyService;
    private final ChildCautionIngredientService childCautionIngredientService;
    private final ProductService productService;
    private final RawIngredientScanService rawIngredientScanService;
    private final IngredientRuleRepository ingredientRuleRepository;
    private final AnalysisEvidenceRepository analysisEvidenceRepository;
    private final NutritionThresholdRepository nutritionThresholdRepository;

    public AnalysisService(
            ChildService childService,
            ChildAllergyService childAllergyService,
            ChildCautionIngredientService childCautionIngredientService,
            ProductService productService,
            RawIngredientScanService rawIngredientScanService,
            IngredientRuleRepository ingredientRuleRepository,
            AnalysisEvidenceRepository analysisEvidenceRepository,
            NutritionThresholdRepository nutritionThresholdRepository) {
        this.childService = childService;
        this.childAllergyService = childAllergyService;
        this.childCautionIngredientService = childCautionIngredientService;
        this.productService = productService;
        this.rawIngredientScanService = rawIngredientScanService;
        this.ingredientRuleRepository = ingredientRuleRepository;
        this.analysisEvidenceRepository = analysisEvidenceRepository;
        this.nutritionThresholdRepository = nutritionThresholdRepository;
    }

    public AnalysisResponse analyze(Long userId, Long childId, Long productId) {
        return evaluate(loadChildContext(userId, childId), productService.getDetail(productId));
    }

    /**
     * 원재료 촬영 결과를 제품 분석과 같은 규칙으로 판정한다 (기능정의서 v2 §8). 스캔은 본인 것만
     * 분석할 수 있고({@code getScan}이 소유권을 확인한다), 스캔을 찍을 때 고른 아이와 다른 아이 기준으로도
     * 분석할 수 있다 — 같은 원재료를 형제 각각의 알레르기로 확인하는 경우다.
     *
     * <p>매칭되지 않은 원재료는 버리지 않고 {@code unmatchedTexts}로 돌려주며, 하나라도 있으면
     * {@code needsReview}다(기획서 v1 §11.1 이슈#5, 알레르기 안전 최우선 원칙). OCR이 원재료를 하나도
     * 분리하지 못한 스캔(흐릿한 사진 등)도 {@code needsReview}다 — 판정할 원재료가 없다는 건 "안전하다"가
     * 아니라 "확인하지 못했다"는 뜻이다.
     */
    public ScanAnalysisResponse analyzeScan(Long userId, Long childId, Long scanId) {
        RawIngredientScanResponse scan = rawIngredientScanService.getScan(userId, scanId);
        ChildContext context = loadChildContext(userId, childId);

        Map<Long, String> ingredientNames = new LinkedHashMap<>();
        List<String> unmatchedTexts = new ArrayList<>();
        for (RawIngredientScanItemResponse item : scan.items()) {
            if (item.matchStatus() == MatchStatus.MATCHED && item.ingredientId() != null) {
                ingredientNames.putIfAbsent(item.ingredientId(), item.ingredientName());
            } else {
                unmatchedTexts.add(item.rawText());
            }
        }

        IngredientFindings findings = evaluateIngredients(context, ingredientNames);
        AgeAnalysisResponse age =
                new AgeAnalysisResponse(context.child().ageMonths(), null, false, findings.ageFindings());
        Severity overallGrade = computeOverallGrade(false, findings, List.of());

        return new ScanAnalysisResponse(
                scan.id(),
                context.child().name(),
                overallGrade,
                !findings.allergyNeedsReview().isEmpty() || !unmatchedTexts.isEmpty() || scan.items().isEmpty(),
                age,
                findings.allergyWarnings(),
                findings.allergyNeedsReview(),
                findings.cautionFindings(),
                findings.parentCautionFindings(),
                unmatchedTexts,
                AnalysisDisclaimer.SHORT);
    }

    private ChildContext loadChildContext(Long userId, Long childId) {
        ChildResponse child = childService.getChild(userId, childId);
        Map<Long, AllergyStatus> allergies = childAllergyService.getAllergies(userId, childId).stream()
                .collect(Collectors.toMap(ChildAllergyResponse::ingredientId, ChildAllergyResponse::status));
        Set<Long> parentCautionIngredientIds = childCautionIngredientService.list(userId, childId).stream()
                .map(ChildCautionIngredientResponse::ingredientId)
                .collect(Collectors.toSet());
        return new ChildContext(
                child,
                allergies,
                parentCautionIngredientIds,
                () -> nutritionThresholdRepository.findApplicable(child.ageMonths()));
    }

    private AnalysisResponse evaluate(ChildContext context, ProductDetailResponse product) {
        ChildResponse child = context.child();
        // 제품 원재료 표시 순서를 유지해야 finding도 같은 순서로 나온다.
        Map<Long, String> ingredientNames = product.ingredients().stream()
                .collect(Collectors.toMap(
                        ProductIngredientResponse::ingredientId,
                        ProductIngredientResponse::ingredientName,
                        (first, second) -> first,
                        LinkedHashMap::new));

        IngredientFindings findings = evaluateIngredients(context, ingredientNames);
        boolean manufacturerWarning =
                product.recommendedAgeMonth() != null && child.ageMonths() < product.recommendedAgeMonth();
        AgeAnalysisResponse age = new AgeAnalysisResponse(
                child.ageMonths(), product.recommendedAgeMonth(), manufacturerWarning, findings.ageFindings());
        List<NutritionFindingResponse> nutritionFindings = evaluateNutrition(product, context);
        List<Nutrient> evaluatedNutrients = product.nutrition() == null
                ? List.of()
                : NutritionEvaluator.evaluatedNutrients(
                        product.nutrition(), child.ageMonths(), context.nutritionThresholds());

        Severity overallGrade = computeOverallGrade(manufacturerWarning, findings, nutritionFindings);

        return new AnalysisResponse(
                product.name(),
                child.name(),
                context.child().relation(), overallGrade,
                !findings.allergyNeedsReview().isEmpty(),
                age,
                findings.allergyWarnings(),
                findings.allergyNeedsReview(),
                findings.cautionFindings(),
                findings.parentCautionFindings(),
                nutritionFindings,
                evaluatedNutrients,
                product.nutrition(),
                AnalysisDisclaimer.SHORT);
    }

    /** 원재료 목록만으로 판정하는 부분 — 제품 분석과 스캔 분석이 공유한다. */
    private IngredientFindings evaluateIngredients(ChildContext context, Map<Long, String> ingredientNames) {
        List<Long> ingredientIds = List.copyOf(ingredientNames.keySet());
        List<IngredientRule> rules =
                ingredientIds.isEmpty() ? List.of() : ingredientRuleRepository.findAllByIngredient_IdIn(ingredientIds);
        Map<Long, List<EvidenceResponse>> evidencesByRuleId = fetchEvidencesByRuleId(rules);

        List<AllergyFindingResponse> allergyWarnings = new ArrayList<>();
        List<AllergyFindingResponse> allergyNeedsReview = new ArrayList<>();
        evaluateAllergy(rules, context.allergies(), ingredientNames, evidencesByRuleId, allergyWarnings, allergyNeedsReview);

        return new IngredientFindings(
                evaluateAgeRules(rules, context.child(), ingredientNames, evidencesByRuleId),
                allergyWarnings,
                allergyNeedsReview,
                evaluateCaution(rules, ingredientNames, evidencesByRuleId),
                evaluateParentCaution(context.parentCautionIngredientIds(), ingredientNames));
    }

    /**
     * "더 좋다"는 자동 판정은 기획서(11장)가 명시한 대로 비교 기준이 아직 정의되지 않아 다루지
     * 않는다 — 제품별 구조화된 분석 결과를 나란히 반환하고, 판단은 프론트/사용자에게 맡긴다.
     */
    public List<AnalysisResponse> compare(Long userId, Long childId, List<Long> productIds) {
        List<Long> distinctProductIds = new ArrayList<>(new LinkedHashSet<>(productIds));
        if (distinctProductIds.size() < MIN_COMPARE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "비교할 제품은 2개 이상 선택해야 합니다.");
        }
        if (distinctProductIds.size() > MAX_COMPARE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "한 번에 비교할 수 있는 제품은 최대 5개입니다.");
        }
        ChildContext context = loadChildContext(userId, childId);
        return distinctProductIds.stream()
                .map(productId -> evaluate(context, productService.getDetail(productId)))
                .toList();
    }

    /**
     * "안전하다"는 GREEN이면서 needsReview(알레르기 UNKNOWN)도 아닌 경우로 보수적으로 정의한다 —
     * 애매한 제품은 추천하지 않는다(기획서의 알레르기 안전 최우선 원칙). 카테고리 후보를
     * MAX_CANDIDATE_SCAN개까지만 조회하고, 안전 판정이 MAX_ALTERNATIVES개 모이면 더 평가하지 않는다.
     */
    public List<ProductSummaryResponse> recommendAlternatives(Long userId, Long childId, Long productId) {
        ChildContext context = loadChildContext(userId, childId);
        ProductDetailResponse triggerProduct = productService.getDetail(productId);
        if (triggerProduct.category() == null) {
            return List.of();
        }

        List<Long> candidateIds =
                productService.findSameCategoryProductIds(triggerProduct.category(), productId, MAX_CANDIDATE_SCAN);
        List<Long> safeProductIds = new ArrayList<>();
        for (Long candidateId : candidateIds) {
            if (safeProductIds.size() >= MAX_ALTERNATIVES) {
                break;
            }
            AnalysisResponse candidateAnalysis = evaluate(context, productService.getDetail(candidateId));
            if (candidateAnalysis.overallGrade() == Severity.GREEN && !candidateAnalysis.needsReview()) {
                safeProductIds.add(candidateId);
            }
        }
        return productService.getSummaries(safeProductIds);
    }

    private Map<Long, List<EvidenceResponse>> fetchEvidencesByRuleId(List<IngredientRule> rules) {
        if (rules.isEmpty()) {
            return Map.of();
        }
        List<Long> ruleIds = rules.stream().map(IngredientRule::getId).toList();
        return analysisEvidenceRepository.findAllByIngredientRule_IdIn(ruleIds).stream()
                .collect(Collectors.groupingBy(
                        evidence -> evidence.getIngredientRule().getId(),
                        Collectors.mapping(EvidenceResponse::from, Collectors.toList())));
    }

    /**
     * 판정 기준은 "제품에 든 성분 ∩ 아이가 알레르기(HAS/UNKNOWN)로 등록한 성분"이다. ALLERGY 규칙이 있는
     * 성분만 보면, 법정 알레르기 유발 성분 밖의 성분(예: 특정 과일)에 보호자가 알레르기를 등록해도 경고가
     * 누락된다. 규칙은 근거 문서를 붙이는 데만 쓴다 — 규칙이 없으면 근거 없이 경고한다.
     */
    private void evaluateAllergy(
            List<IngredientRule> rules,
            Map<Long, AllergyStatus> childAllergies,
            Map<Long, String> ingredientNames,
            Map<Long, List<EvidenceResponse>> evidencesByRuleId,
            List<AllergyFindingResponse> warnings,
            List<AllergyFindingResponse> needsReview) {
        Map<Long, List<EvidenceResponse>> evidencesByIngredientId = new HashMap<>();
        for (IngredientRule rule : rules) {
            if (rule.getRuleType() == RuleType.ALLERGY) {
                evidencesByIngredientId
                        .computeIfAbsent(rule.getIngredient().getId(), id -> new ArrayList<>())
                        .addAll(evidencesByRuleId.getOrDefault(rule.getId(), List.of()));
            }
        }
        for (Map.Entry<Long, String> ingredient : ingredientNames.entrySet()) {
            AllergyStatus status = childAllergies.get(ingredient.getKey());
            if (status != AllergyStatus.HAS && status != AllergyStatus.UNKNOWN) {
                continue;
            }
            AllergyFindingResponse finding = new AllergyFindingResponse(
                    ingredient.getKey(),
                    ingredient.getValue(),
                    evidencesByIngredientId.getOrDefault(ingredient.getKey(), List.of()));
            if (status == AllergyStatus.HAS) {
                warnings.add(finding);
            } else {
                needsReview.add(finding);
            }
        }
    }

    private List<IngredientAgeFindingResponse> evaluateAgeRules(
            List<IngredientRule> rules,
            ChildResponse child,
            Map<Long, String> ingredientNames,
            Map<Long, List<EvidenceResponse>> evidencesByRuleId) {
        return rules.stream()
                .filter(rule -> rule.getRuleType() == RuleType.AGE)
                .filter(rule -> rule.getMinAgeMonth() != null && child.ageMonths() < rule.getMinAgeMonth())
                .map(rule -> new IngredientAgeFindingResponse(
                        rule.getIngredient().getId(),
                        ingredientNames.get(rule.getIngredient().getId()),
                        rule.getMinAgeMonth(),
                        rule.getSeverity(),
                        evidencesByRuleId.getOrDefault(rule.getId(), List.of())))
                .toList();
    }

    private List<CautionFindingResponse> evaluateCaution(
            List<IngredientRule> rules,
            Map<Long, String> ingredientNames,
            Map<Long, List<EvidenceResponse>> evidencesByRuleId) {
        return rules.stream()
                .filter(rule -> CAUTION_RULE_TYPES.contains(rule.getRuleType()))
                .map(rule -> new CautionFindingResponse(
                        rule.getIngredient().getId(),
                        ingredientNames.get(rule.getIngredient().getId()),
                        rule.getRuleType(),
                        rule.getSeverity(),
                        rule.getThresholdValue(),
                        rule.getDescription(),
                        evidencesByRuleId.getOrDefault(rule.getId(), List.of())))
                .toList();
    }

    private List<ParentCautionFindingResponse> evaluateParentCaution(
            Set<Long> parentCautionIngredientIds, Map<Long, String> ingredientNames) {
        return ingredientNames.entrySet().stream()
                .filter(ingredient -> parentCautionIngredientIds.contains(ingredient.getKey()))
                .map(ingredient -> new ParentCautionFindingResponse(ingredient.getKey(), ingredient.getValue()))
                .toList();
    }

    /**
     * 나트륨/당류는 원재료 목록이 아니라 제품 영양성분 수치로 판정하므로 규칙(IngredientRule)이
     * 아니라 별도의 임계치 테이블을 쓴다. 영양정보가 없는 제품은 평가 대상이 아니다.
     */
    private List<NutritionFindingResponse> evaluateNutrition(ProductDetailResponse product, ChildContext context) {
        if (product.nutrition() == null) {
            return List.of();
        }
        return NutritionEvaluator.evaluate(
                product.nutrition(), context.child().ageMonths(), context.nutritionThresholds());
    }

    /**
     * 제조사 권장연령 미달과 알레르기(HAS)는 무조건 RED다. 보호자 지정 주의 성분은 근거 문서가 없는
     * 보호자 판단이라 RED로 올리지 않고 최소 YELLOW로만 반영한다.
     */
    private Severity computeOverallGrade(
            boolean manufacturerWarning, IngredientFindings findings, List<NutritionFindingResponse> nutritionFindings) {
        if (manufacturerWarning || !findings.allergyWarnings().isEmpty()) {
            return Severity.RED;
        }
        List<Severity> ruleSeverities = new ArrayList<>();
        findings.ageFindings().forEach(finding -> ruleSeverities.add(finding.severity()));
        findings.cautionFindings().forEach(finding -> ruleSeverities.add(finding.severity()));
        nutritionFindings.forEach(finding -> ruleSeverities.add(finding.severity()));
        if (!findings.parentCautionFindings().isEmpty()) {
            ruleSeverities.add(Severity.YELLOW);
        }

        if (ruleSeverities.contains(Severity.RED)) {
            return Severity.RED;
        }
        return ruleSeverities.contains(Severity.YELLOW) ? Severity.YELLOW : Severity.GREEN;
    }

    private record IngredientFindings(
            List<IngredientAgeFindingResponse> ageFindings,
            List<AllergyFindingResponse> allergyWarnings,
            List<AllergyFindingResponse> allergyNeedsReview,
            List<CautionFindingResponse> cautionFindings,
            List<ParentCautionFindingResponse> parentCautionFindings) {}

    /**
     * 한 요청 안에서 아이 기준 입력을 재사용한다. 영양 임계치는 월령으로만 정해져 제품마다 다시
     * 조회할 이유가 없지만, 영양정보 있는 제품이 하나도 없으면 아예 조회하지 않도록 처음 필요할 때
     * 한 번만 읽는다.
     */
    private static final class ChildContext {

        private final ChildResponse child;
        private final Map<Long, AllergyStatus> allergies;
        private final Set<Long> parentCautionIngredientIds;
        private final Supplier<List<NutritionThreshold>> thresholdLoader;
        private List<NutritionThreshold> nutritionThresholds;

        private ChildContext(
                ChildResponse child,
                Map<Long, AllergyStatus> allergies,
                Set<Long> parentCautionIngredientIds,
                Supplier<List<NutritionThreshold>> thresholdLoader) {
            this.child = child;
            this.allergies = allergies;
            this.parentCautionIngredientIds = parentCautionIngredientIds;
            this.thresholdLoader = thresholdLoader;
        }

        ChildResponse child() {
            return child;
        }

        Map<Long, AllergyStatus> allergies() {
            return allergies;
        }

        Set<Long> parentCautionIngredientIds() {
            return parentCautionIngredientIds;
        }

        List<NutritionThreshold> nutritionThresholds() {
            if (nutritionThresholds == null) {
                nutritionThresholds = thresholdLoader.get();
            }
            return nutritionThresholds;
        }
    }
}
