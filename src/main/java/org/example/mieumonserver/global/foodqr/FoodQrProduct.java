package org.example.mieumonserver.global.foodqr;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 푸드QR 조회 결과. {@code totalContent}/{@code totalContentUnit}은 영양표시 기준이
 * "총 내용량당"으로만 내려오기 때문에 함께 저장해야 수치(예: 235kcal)가 해석 가능하다 —
 * {@code domain/product/CLAUDE.md} 참고. {@code lastModifiedOn}은 푸드QR의 최종 수정일로, 카탈로그 동기화가
 * 바뀐 제품만 다시 받는 데 쓴다(없으면 null).
 */
public record FoodQrProduct(
        String name,
        String manufacturer,
        String category,
        String externalId,
        String rawIngredientText,
        List<String> allergens,
        List<FoodQrNutrient> nutrients,
        BigDecimal totalContent,
        String totalContentUnit,
        LocalDate lastModifiedOn) {}
