package org.example.mieumonserver.domain.activity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.mieumonserver.global.common.BaseCreatedAtEntity;

/**
 * P2 — 세 activity 테이블 중 우선순위가 가장 낮다. domain/activity/CLAUDE.md 참고.
 * productId는 nullable — 원재료 촬영 기반 기록(제품 DB에 없는 식품)도 가능하다.
 */
@Entity
@Table(name = "intake_records")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IntakeRecord extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "child_id", nullable = false)
    private Long childId;

    @Column(name = "product_id")
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 20)
    private MealType mealType;

    @Column(name = "recorded_date", nullable = false)
    private LocalDate recordedDate;

    @Builder
    private IntakeRecord(Long childId, Long productId, MealType mealType, LocalDate recordedDate) {
        this.childId = childId;
        this.productId = productId;
        this.mealType = mealType;
        this.recordedDate = recordedDate;
    }
}
