package org.example.mieumonserver.domain.ingredient.service;

import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientAliasCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientAliasResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class IngredientAliasService {

    private final IngredientService ingredientService;
    private final IngredientAliasRepository ingredientAliasRepository;

    public IngredientAliasService(
            IngredientService ingredientService, IngredientAliasRepository ingredientAliasRepository) {
        this.ingredientService = ingredientService;
        this.ingredientAliasRepository = ingredientAliasRepository;
    }

    @Transactional
    public IngredientAliasResponse add(Long ingredientId, IngredientAliasCreateRequest request) {
        Ingredient ingredient = ingredientService.getIngredient(ingredientId);
        if (ingredientAliasRepository.existsByAliasName(request.aliasName())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 동의어입니다.");
        }
        IngredientAlias alias = IngredientAlias.builder()
                .ingredient(ingredient)
                .aliasName(request.aliasName())
                .build();
        return IngredientAliasResponse.from(ingredientAliasRepository.save(alias));
    }

    public List<IngredientAliasResponse> list(Long ingredientId) {
        Ingredient ingredient = ingredientService.getIngredient(ingredientId);
        return ingredientAliasRepository.findAllByIngredient(ingredient).stream()
                .map(IngredientAliasResponse::from)
                .toList();
    }

    @Transactional
    public void remove(Long ingredientId, Long aliasId) {
        Ingredient ingredient = ingredientService.getIngredient(ingredientId);
        IngredientAlias alias = ingredientAliasRepository
                .findByIdAndIngredient(aliasId, ingredient)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "동의어를 찾을 수 없습니다."));
        ingredientAliasRepository.delete(alias);
    }
}
