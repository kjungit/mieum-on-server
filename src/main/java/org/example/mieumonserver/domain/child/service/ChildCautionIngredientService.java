package org.example.mieumonserver.domain.child.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildCautionIngredient;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChildCautionIngredientService {

    private final ChildService childService;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;
    private final IngredientRepository ingredientRepository;

    public ChildCautionIngredientService(
            ChildService childService,
            ChildCautionIngredientRepository childCautionIngredientRepository,
            IngredientRepository ingredientRepository) {
        this.childService = childService;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
        this.ingredientRepository = ingredientRepository;
    }

    @Transactional
    public ChildCautionIngredientResponse add(Long userId, Long childId, Long ingredientId) {
        Child child = childService.getOwnedChild(userId, childId);
        Ingredient ingredient = ingredientRepository
                .findById(ingredientId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "성분을 찾을 수 없습니다."));
        if (childCautionIngredientRepository.existsByChildAndIngredientId(child, ingredientId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 주의 성분입니다.");
        }
        ChildCautionIngredient saved = childCautionIngredientRepository.save(
                ChildCautionIngredient.builder().child(child).ingredientId(ingredientId).build());
        return new ChildCautionIngredientResponse(saved.getId(), ingredient.getId(), ingredient.getName(), saved.getCreatedAt());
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
        Map<Long, String> ingredientNames = ingredientRepository.findAllById(ingredientIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));

        return cautionIngredients.stream()
                .map(item -> new ChildCautionIngredientResponse(
                        item.getId(), item.getIngredientId(), ingredientNames.get(item.getIngredientId()), item.getCreatedAt()))
                .toList();
    }
}
