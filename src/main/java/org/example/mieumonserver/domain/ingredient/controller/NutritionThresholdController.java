package org.example.mieumonserver.domain.ingredient.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.NutritionThresholdUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.NutritionThresholdResponse;
import org.example.mieumonserver.domain.ingredient.service.NutritionThresholdService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 임계치는 조회만 열어두고 수정은 ADMIN으로 막는다(SecurityConfig) — 분석 결과의 근거이므로
 * 일반 사용자가 바꿀 수 있으면 '주의' 판정이 조용히 사라질 수 있다. 조회를 여는 이유는 사용자가
 * 어떤 기준으로 판정됐는지 확인할 수 있어야 하기 때문이다(기능정의서 v2 §6.4).
 *
 * <p>생성/삭제는 열지 않는다. 임계치는 출처가 있는 고시/권고를 옮긴 것이라 마이그레이션으로
 * 추가하고, 운영 중 손대는 값은 임계치·등급·설명뿐이다.
 */
@RestController
public class NutritionThresholdController {

    private final NutritionThresholdService nutritionThresholdService;

    public NutritionThresholdController(NutritionThresholdService nutritionThresholdService) {
        this.nutritionThresholdService = nutritionThresholdService;
    }

    @GetMapping("/api/nutrition-thresholds")
    public ResponseEntity<ApiResponse<List<NutritionThresholdResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(nutritionThresholdService.list()));
    }

    @PutMapping("/api/nutrition-thresholds/{thresholdId}")
    public ResponseEntity<ApiResponse<NutritionThresholdResponse>> update(
            @PathVariable Long thresholdId, @Valid @RequestBody NutritionThresholdUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(nutritionThresholdService.update(thresholdId, request)));
    }
}
