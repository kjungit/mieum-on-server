package org.example.mieumonserver.domain.product.entity;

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
import org.example.mieumonserver.global.common.BaseEntity;

/**
 * barcode는 nullable — 소분 판매/자가제조 등 바코드 없는 제품이 존재할 수 있다. Postgres unique
 * 제약은 NULL을 서로 다른 값으로 취급하므로 barcode가 없는 제품이 여러 개 있어도 제약에 걸리지
 * 않는다. 그 경우 (name, manufacturer) 조합으로 식별한다 — 기획서 v1 §11.1 이슈#7.
 */
@Entity
@Table(name = "products")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "barcode", unique = true)
    private String barcode;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "manufacturer", nullable = false)
    private String manufacturer;

    @Column(name = "brand")
    private String brand;

    @Column(name = "category")
    private String category;

    @Column(name = "image_url")
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private ProductSource source;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "recommended_age_month")
    private Integer recommendedAgeMonth;

    /** 푸드QR의 최종 수정일. 카탈로그 동기화가 이 값보다 새로 바뀐 제품만 다시 받는다. 직접 등록한 제품은 null이다. */
    @Column(name = "external_modified_on")
    private LocalDate externalModifiedOn;

    @Builder
    private Product(
            String barcode,
            String name,
            String manufacturer,
            String brand,
            String category,
            String imageUrl,
            ProductSource source,
            String externalId,
            Integer recommendedAgeMonth,
            LocalDate externalModifiedOn) {
        this.barcode = normalizeBarcode(barcode);
        this.name = name;
        this.manufacturer = manufacturer;
        this.brand = brand;
        this.category = category;
        this.imageUrl = imageUrl;
        this.source = source;
        this.externalId = externalId;
        this.recommendedAgeMonth = recommendedAgeMonth;
        this.externalModifiedOn = externalModifiedOn;
    }

    /**
     * 바코드를 한 가지 형태로 맞춘다. 숫자로만 된 바코드는 앞의 0을 뗀다 — 푸드QR은 GTIN-14로 0을 채워
     * 주고({@code 08801045121086}) 스캐너는 EAN-13({@code 8801045121086})을 준다. GS1 바코드는 앞에 0을
     * 채워도 같은 상품이라, 이렇게 맞춰야 같은 제품이 두 행으로 들어가지 않는다. 빈 값은 null(바코드 없음)이다.
     */
    public static String normalizeBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }
        String trimmed = barcode.trim();
        if (!trimmed.chars().allMatch(Character::isDigit)) {
            return trimmed;
        }
        String stripped = trimmed.replaceFirst("^0+", "");
        return stripped.isEmpty() ? trimmed : stripped;
    }

    /** 푸드QR에서 다시 받은 기본정보로 덮어쓴다. 바코드·브랜드·이미지·권장 월령은 푸드QR이 주지 않아 그대로 둔다. */
    public void refreshFromFoodQr(
            String name, String manufacturer, String category, String externalId, LocalDate externalModifiedOn) {
        this.name = name;
        this.manufacturer = manufacturer;
        this.category = category;
        this.externalId = externalId;
        this.externalModifiedOn = externalModifiedOn;
    }

    public void update(
            String barcode,
            String name,
            String manufacturer,
            String brand,
            String category,
            String imageUrl,
            Integer recommendedAgeMonth) {
        this.barcode = normalizeBarcode(barcode);
        this.name = name;
        this.manufacturer = manufacturer;
        this.brand = brand;
        this.category = category;
        this.imageUrl = imageUrl;
        this.recommendedAgeMonth = recommendedAgeMonth;
    }
}
