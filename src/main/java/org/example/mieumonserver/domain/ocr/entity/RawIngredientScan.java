package org.example.mieumonserver.domain.ocr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * 원재료 촬영 1건. 이미지 자체는 저장하지 않고 오브젝트 스토리지 URL만 저장한다.
 */
@Entity
@Table(name = "raw_ingredient_scans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawIngredientScan extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "child_id")
    private Long childId;

    @Column(name = "image_url", nullable = false)
    private String imageUrl;

    @Column(name = "ocr_raw_text", columnDefinition = "text")
    private String ocrRawText;

    @Column(name = "matched_product_id")
    private Long matchedProductId;

    @Builder
    private RawIngredientScan(Long userId, Long childId, String imageUrl, String ocrRawText) {
        this.userId = userId;
        this.childId = childId;
        this.imageUrl = imageUrl;
        this.ocrRawText = ocrRawText;
    }

    public void matchProduct(Long productId) {
        this.matchedProductId = productId;
    }
}
