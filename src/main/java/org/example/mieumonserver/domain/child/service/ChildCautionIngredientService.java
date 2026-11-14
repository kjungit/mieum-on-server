package org.example.mieumonserver.domain.child.service;

import java.util.List;
import java.util.Map;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildCautionIngredient;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChildCautionIngredientService {

    private final ChildService childService;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;
    private final IngredientService ingredientService;

    public ChildCautionIngredientService(
            ChildService childService,
            ChildCautionIngredientRepository childCautionIngredientRepository,
            IngredientService ingredientService) {
        this.childService = childService;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
        this.ingredientService = ingredientService;
    }

    @Transactional
    public ChildCautionIngredientResponse add(Long userId, Long childId, Long ingredientId) {
        Child child = childService.getOwnedChild(userId, childId);
        IngredientSummaryResponse ingredient = ingredientService.getSummary(ingredientId);
        if (childCautionIngredientRepository.existsByChildAndIngredientId(child, ingredientId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 주의 성분입니다.");
        }
        ChildCautionIngredient saved = childCautionIngredientRepository.save(
                ChildCautionIngredient.builder().child(child).ingredientId(ingredientId).build());
        return new ChildCautionIngredientResponse(saved.getId(), ingredient.id(), ingredient.name(), saved.getCreatedAt());
    }

    @Transactional
    public void remove(Long userId, Long childId, Long ingredientId) {
        Child child = childService.getOwnedChild(userId, childId);
        ChildCautionIngredient cautionIngredient = childCautionIngredientRepository
                .findByChildAndIngredientId(child, ingredientId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "주의 성분을 찾을 수 없습니다."));
        childCautionIngredientRepository.delete(cautionIngredient);
    }

    public List<ChildCautionIngredientResponse> list(Long userId, Long childId) {
        Child child = childService.getOwnedChild(userId, childId);
        List<ChildCautionIngredient> cautionIngredients = childCautionIngredientRepository.findAllByChild(child);

        List<Long> ingredientIds =
                cautionIngredients.stream().map(ChildCautionIngredient::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientService.getNamesByIds(ingredientIds);

        return cautionIngredients.stream()
                .map(item -> new ChildCautionIngredientResponse(
                        item.getId(), item.getIngredientId(), ingredientNames.get(item.getIngredientId()), item.getCreatedAt()))
                .toList();
    }
}
