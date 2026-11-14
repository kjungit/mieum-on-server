package org.example.mieumonserver.domain.ingredient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientAliasCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientAliasResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class IngredientAliasServiceTest {

    @Mock
    private IngredientService ingredientService;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private IngredientAliasService ingredientAliasService;

    @BeforeEach
    void setUp() {
        ingredientAliasService = new IngredientAliasService(ingredientService, ingredientAliasRepository);
    }

    @Test
    void 동의어를_추가할_수_있다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientAliasRepository.existsByAliasName("밀크")).thenReturn(false);
        when(ingredientAliasRepository.save(any(IngredientAlias.class))).thenAnswer(invocation -> {
            IngredientAlias saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        IngredientAliasResponse response = ingredientAliasService.add(1L, new IngredientAliasCreateRequest("밀크"));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.aliasName()).isEqualTo("밀크");
    }

    @Test
    void 이미_등록된_동의어는_추가할_수_없다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientAliasRepository.existsByAliasName("밀크")).thenReturn(true);

        assertThatThrownBy(() -> ingredientAliasService.add(1L, new IngredientAliasCreateRequest("밀크")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 동의어_목록을_조회한다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientAliasRepository.findAllByIngredient(ingredient))
                .thenReturn(List.of(IngredientAlias.builder()
                        .ingredient(ingredient)
                        .aliasName("밀크")
                        .build()));

        List<IngredientAliasResponse> responses = ingredientAliasService.list(1L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).aliasName()).isEqualTo("밀크");
    }

    @Test
    void 존재하지_않는_동의어를_삭제하면_실패한다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientService.getIngredient(1L)).thenReturn(ingredient);
        when(ingredientAliasRepository.findByIdAndIngredient(99L, ingredient)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ingredientAliasService.remove(1L, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    private Ingredient ingredientOf(Long id, String name) {
        Ingredient ingredient =
                Ingredient.builder().name(name).type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
    }
}
