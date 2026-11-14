package org.example.mieumonserver.domain.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 제품과 1:1, product_id를 그대로 PK로 공유한다. basis는 PER_100G/PER_SERVING/PER_TOTAL —
 * 푸드QR API 실측 결과 기준이 "총 내용량당"으로 내려와 PER_TOTAL을 추가했다 (기획서 v1
 * §11.3). PER_TOTAL일 때는 totalContent/totalContentUnit 없이는 수치(예: 235kcal)가
 * 해석 불가능하므로 반드시 함께 저장한다.
 */
@Entity
@Table(name = "nutritions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Nutrition {

    @Id
    @Column(name = "product_id")
    private Long productId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "product_id")
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(name = "basis", nullable = false, length = 20)
    private NutritionBasis basis;

    @Column(name = "calories")
    private Integer calories;

    @Column(name = "carbohydrate", precision = 8, scale = 2)
    private BigDecimal carbohydrate;

    @Column(name = "sugar", precision = 8, scale = 2)
    private BigDecimal sugar;

    @Column(name = "protein", precision = 8, scale = 2)
    private BigDecimal protein;

    @Column(name = "fat", precision = 8, scale = 2)
    private BigDecimal fat;

    @Column(name = "sodium", precision = 8, scale = 2)
    private BigDecimal sodium;

    @Column(name = "total_content", precision = 8, scale = 2)
    private BigDecimal totalContent;

    @Column(name = "total_content_unit", length = 10)
    private String totalContentUnit;

    @Builder
    private Nutrition(
            Product product,
            NutritionBasis basis,
            Integer calories,
            BigDecimal carbohydrate,
            BigDecimal sugar,
            BigDecimal protein,
            BigDecimal fat,
            BigDecimal sodium,
            BigDecimal totalContent,
            String totalContentUnit) {
        this.product = product;
        this.basis = basis;
        this.calories = calories;
        this.carbohydrate = carbohydrate;
        this.sugar = sugar;
        this.protein = protein;
        this.fat = fat;
        this.sodium = sodium;
        this.totalContent = totalContent;
        this.totalContentUnit = totalContentUnit;
    }

    /**
     * 관리자 수동 입력(API 계약: {@code NutritionUpsertRequest})으로 값을 덮어쓴다. 이 경로는
     * total_content/total_content_unit을 애초에 받지 않으므로(수동 입력은 항상 PER_100G/
     * PER_SERVING 기준), 여기서 항상 null로 비운다 — 그러지 않으면 푸드QR로 먼저 들어온
     * PER_TOTAL 값이 그대로 남아 새 basis와 짝이 안 맞는 total_content가 응답에 계속 노출된다.
     */
    public void updateValues(
            NutritionBasis basis,
            Integer calories,
            BigDecimal carbohydrate,
            BigDecimal sugar,
            BigDecimal protein,
            BigDecimal fat,
            BigDecimal sodium) {
        this.basis = basis;
        this.calories = calories;
        this.carbohydrate = carbohydrate;
        this.sugar = sugar;
        this.protein = protein;
        this.fat = fat;
        this.sodium = sodium;
        this.totalContent = null;
        this.totalContentUnit = null;
    }
}
