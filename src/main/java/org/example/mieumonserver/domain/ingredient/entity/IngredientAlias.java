package org.example.mieumonserver.domain.ingredient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 성분명 동의어(alias). 예: MSG = L-글루탐산나트륨 = 글루탐산나트륨. OCR 매칭(domain/ocr)에서 사용한다.
 */
@Entity
@Table(name = "ingredient_aliases")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IngredientAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Column(name = "alias_name", nullable = false, unique = true)
    private String aliasName;

    @Builder
    private IngredientAlias(Ingredient ingredient, String aliasName) {
        this.ingredient = ingredient;
        this.aliasName = aliasName;
    }
}
