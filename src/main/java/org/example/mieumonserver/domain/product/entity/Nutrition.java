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
 * 제품과 1:1, product_id를 그대로 PK로 공유한다. basis(PER_100G/PER_SERVING) 실제 값은 식약처
 * Open API 데이터 확인 전까지 확정하지 않는다 — 기획서 v1 §11.3.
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

    @Builder
    private Nutrition(
            Product product,
            NutritionBasis basis,
            Integer calories,
            BigDecimal carbohydrate,
            BigDecimal sugar,
            BigDecimal protein,
            BigDecimal fat,
            BigDecimal sodium) {
        this.product = product;
        this.basis = basis;
        this.calories = calories;
        this.carbohydrate = carbohydrate;
        this.sugar = sugar;
        this.protein = protein;
        this.fat = fat;
        this.sodium = sodium;
    }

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
    }
}
