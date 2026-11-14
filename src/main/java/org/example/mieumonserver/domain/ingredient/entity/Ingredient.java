package org.example.mieumonserver.domain.ingredient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.mieumonserver.global.common.BaseCreatedAtEntity;

/**
 * 성분 마스터 데이터. 제품보다 장기적인 핵심 자산이며 여러 제품에서 재사용된다 — 기획서 v1 4장.
 */
@Entity
@Table(name = "ingredients")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ingredient extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private IngredientType type;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Builder
    private Ingredient(String name, IngredientType type, String description) {
        this.name = name;
        this.type = type;
        this.description = description;
    }

    public void update(String name, IngredientType type, String description) {
        this.name = name;
        this.type = type;
        this.description = description;
    }
}
