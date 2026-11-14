package org.example.mieumonserver.domain.child.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildCautionIngredient;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ChildCautionIngredientServiceTest {

    @Mock
    private ChildService childService;

    @Mock
    private ChildCautionIngredientRepository childCautionIngredientRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private ChildCautionIngredientService childCautionIngredientService;

    @BeforeEach
    void setUp() {
        childCautionIngredientService =
                new ChildCautionIngredientService(childService, childCautionIngredientRepository, new IngredientService(ingredientRepository, ingredientAliasRepository));
    }

    @Test
    void 주의_성분을_등록할_수_있다() {
        Child child = childOf(1L, 10L);
        Ingredient ingredient = ingredientOf(100L, "설탕");
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(childCautionIngredientRepository.existsByChildAndIngredientId(child, 100L)).thenReturn(false);
        when(childCautionIngredientRepository.save(any(ChildCautionIngredient.class))).thenAnswer(invocation -> {
            ChildCautionIngredient saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        ChildCautionIngredientResponse response = childCautionIngredientService.add(10L, 1L, 100L);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.ingredientName()).isEqualTo("설탕");
    }

    @Test
    void 이미_등록된_주의_성분은_다시_등록할_수_없다() {
        Child child = childOf(1L, 10L);
        Ingredient ingredient = ingredientOf(100L, "설탕");
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(childCautionIngredientRepository.existsByChildAndIngredientId(child, 100L)).thenReturn(true);

        assertThatThrownBy(() -> childCautionIngredientService.add(10L, 1L, 100L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 존재하지_않는_성분은_주의_성분으로_등록할_수_없다() {
        Child child = childOf(1L, 10L);
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> childCautionIngredientService.add(10L, 1L, 100L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 주의_성분을_삭제할_수_있다() {
        Child child = childOf(1L, 10L);
        ChildCautionIngredient cautionIngredient =
                ChildCautionIngredient.builder().child(child).ingredientId(100L).build();
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(childCautionIngredientRepository.findByChildAndIngredientId(child, 100L))
                .thenReturn(Optional.of(cautionIngredient));

        childCautionIngredientService.remove(10L, 1L, 100L);
    }

    @Test
    void 존재하지_않는_주의_성분_삭제는_실패한다() {
        Child child = childOf(1L, 10L);
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(childCautionIngredientRepository.findByChildAndIngredientId(child, 100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> childCautionIngredientService.remove(10L, 1L, 100L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 아이의_주의_성분_목록을_성분_이름과_함께_조회한다() {
        Child child = childOf(1L, 10L);
        ChildCautionIngredient cautionIngredient =
                ChildCautionIngredient.builder().child(child).ingredientId(100L).build();
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(childCautionIngredientRepository.findAllByChild(child)).thenReturn(List.of(cautionIngredient));
        when(ingredientRepository.findAllById(List.of(100L))).thenReturn(List.of(ingredientOf(100L, "설탕")));

        List<ChildCautionIngredientResponse> responses = childCautionIngredientService.list(10L, 1L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).ingredientName()).isEqualTo("설탕");
    }

    private Child childOf(Long id, Long userId) {
        Child child = Child.builder()
                .userId(userId)
                .name("아이")
                .birthDate(LocalDate.now().minusMonths(6))
                .build();
        ReflectionTestUtils.setField(child, "id", id);
        return child;
    }

    private Ingredient ingredientOf(Long id, String name) {
        Ingredient ingredient =
                Ingredient.builder().name(name).type(IngredientType.ADDITIVE).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
    }
}
