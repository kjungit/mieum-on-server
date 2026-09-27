package org.example.mieumonserver.domain.child.service;

import java.util.List;
import java.util.Map;
import org.example.mieumonserver.domain.child.dto.request.AllergyRegisterRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildAllergy;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChildAllergyService {

    private final ChildService childService;
    private final ChildAllergyRepository childAllergyRepository;
    private final IngredientService ingredientService;

    public ChildAllergyService(
            ChildService childService,
            ChildAllergyRepository childAllergyRepository,
            IngredientService ingredientService) {
        this.childService = childService;
        this.childAllergyRepository = childAllergyRepository;
        this.ingredientService = ingredientService;
    }

    @Transactional
    public ChildAllergyResponse upsert(Long userId, Long childId, Long ingredientId, AllergyRegisterRequest request) {
        Child child = childService.getOwnedChild(userId, childId);
        IngredientSummaryResponse ingredient = ingredientService.getSummary(ingredientId);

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

        return new ChildAllergyResponse(ingredient.id(), ingredient.name(), allergy.getStatus());
    }

    public List<ChildAllergyResponse> getAllergies(Long userId, Long childId) {
        Child child = childService.getOwnedChild(userId, childId);
        List<ChildAllergy> allergies = childAllergyRepository.findAllByChild(child);

        List<Long> ingredientIds = allergies.stream().map(ChildAllergy::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientService.getNamesByIds(ingredientIds);

        return allergies.stream()
                .map(allergy -> new ChildAllergyResponse(
                        allergy.getIngredientId(),
                        ingredientNames.get(allergy.getIngredientId()),
                        allergy.getStatus()))
                .toList();
    }
}
