package org.example.mieumonserver.domain.ingredient.service;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientAliasResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientDetailResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class IngredientService {

    private final IngredientRepository ingredientRepository;
    private final IngredientAliasRepository ingredientAliasRepository;

    public IngredientService(
            IngredientRepository ingredientRepository, IngredientAliasRepository ingredientAliasRepository) {
        this.ingredientRepository = ingredientRepository;
        this.ingredientAliasRepository = ingredientAliasRepository;
    }

    @Transactional
    public IngredientSummaryResponse create(IngredientCreateRequest request) {
        if (ingredientRepository.existsByName(request.name())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 성분명입니다.");
        }
        Ingredient ingredient = Ingredient.builder()
                .name(request.name())
                .type(request.type())
                .description(request.description())
                .build();
        return IngredientSummaryResponse.from(ingredientRepository.save(ingredient));
    }

    public List<IngredientSummaryResponse> list(String name) {
        List<Ingredient> ingredients = (name == null || name.isBlank())
                ? ingredientRepository.findAll()
                : ingredientRepository.findAllByNameContainingIgnoreCase(name);
        return ingredients.stream().map(IngredientSummaryResponse::from).toList();
    }

    public IngredientDetailResponse getDetail(Long ingredientId) {
        Ingredient ingredient = getIngredient(ingredientId);
        List<IngredientAliasResponse> aliases = ingredientAliasRepository.findAllByIngredient(ingredient).stream()
                .map(IngredientAliasResponse::from)
                .toList();
        return IngredientDetailResponse.from(ingredient, aliases);
    }

    @Transactional
    public IngredientDetailResponse update(Long ingredientId, IngredientUpdateRequest request) {
        Ingredient ingredient = getIngredient(ingredientId);
        if (!ingredient.getName().equals(request.name()) && ingredientRepository.existsByName(request.name())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 성분명입니다.");
        }
        ingredient.update(request.name(), request.type(), request.description());
        List<IngredientAliasResponse> aliases = ingredientAliasRepository.findAllByIngredient(ingredient).stream()
                .map(IngredientAliasResponse::from)
                .toList();
        return IngredientDetailResponse.from(ingredient, aliases);
    }

    Ingredient getIngredient(Long ingredientId) {
        return ingredientRepository
                .findById(ingredientId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "성분을 찾을 수 없습니다."));
    }
}
