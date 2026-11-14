package org.example.mieumonserver.domain.product.dto.response;

import java.math.BigDecimal;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;

public record NutritionResponse(
        NutritionBasis basis,
        Integer calories,
        BigDecimal carbohydrate,
        BigDecimal sugar,
        BigDecimal protein,
        BigDecimal fat,
        BigDecimal sodium,
        BigDecimal totalContent,
        String totalContentUnit) {

    public static NutritionResponse from(Nutrition nutrition) {
        return new NutritionResponse(
                nutrition.getBasis(),
                nutrition.getCalories(),
                nutrition.getCarbohydrate(),
                nutrition.getSugar(),
                nutrition.getProtein(),
                nutrition.getFat(),
                nutrition.getSodium(),
                nutrition.getTotalContent(),
                nutrition.getTotalContentUnit());
    }
}
