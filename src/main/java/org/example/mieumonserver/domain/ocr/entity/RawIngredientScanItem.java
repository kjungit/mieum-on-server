package org.example.mieumonserver.domain.ocr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * 스캔 1건에서 분리된 원재료 표기 1개당 매칭 결과. 매칭 실패해도 삭제하지 않고
 * match_status=UNMATCHED, ingredient_id=null로 남겨 "확인 필요"로 노출한다
 * — 기획서 v1 §11.1 이슈#5.
 */
@Entity
@Table(name = "raw_ingredient_scan_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawIngredientScanItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "raw_ingredient_scan_id", nullable = false)
    private RawIngredientScan rawIngredientScan;

    @Column(name = "raw_text", nullable = false)
    private String rawText;

    @Column(name = "ingredient_id")
    private Long ingredientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 20)
    private MatchStatus matchStatus;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Builder
    private RawIngredientScanItem(
            RawIngredientScan rawIngredientScan, String rawText, Long ingredientId, Integer displayOrder) {
        this.rawIngredientScan = rawIngredientScan;
        this.rawText = rawText;
        this.ingredientId = ingredientId;
        this.matchStatus = ingredientId != null ? MatchStatus.MATCHED : MatchStatus.UNMATCHED;
        this.displayOrder = displayOrder;
    }

    public void matchIngredient(Long ingredientId) {
        this.ingredientId = ingredientId;
        this.matchStatus = MatchStatus.MATCHED;
    }
}
