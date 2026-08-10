package org.example.mieumonserver.domain.child.entity;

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
import org.example.mieumonserver.global.common.BaseCreatedAtEntity;

/**
 * 부모가 직접 지정하는 주의 성분. P1~P2 — MVP 구현 우선순위 낮음 (기능정의서 v2 4.3).
 */
@Entity
@Table(
        name = "child_caution_ingredients",
        uniqueConstraints = @UniqueConstraint(columnNames = {"child_id", "ingredient_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChildCautionIngredient extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "child_id", nullable = false)
    private Child child;

    @Column(name = "ingredient_id", nullable = false)
    private Long ingredientId;

    @Builder
    private ChildCautionIngredient(Child child, Long ingredientId) {
        this.child = child;
        this.ingredientId = ingredientId;
    }
}
