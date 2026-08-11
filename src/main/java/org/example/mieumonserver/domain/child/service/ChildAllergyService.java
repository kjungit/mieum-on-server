package org.example.mieumonserver.domain.child.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.child.dto.request.AllergyRegisterRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildAllergy;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChildAllergyService {

    private final ChildService childService;
    private final ChildAllergyRepository childAllergyRepository;
    private final IngredientRepository ingredientRepository;

    public ChildAllergyService(
            ChildService childService,
            ChildAllergyRepository childAllergyRepository,
            IngredientRepository ingredientRepository) {
        this.childService = childService;
        this.childAllergyRepository = childAllergyRepository;
        this.ingredientRepository = ingredientRepository;
    }

    @Transactional
    public ChildAllergyResponse upsert(Long userId, Long childId, Long ingredientId, AllergyRegisterRequest request) {
        Child child = childService.getOwnedChild(userId, childId);
        Ingredient ingredient = ingredientRepository
                .findById(ingredientId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "성분을 찾을 수 없습니다."));

        ChildAllergy allergy = childAllergyRepository
                .findByChildAndIngredientId(child, ingredientId)
                .map(existing -> {
                    existing.changeStatus(request.status());
                    return existing;
                })
                .orElseGet(() -> childAllergyRepository.save(ChildAllergy.builder()
                        .child(child)
                        .ingredientId(ingredientId)
                        .status(request.status())
                        .build()));

        return new ChildAllergyResponse(ingredient.getId(), ingredient.getName(), allergy.getStatus());
    }

    public List<ChildAllergyResponse> getAllergies(Long userId, Long childId) {
        Child child = childService.getOwnedChild(userId, childId);
        List<ChildAllergy> allergies = childAllergyRepository.findAllByChild(child);

        List<Long> ingredientIds = allergies.stream().map(ChildAllergy::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientRepository.findAllById(ingredientIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));

        return allergies.stream()
                .map(allergy -> new ChildAllergyResponse(
                        allergy.getIngredientId(),
                        ingredientNames.get(allergy.getIngredientId()),
                        allergy.getStatus()))
                .toList();
    }
}
