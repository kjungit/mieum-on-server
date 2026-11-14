package org.example.mieumonserver.domain.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "product_ingredients",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "ingredient_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "ingredient_id", nullable = false)
    private Long ingredientId;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Builder
    private ProductIngredient(Product product, Long ingredientId, Integer displayOrder) {
        this.product = product;
        this.ingredientId = ingredientId;
        this.displayOrder = displayOrder;
    }
}
