package org.example.mieumonserver.global.foodqr;

import java.time.LocalDate;

/**
 * 푸드QR 목록(F001)의 한 행. 제품명 검색에 필요한 기본정보만 담는다 — 원재료·영양·알레르기는
 * {@link FoodQrClient#findByBarcode}로 따로 받는다. {@code barcode}는 푸드QR이 주는 그대로(좌측 0 패딩 14자리)다.
 */
public record FoodQrCatalogItem(
        String barcode, String name, String manufacturer, String category, LocalDate lastModifiedOn) {}
