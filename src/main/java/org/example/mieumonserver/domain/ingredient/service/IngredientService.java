package org.example.mieumonserver.domain.ingredient.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    /**
     * 이름/별칭 → 성분 ID 맵. OCR 매칭(domain/ocr)과 푸드QR 임포트(domain/product)가 각자
     * 복제해 쓰던 걸 여기로 모았다 — 성분 마스터 소유권이 이 도메인에 있으니 조회 로직도
     * 한 곳에 둔다(domain/ingredient/CLAUDE.md 컨벤션). MVP 규모를 가정한 단순 조회
     * (findAll 2회)라, 마스터가 커지면 인덱스 조회로 바꿔야 할 지점이다.
     */
    public Map<String, Long> ingredientIdLookup() {
        Map<String, Long> lookup = new HashMap<>();
        ingredientRepository.findAll().forEach(ingredient -> lookup.put(ingredient.getName().trim(), ingredient.getId()));
        ingredientAliasRepository
                .findAll()
                .forEach(alias -> lookup.put(alias.getAliasName().trim(), alias.getIngredient().getId()));
        return lookup;
    }

    Ingredient getIngredient(Long ingredientId) {
        return ingredientRepository
                .findById(ingredientId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "성분을 찾을 수 없습니다."));
    }
}
