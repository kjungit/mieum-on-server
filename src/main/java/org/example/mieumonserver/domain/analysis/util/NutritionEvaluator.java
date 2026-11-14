package org.example.mieumonserver.domain.analysis.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.mieumonserver.domain.analysis.dto.response.NutritionFindingResponse;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;

/**
 * 영양 임계치 평가. 규칙 평가는 테스트 가능한 단위로 쪼갠다는 domain/analysis/CLAUDE.md 방침에
 * 따라 {@code AnalysisService}에서 분리했고, 상태가 없어 정적 메서드로 둔다.
 *
 * <p><b>분모가 맞지 않으면 평가하지 않는다.</b> 제품 영양정보가 100g 기준인지 1회 제공량 기준인지에
 * 따라 같은 숫자의 의미가 달라진다 — 맞지 않는 임계치를 억지로 비교하느니 그 항목은 판정하지 않는
 * 쪽이 맞다. 알레르기 안전이 핵심인 서비스에서 틀린 '괜찮음'보다 틀린 '주의'가 더 해롭지는 않지만,
 * 근거 없는 판정은 분석 결과 전체의 신뢰를 깎는다.
 *
 * <p>푸드QR로 임포트한 제품은 영양정보가 총 내용량당(PER_TOTAL) 기준이다. 총 내용량이 g/ml로 있으면
 * {@code 값 × 100 / 총 내용량}으로 100g당 값을 유도해 PER_100G 임계치와 비교한다 — 분모가 같은 단위라
 * 환산이 정확하다. 이걸 하지 않으면 36개월 이상(성인 포함) 임계치는 PER_100G/PER_SERVING뿐이라 푸드QR
 * 제품 전부가 "평가 못 함"이 된다(출시 전 점검에서 발견). PER_SERVING은 1회 제공량을 알 수 없어 유도하지 않는다.
 *
 * <p><b>같은 영양소는 finding을 하나만 낸다.</b> 같은 근거(WHO 이유보충식 모델 등)를 분모가
 * 다른 두 임계치(PER_100KCAL/PER_100G)로 함께 시드해둔 경우, 두 분모 모두에 해당하는 제품은
 * 둘 다 넘겨서 같은 영양소에 대해 중복된 주의 문구가 뜰 수 있다 — 더 심각한(높은 severity) 쪽만
 * 남긴다. {@code NutritionThresholdRepository}가 이미 같은 취지로 나이 구간 경계가 겹치지 않게
 * 막아둔 것과 같은 원칙이다.
 */
public final class NutritionEvaluator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private static final MathContext RATIO_PRECISION = new MathContext(6, RoundingMode.HALF_UP);

    private NutritionEvaluator() {}

    public static List<NutritionFindingResponse> evaluate(
            NutritionResponse nutrition, int ageMonths, List<NutritionThreshold> thresholds) {
        if (nutrition == null) {
            return List.of();
        }
        Map<Nutrient, NutritionFindingResponse> findingsByNutrient = new LinkedHashMap<>();
        for (NutritionThreshold threshold : thresholds) {
            if (!threshold.appliesTo(ageMonths)) {
                continue;
            }
            BigDecimal measured = measure(nutrition, threshold.getNutrient(), threshold.getBasis());
            if (measured == null || measured.compareTo(threshold.getThresholdValue()) <= 0) {
                continue;
            }
            NutritionFindingResponse finding = new NutritionFindingResponse(
                    threshold.getNutrient(),
                    threshold.getBasis(),
                    measured,
                    threshold.getThresholdValue(),
                    threshold.getSeverity(),
                    threshold.getDescription(),
                    threshold.getSourceOrg(),
                    threshold.getSourceTitle(),
                    threshold.getSourceUrl());
            findingsByNutrient.merge(threshold.getNutrient(), finding, NutritionEvaluator::moreSevere);
        }
        return List.copyOf(findingsByNutrient.values());
    }

    /**
     * 실제로 임계치와 비교한 영양소. finding이 없다는 것만으로는 "기준 이하"인지 "비교할 수 없었다"(값 없음,
     * 분모 불일치, 열량 0, 월령에 맞는 임계치 없음)인지 알 수 없다 — 화면이 비교 못 한 항목을 "괜찮다"고
     * 보여주지 않도록 {@link #evaluate}와 같은 적용·측정 규칙으로 따로 알려준다.
     */
    public static List<Nutrient> evaluatedNutrients(
            NutritionResponse nutrition, int ageMonths, List<NutritionThreshold> thresholds) {
        if (nutrition == null) {
            return List.of();
        }
        Set<Nutrient> evaluated = EnumSet.noneOf(Nutrient.class);
        for (NutritionThreshold threshold : thresholds) {
            if (threshold.appliesTo(ageMonths)
                    && measure(nutrition, threshold.getNutrient(), threshold.getBasis()) != null) {
                evaluated.add(threshold.getNutrient());
            }
        }
        return List.copyOf(evaluated);
    }

    private static NutritionFindingResponse moreSevere(NutritionFindingResponse a, NutritionFindingResponse b) {
        return b.severity().ordinal() > a.severity().ordinal() ? b : a;
    }

    /** 비교할 수 없으면(값 없음 / 분모 불일치 / 열량 0) null을 돌려주고 호출부가 그 항목을 건너뛴다. */
    private static BigDecimal measure(NutritionResponse nutrition, Nutrient nutrient, ThresholdBasis basis) {
        BigDecimal amount = amountOf(nutrition, nutrient);
        if (amount == null) {
            return null;
        }
        return switch (basis) {
            case PER_100KCAL -> perHundredKcal(amount, nutrition.calories());
            case PER_100G -> perHundredGrams(amount, nutrition);
            case PER_SERVING -> nutrition.basis() == NutritionBasis.PER_SERVING ? amount : null;
        };
    }

    private static BigDecimal amountOf(NutritionResponse nutrition, Nutrient nutrient) {
        return switch (nutrient) {
            case SODIUM -> nutrition.sodium();
            case SUGAR -> nutrition.sugar();
        };
    }

    /** 100g 기준 표기는 그대로, 총 내용량(g/ml) 기준 표기는 100g당으로 환산한다. 그 밖에는 비교하지 않는다. */
    private static BigDecimal perHundredGrams(BigDecimal amount, NutritionResponse nutrition) {
        if (nutrition.basis() == NutritionBasis.PER_100G) {
            return amount;
        }
        if (nutrition.basis() == NutritionBasis.PER_TOTAL
                && nutrition.totalContent() != null
                && nutrition.totalContent().signum() > 0
                && isGramOrMilliliter(nutrition.totalContentUnit())) {
            return amount.multiply(HUNDRED).divide(nutrition.totalContent(), RATIO_PRECISION);
        }
        return null;
    }

    /** 푸드QR은 단위를 "g"/"ml"로 준다. 밀도를 모르니 ml은 g과 같다고 본다(음료는 거의 1). */
    private static boolean isGramOrMilliliter(String unit) {
        if (unit == null) {
            return false;
        }
        String normalized = unit.trim().toLowerCase();
        return normalized.equals("g") || normalized.equals("ml") || normalized.equals("㎖") || normalized.equals("㎖");
    }

    /**
     * 영양성분/열량 비율이라 제품 표기가 100g 기준이든 1회 제공량 기준이든 같은 값이 나온다 —
     * 분자와 분모가 같은 기준으로 표기돼 있기 때문이다.
     */
    private static BigDecimal perHundredKcal(BigDecimal amount, Integer calories) {
        if (calories == null || calories <= 0) {
            return null;
        }
        return amount.multiply(HUNDRED).divide(BigDecimal.valueOf(calories), RATIO_PRECISION);
    }
}
