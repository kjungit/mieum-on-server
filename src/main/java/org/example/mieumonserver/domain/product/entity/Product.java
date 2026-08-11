package org.example.mieumonserver.domain.product.entity;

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
            Integer recommendedAgeMonth) {
        this.barcode = barcode;
        this.name = name;
        this.manufacturer = manufacturer;
        this.brand = brand;
        this.category = category;
        this.imageUrl = imageUrl;
        this.source = source;
        this.externalId = externalId;
        this.recommendedAgeMonth = recommendedAgeMonth;
    }

    public void update(
            String barcode,
            String name,
            String manufacturer,
            String brand,
            String category,
            String imageUrl,
            Integer recommendedAgeMonth) {
        this.barcode = barcode;
        this.name = name;
        this.manufacturer = manufacturer;
        this.brand = brand;
        this.category = category;
        this.imageUrl = imageUrl;
        this.recommendedAgeMonth = recommendedAgeMonth;
    }
}
