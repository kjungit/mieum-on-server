package org.example.mieumonserver.domain.child.service;

import java.util.List;
import org.example.mieumonserver.domain.child.dto.request.ChildRegisterRequest;
import org.example.mieumonserver.domain.child.dto.request.ChildUpdateRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.child.util.AgeCalculator;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChildService {

    private final ChildRepository childRepository;
    private final ChildAllergyRepository childAllergyRepository;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;

    public ChildService(
            ChildRepository childRepository,
            ChildAllergyRepository childAllergyRepository,
            ChildCautionIngredientRepository childCautionIngredientRepository) {
        this.childRepository = childRepository;
        this.childAllergyRepository = childAllergyRepository;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
    }

    @Transactional
    public ChildResponse register(Long userId, ChildRegisterRequest request) {
        Child child = Child.builder()
                .userId(userId)
                .name(request.name())
                .birthDate(request.birthDate())
                .gender(request.gender())
                .build();
        return toResponse(childRepository.save(child));
    }

    public List<ChildResponse> getMyChildren(Long userId) {
        return childRepository.findAllByUserId(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    public ChildResponse getChild(Long userId, Long childId) {
        return toResponse(getOwnedChild(userId, childId));
    }

    @Transactional
    public ChildResponse update(Long userId, Long childId, ChildUpdateRequest request) {
        Child child = getOwnedChild(userId, childId);
        child.updateProfile(request.name(), request.birthDate(), request.gender());
        return toResponse(child);
    }

    @Transactional
    public void delete(Long userId, Long childId) {
        Child child = getOwnedChild(userId, childId);
        childAllergyRepository.deleteAllByChild(child);
        childCautionIngredientRepository.deleteAllByChild(child);
        childRepository.delete(child);
    }

    Child getOwnedChild(Long userId, Long childId) {
        Child child = childRepository
                .findById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "아이를 찾을 수 없습니다."));
        if (!child.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "아이를 찾을 수 없습니다.");
        }
        return child;
    }

    private ChildResponse toResponse(Child child) {
        return ChildResponse.from(child, AgeCalculator.calculateAgeMonths(child.getBirthDate()));
    }
}
