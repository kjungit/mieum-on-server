package org.example.mieumonserver.domain.ingredient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientDetailResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class IngredientServiceTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private IngredientService ingredientService;

    @BeforeEach
    void setUp() {
        ingredientService = new IngredientService(ingredientRepository, ingredientAliasRepository);
    }

    @Test
    void 성분을_등록할_수_있다() {
        IngredientCreateRequest request = new IngredientCreateRequest("우유", IngredientType.ALLERGEN, "설명");
        when(ingredientRepository.existsByName("우유")).thenReturn(false);
        when(ingredientRepository.save(any(Ingredient.class))).thenAnswer(invocation -> {
            Ingredient saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        IngredientSummaryResponse response = ingredientService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("우유");
    }

    @Test
    void 이미_등록된_이름이면_생성에_실패한다() {
        when(ingredientRepository.existsByName("우유")).thenReturn(true);

        assertThatThrownBy(() ->
                        ingredientService.create(new IngredientCreateRequest("우유", IngredientType.ALLERGEN, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 이름이_없으면_전체_성분을_조회한다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientRepository.findAll()).thenReturn(List.of(ingredient));

        List<IngredientSummaryResponse> response = ingredientService.list(null);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).name()).isEqualTo("우유");
    }

    @Test
    void 이름이_공백이면_전체_성분을_조회한다() {
        when(ingredientRepository.findAll()).thenReturn(List.of());

        List<IngredientSummaryResponse> response = ingredientService.list("  ");

        assertThat(response).isEmpty();
    }

    @Test
    void 이름으로_부분_일치_검색을_한다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientRepository.findAllByNameContainingIgnoreCase("우유")).thenReturn(List.of(ingredient));

        List<IngredientSummaryResponse> response = ingredientService.list("우유");

        assertThat(response).hasSize(1);
        assertThat(response.get(0).name()).isEqualTo("우유");
    }

    @Test
    void 존재하지_않는_성분_상세_조회는_실패한다() {
        when(ingredientRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ingredientService.getDetail(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 성분_상세를_동의어와_함께_조회한다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(ingredient));
        when(ingredientAliasRepository.findAllByIngredient(ingredient)).thenReturn(List.of());

        IngredientDetailResponse response = ingredientService.getDetail(1L);

        assertThat(response.name()).isEqualTo("우유");
        assertThat(response.aliases()).isEmpty();
    }

    @Test
    void 이름을_바꾸지_않으면_중복_검사를_하지_않는다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(ingredient));
        when(ingredientAliasRepository.findAllByIngredient(ingredient)).thenReturn(List.of());
        IngredientUpdateRequest request = new IngredientUpdateRequest("우유", IngredientType.ALLERGEN, "새 설명");

        IngredientDetailResponse response = ingredientService.update(1L, request);

        assertThat(response.description()).isEqualTo("새 설명");
    }

    @Test
    void 다른_성분이_이미_쓰는_이름으로_변경할_수_없다() {
        Ingredient ingredient = ingredientOf(1L, "우유");
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(ingredient));
        when(ingredientRepository.existsByName("계란")).thenReturn(true);
        IngredientUpdateRequest request = new IngredientUpdateRequest("계란", IngredientType.ALLERGEN, null);

        assertThatThrownBy(() -> ingredientService.update(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 이름과_별칭을_합쳐_성분_ID_맵을_만든다() {
        Ingredient milk = ingredientOf(1L, "우유");
        when(ingredientRepository.findAll()).thenReturn(List.of(milk));
        IngredientAlias alias =
                IngredientAlias.builder().ingredient(milk).aliasName("전지분유").build();
        when(ingredientAliasRepository.findAll()).thenReturn(List.of(alias));

        Map<String, Long> lookup = ingredientService.ingredientIdLookup();

        assertThat(lookup).containsEntry("우유", 1L).containsEntry("전지분유", 1L);
    }

    @Test
    void 성분_ID_목록으로_이름_맵을_만든다() {
        when(ingredientRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(ingredientOf(1L, "우유"), ingredientOf(2L, "대두")));

        Map<Long, String> names = ingredientService.getNamesByIds(List.of(1L, 2L));

        assertThat(names).containsEntry(1L, "우유").containsEntry(2L, "대두");
    }

    @Test
    void 빈_ID_목록이면_조회하지_않고_빈_맵을_반환한다() {
        assertThat(ingredientService.getNamesByIds(List.of())).isEmpty();
        verifyNoInteractions(ingredientRepository);
    }

    @Test
    void 없는_성분의_요약을_조회하면_실패한다() {
        when(ingredientRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ingredientService.getSummary(99L))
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
