package org.example.mieumonserver.domain.ingredient.service;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.NutritionThresholdUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.NutritionThresholdResponse;
import org.example.mieumonserver.domain.ingredient.entity.NutritionThreshold;
import org.example.mieumonserver.domain.ingredient.repository.NutritionThresholdRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NutritionThresholdService {

    private final NutritionThresholdRepository nutritionThresholdRepository;

    public NutritionThresholdService(NutritionThresholdRepository nutritionThresholdRepository) {
        this.nutritionThresholdRepository = nutritionThresholdRepository;
    }

    public List<NutritionThresholdResponse> list() {
        return nutritionThresholdRepository.findAllByOrderByMinAgeMonthAscNutrientAscBasisAsc().stream()
                .map(NutritionThresholdResponse::from)
                .toList();
    }

    @Transactional
    public NutritionThresholdResponse update(Long thresholdId, NutritionThresholdUpdateRequest request) {
        NutritionThreshold threshold = nutritionThresholdRepository
                .findById(thresholdId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "영양 임계치를 찾을 수 없습니다."));
        threshold.updateThreshold(request.thresholdValue(), request.severity(), request.description());
        return NutritionThresholdResponse.from(threshold);
    }
}
