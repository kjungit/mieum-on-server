package org.example.mieumonserver.domain.ingredient.entity;

/**
 * 수치 임계치로 평가하는 영양성분. {@code nutritions} 컬럼과 1:1로 대응하며 단위도 그쪽을
 * 따른다 — SODIUM은 mg, SUGAR는 g다.
 */
public enum Nutrient {
    SODIUM,
    SUGAR
}
