package org.example.mieumonserver.domain.analysis.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.NutritionFindingResponse;
import org.example.mieumonserver.domain.ingredient.entity.Nutrient;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.domain.ingredient.entity.ThresholdBasis;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;
import org.junit.jupiter.api.Test;

class NutritionEvaluatorTest {

    private static final int AGE_12_MONTHS = 12;

    @Test
    void 임계치를_넘으면_주의로_잡는다() {
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(80), null);

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(nutrition, AGE_12_MONTHS, List.of(sodiumPer100g(50)));

        assertThat(findings).hasSize(1);
        assertThat(findings.getFirst().nutrient()).isEqualTo(Nutrient.SODIUM);
        assertThat(findings.getFirst().measuredValue()).isEqualByComparingTo("80");
        assertThat(findings.getFirst().thresholdValue()).isEqualByComparingTo("50");
    }

    @Test
    void 임계치와_같으면_주의로_잡지_않는다() {
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(50), null);

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(nutrition, AGE_12_MONTHS, List.of(sodiumPer100g(50)));

        assertThat(findings).isEmpty();
    }

    @Test
    void 임계치보다_조금만_낮아도_주의로_잡지_않는다() {
        NutritionResponse nutrition = per100g(60, new BigDecimal("49.99"), null);

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(nutrition, AGE_12_MONTHS, List.of(sodiumPer100g(50)));

        assertThat(findings).isEmpty();
    }

    @Test
    void 분모가_다르면_비교하지_않는다() {
        // 1회 제공량 기준으로 표기된 제품에 100g 기준 임계치를 그대로 대면 틀린 판정이 나온다.
        NutritionResponse perServing = new NutritionResponse(
                NutritionBasis.PER_SERVING, 60, null, null, null, null, BigDecimal.valueOf(500), null, null);

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(perServing, AGE_12_MONTHS, List.of(sodiumPer100g(50)));

        assertThat(findings).isEmpty();
    }

    @Test
    void 열량_대비_임계치는_제품_표기_기준과_무관하게_계산된다() {
        NutritionThreshold threshold = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100KCAL, 0, 36, 50);
        NutritionResponse per100g = per100g(400, BigDecimal.valueOf(240), null);
        NutritionResponse perServing = new NutritionResponse(
                NutritionBasis.PER_SERVING, 400, null, null, null, null, BigDecimal.valueOf(240), null, null);

        // 240mg / 400kcal → 100kcal당 60mg
        assertThat(NutritionEvaluator.evaluate(per100g, AGE_12_MONTHS, List.of(threshold)))
                .hasSize(1);
        assertThat(NutritionEvaluator.evaluate(perServing, AGE_12_MONTHS, List.of(threshold)))
                .hasSize(1);
    }

    @Test
    void 열량이_없으면_열량_대비_임계치를_건너뛴다() {
        NutritionThreshold threshold = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100KCAL, 0, 36, 50);
        NutritionResponse noCalories = per100g(null, BigDecimal.valueOf(240), null);
        NutritionResponse zeroCalories = per100g(0, BigDecimal.valueOf(240), null);

        assertThat(NutritionEvaluator.evaluate(noCalories, AGE_12_MONTHS, List.of(threshold)))
                .isEmpty();
        assertThat(NutritionEvaluator.evaluate(zeroCalories, AGE_12_MONTHS, List.of(threshold)))
                .isEmpty();
    }

    @Test
    void 해당_영양성분_값이_없으면_건너뛴다() {
        NutritionResponse noSodium = per100g(60, null, BigDecimal.valueOf(10));

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(noSodium, AGE_12_MONTHS, List.of(sodiumPer100g(50)));

        assertThat(findings).isEmpty();
    }

    @Test
    void 적용_연령_구간의_상한은_포함하지_않는다() {
        // [0, 36) 구간이므로 36개월은 다음 구간에서 평가돼야 한다 — 경계에서 두 구간이 겹치면
        // 같은 영양소가 두 번 잡힌다.
        NutritionThreshold under36 = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100G, 0, 36, 50);
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(80), null);

        assertThat(NutritionEvaluator.evaluate(nutrition, 35, List.of(under36))).hasSize(1);
        assertThat(NutritionEvaluator.evaluate(nutrition, 36, List.of(under36))).isEmpty();
    }

    @Test
    void 상한이_없는_임계치는_나이가_많아도_적용된다() {
        NutritionThreshold from36 = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100G, 36, null, 50);
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(80), null);

        assertThat(NutritionEvaluator.evaluate(nutrition, 120, List.of(from36))).hasSize(1);
    }

    @Test
    void 영양정보가_없는_제품은_평가하지_않는다() {
        assertThat(NutritionEvaluator.evaluate(null, AGE_12_MONTHS, List.of(sodiumPer100g(50))))
                .isEmpty();
    }

    /**
     * V8 시드 데이터가 SODIUM에 PER_100KCAL/PER_100G 임계치를 같은 WHO 근거로 나란히 둔 것처럼,
     * 같은 영양소가 서로 다른 분모의 임계치 두 개에 동시에 걸리는 경우를 재현한다 — 중복 문구
     * 없이 finding 하나만 나와야 한다.
     */
    @Test
    void 같은_영양소가_서로_다른_임계치_둘에_걸려도_finding은_하나만_낸다() {
        NutritionThreshold perKcal = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100KCAL, 0, 36, 50);
        NutritionThreshold perG = threshold(Nutrient.SODIUM, ThresholdBasis.PER_100G, 0, 36, 50);
        NutritionResponse nutrition = per100g(100, BigDecimal.valueOf(80), null);

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(nutrition, AGE_12_MONTHS, List.of(perKcal, perG));

        assertThat(findings).hasSize(1);
        assertThat(findings.getFirst().nutrient()).isEqualTo(Nutrient.SODIUM);
    }

    @Test
    void 당류도_같은_방식으로_평가한다() {
        NutritionThreshold sugar = threshold(Nutrient.SUGAR, ThresholdBasis.PER_100KCAL, 0, 36, 3.75);
        // 당류 5g / 100kcal → 100kcal당 5g
        NutritionResponse nutrition = per100g(100, null, BigDecimal.valueOf(5));

        List<NutritionFindingResponse> findings = NutritionEvaluator.evaluate(nutrition, AGE_12_MONTHS, List.of(sugar));

        assertThat(findings).hasSize(1);
        assertThat(findings.getFirst().nutrient()).isEqualTo(Nutrient.SUGAR);
    }

    /**
     * finding이 없다는 것만으로는 "기준 이하"와 "비교 못 함"을 구분할 수 없다 — 화면이 비교 못 한 항목을
     * "괜찮다"고 보여주지 않도록 실제로 비교한 영양소를 따로 돌려준다.
     */
    @Test
    void 기준_이하여도_비교했으면_평가한_영양소에_들어간다() {
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(10), null);

        assertThat(NutritionEvaluator.evaluatedNutrients(nutrition, AGE_12_MONTHS, List.of(sodiumPer100g(50))))
                .containsExactly(Nutrient.SODIUM);
    }

    @Test
    void 총_내용량_기준_표기는_100g당으로_환산해_비교한다() {
        // 200g 제품에 나트륨 1,500mg → 100g당 750mg. 푸드QR 제품은 전부 이 표기라, 환산하지 않으면 성인 임계치가 한 건도 안 걸린다.
        NutritionResponse perTotal = new NutritionResponse(
                NutritionBasis.PER_TOTAL, null, null, null, null, null, BigDecimal.valueOf(1500), BigDecimal.valueOf(200), "g");

        List<NutritionFindingResponse> findings =
                NutritionEvaluator.evaluate(perTotal, AGE_12_MONTHS, List.of(sodiumPer100g(600)));

        assertThat(findings).hasSize(1);
        assertThat(findings.get(0).measuredValue()).isEqualByComparingTo("750");
        assertThat(NutritionEvaluator.evaluatedNutrients(perTotal, AGE_12_MONTHS, List.of(sodiumPer100g(600))))
                .containsExactly(Nutrient.SODIUM);
    }

    @Test
    void 총_내용량_단위가_g_ml이_아니거나_0이면_환산하지_않는다() {
        NutritionResponse perPiece = new NutritionResponse(
                NutritionBasis.PER_TOTAL, null, null, null, null, null, BigDecimal.valueOf(1500), BigDecimal.valueOf(2), "개");
        NutritionResponse zero = new NutritionResponse(
                NutritionBasis.PER_TOTAL, null, null, null, null, null, BigDecimal.valueOf(1500), BigDecimal.ZERO, "g");

        assertThat(NutritionEvaluator.evaluatedNutrients(perPiece, AGE_12_MONTHS, List.of(sodiumPer100g(600)))).isEmpty();
        assertThat(NutritionEvaluator.evaluatedNutrients(zero, AGE_12_MONTHS, List.of(sodiumPer100g(600)))).isEmpty();
    }

    @Test
    void 총_내용량_기준_표기는_1회_제공량_임계치와는_비교하지_않는다() {
        NutritionResponse perTotal = new NutritionResponse(
                NutritionBasis.PER_TOTAL, null, null, null, null, null, BigDecimal.valueOf(1500), BigDecimal.valueOf(200), "g");
        NutritionThreshold perServing = threshold(Nutrient.SODIUM, ThresholdBasis.PER_SERVING, 0, 36, 600);

        assertThat(NutritionEvaluator.evaluatedNutrients(perTotal, AGE_12_MONTHS, List.of(perServing))).isEmpty();
    }

    @Test
    void 값이_없거나_열량이_0이면_평가한_영양소에_들어가지_않는다() {
        NutritionThreshold sugarPerKcal = threshold(Nutrient.SUGAR, ThresholdBasis.PER_100KCAL, 0, 36, 3.75);

        assertThat(NutritionEvaluator.evaluatedNutrients(
                        per100g(60, BigDecimal.valueOf(10), null), AGE_12_MONTHS, List.of(sugarPerKcal)))
                .isEmpty();
        assertThat(NutritionEvaluator.evaluatedNutrients(
                        per100g(0, null, BigDecimal.ONE), AGE_12_MONTHS, List.of(sugarPerKcal)))
                .isEmpty();
    }

    @Test
    void 월령에_맞는_임계치가_없으면_평가한_영양소에_들어가지_않는다() {
        NutritionResponse nutrition = per100g(60, BigDecimal.valueOf(10), null);

        assertThat(NutritionEvaluator.evaluatedNutrients(nutrition, 40, List.of(sodiumPer100g(50)))).isEmpty();
    }

    @Test
    void 영양정보가_없으면_평가한_영양소도_없다() {
        assertThat(NutritionEvaluator.evaluatedNutrients(null, AGE_12_MONTHS, List.of(sodiumPer100g(50)))).isEmpty();
    }

    private NutritionResponse per100g(Integer calories, BigDecimal sodium, BigDecimal sugar) {
        return new NutritionResponse(NutritionBasis.PER_100G, calories, null, sugar, null, null, sodium, null, null);
    }

    private NutritionThreshold sodiumPer100g(double value) {
        return threshold(Nutrient.SODIUM, ThresholdBasis.PER_100G, 0, 36, value);
    }

    private NutritionThreshold threshold(
            Nutrient nutrient, ThresholdBasis basis, Integer minAgeMonth, Integer maxAgeMonth, double value) {
        return NutritionThreshold.builder()
                .nutrient(nutrient)
                .basis(basis)
                .minAgeMonth(minAgeMonth)
                .maxAgeMonth(maxAgeMonth)
                .thresholdValue(BigDecimal.valueOf(value))
                .severity(Severity.YELLOW)
                .sourceOrg("WHO Regional Office for Europe")
                .sourceTitle("Ending inappropriate promotion of commercially available complementary foods (2019)")
                .sourceUrl("https://example.org")
                .description("기준을 넘었습니다.")
                .build();
    }
}
