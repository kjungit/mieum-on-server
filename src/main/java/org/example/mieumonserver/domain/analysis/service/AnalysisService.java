package org.example.mieumonserver.domain.analysis.service;

import java.util.ArrayList;
import java.util.EnumSet;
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
import org.example.mieumonserver.domain.analysis.util.NutritionEvaluator;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;
import org.example.mieumonserver.domain.child.service.ChildAllergyService;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.RuleType;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.domain.ingredient.repository.NutritionThresholdRepository;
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
 * <p>아이에 대한 입력(프로필·알레르기·영양 임계치)은 {@link ChildContext}로 한 번만 읽는다 —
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
    private final ProductService productService;
    private final IngredientRuleRepository ingredientRuleRepository;
    private final AnalysisEvidenceRepository analysisEvidenceRepository;
    private final NutritionThresholdRepository nutritionThresholdRepository;

    public AnalysisService(
            ChildService childService,
            ChildAllergyService childAllergyService,
            ProductService productService,
            IngredientRuleRepository ingredientRuleRepository,
            AnalysisEvidenceRepository analysisEvidenceRepository,
            NutritionThresholdRepository nutritionThresholdRepository) {
        this.childService = childService;
        this.childAllergyService = childAllergyService;
        this.productService = productService;
        this.ingredientRuleRepository = ingredientRuleRepository;
        this.analysisEvidenceRepository = analysisEvidenceRepository;
        this.nutritionThresholdRepository = nutritionThresholdRepository;
    }

    public AnalysisResponse analyze(Long userId, Long childId, Long productId) {
        return evaluate(loadChildContext(userId, childId), productService.getDetail(productId));
    }

    private ChildContext loadChildContext(Long userId, Long childId) {
        ChildResponse child = childService.getChild(userId, childId);
        Map<Long, AllergyStatus> allergies = childAllergyService.getAllergies(userId, childId).stream()
                .collect(Collectors.toMap(ChildAllergyResponse::ingredientId, ChildAllergyResponse::status));
        return new ChildContext(child, allergies, () -> nutritionThresholdRepository.findApplicable(child.ageMonths()));
    }

    private AnalysisResponse evaluate(ChildContext context, ProductDetailResponse product) {
        ChildResponse child = context.child();
        Map<Long, AllergyStatus> childAllergies = context.allergies();

        Map<Long, String> ingredientNames = product.ingredients().stream()
                .collect(Collectors.toMap(ProductIngredientResponse::ingredientId, ProductIngredientResponse::ingredientName));
        List<Long> ingredientIds = List.copyOf(ingredientNames.keySet());
        List<IngredientRule> rules =
                ingredientIds.isEmpty() ? List.of() : ingredientRuleRepository.findAllByIngredient_IdIn(ingredientIds);
        Map<Long, List<EvidenceResponse>> evidencesByRuleId = fetchEvidencesByRuleId(rules);

        List<AllergyFindingResponse> allergyWarnings = new ArrayList<>();
        List<AllergyFindingResponse> allergyNeedsReview = new ArrayList<>();
        evaluateAllergy(rules, childAllergies, ingredientNames, evidencesByRuleId, allergyWarnings, allergyNeedsReview);

        AgeAnalysisResponse age = evaluateAge(rules, child, product, ingredientNames, evidencesByRuleId);
        List<CautionFindingResponse> cautionFindings = evaluateCaution(rules, ingredientNames, evidencesByRuleId);
        List<NutritionFindingResponse> nutritionFindings = evaluateNutrition(product, context);

        Severity overallGrade = computeOverallGrade(age, allergyWarnings, cautionFindings, nutritionFindings);

        return new AnalysisResponse(
                product.name(),
                child.name(),
                overallGrade,
                !allergyNeedsReview.isEmpty(),
                age,
                allergyWarnings,
                allergyNeedsReview,
                cautionFindings,
                nutritionFindings,
                product.nutrition(),
                AnalysisDisclaimer.SHORT);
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

    private void evaluateAllergy(
            List<IngredientRule> rules,
            Map<Long, AllergyStatus> childAllergies,
            Map<Long, String> ingredientNames,
            Map<Long, List<EvidenceResponse>> evidencesByRuleId,
            List<AllergyFindingResponse> warnings,
            List<AllergyFindingResponse> needsReview) {
        for (IngredientRule rule : rules) {
            if (rule.getRuleType() != RuleType.ALLERGY) {
                continue;
            }
            Long ingredientId = rule.getIngredient().getId();
            AllergyStatus status = childAllergies.get(ingredientId);
            AllergyFindingResponse finding = new AllergyFindingResponse(
                    ingredientId, ingredientNames.get(ingredientId), evidencesByRuleId.getOrDefault(rule.getId(), List.of()));
            if (status == AllergyStatus.HAS) {
                warnings.add(finding);
            } else if (status == AllergyStatus.UNKNOWN) {
                needsReview.add(finding);
            }
        }
    }

    private AgeAnalysisResponse evaluateAge(
            List<IngredientRule> rules,
            ChildResponse child,
            ProductDetailResponse product,
            Map<Long, String> ingredientNames,
            Map<Long, List<EvidenceResponse>> evidencesByRuleId) {
        List<IngredientAgeFindingResponse> findings = rules.stream()
                .filter(rule -> rule.getRuleType() == RuleType.AGE)
                .filter(rule -> rule.getMinAgeMonth() != null && child.ageMonths() < rule.getMinAgeMonth())
                .map(rule -> new IngredientAgeFindingResponse(
                        rule.getIngredient().getId(),
                        ingredientNames.get(rule.getIngredient().getId()),
                        rule.getMinAgeMonth(),
                        rule.getSeverity(),
                        evidencesByRuleId.getOrDefault(rule.getId(), List.of())))
                .toList();
        boolean manufacturerWarning =
                product.recommendedAgeMonth() != null && child.ageMonths() < product.recommendedAgeMonth();
        return new AgeAnalysisResponse(child.ageMonths(), product.recommendedAgeMonth(), manufacturerWarning, findings);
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

    private Severity computeOverallGrade(
            AgeAnalysisResponse age,
            List<AllergyFindingResponse> allergyWarnings,
            List<CautionFindingResponse> cautionFindings,
            List<NutritionFindingResponse> nutritionFindings) {
        if (age.manufacturerWarning() || !allergyWarnings.isEmpty()) {
            return Severity.RED;
        }
        List<Severity> ruleSeverities = new ArrayList<>();
        age.ingredientFindings().forEach(finding -> ruleSeverities.add(finding.severity()));
        cautionFindings.forEach(finding -> ruleSeverities.add(finding.severity()));
        nutritionFindings.forEach(finding -> ruleSeverities.add(finding.severity()));

        if (ruleSeverities.contains(Severity.RED)) {
            return Severity.RED;
        }
        return ruleSeverities.contains(Severity.YELLOW) ? Severity.YELLOW : Severity.GREEN;
    }

    /**
     * 한 요청 안에서 아이 기준 입력을 재사용한다. 영양 임계치는 월령으로만 정해져 제품마다 다시
     * 조회할 이유가 없지만, 영양정보 있는 제품이 하나도 없으면 아예 조회하지 않도록 처음 필요할 때
     * 한 번만 읽는다.
     */
    private static final class ChildContext {

        private final ChildResponse child;
        private final Map<Long, AllergyStatus> allergies;
        private final Supplier<List<NutritionThreshold>> thresholdLoader;
        private List<NutritionThreshold> nutritionThresholds;

        private ChildContext(
                ChildResponse child,
                Map<Long, AllergyStatus> allergies,
                Supplier<List<NutritionThreshold>> thresholdLoader) {
            this.child = child;
            this.allergies = allergies;
            this.thresholdLoader = thresholdLoader;
        }

        ChildResponse child() {
            return child;
        }

        Map<Long, AllergyStatus> allergies() {
            return allergies;
        }

        List<NutritionThreshold> nutritionThresholds() {
            if (nutritionThresholds == null) {
                nutritionThresholds = thresholdLoader.get();
            }
            return nutritionThresholds;
        }
    }
}
