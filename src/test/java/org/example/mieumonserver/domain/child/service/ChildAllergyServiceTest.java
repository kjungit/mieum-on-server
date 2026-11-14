package org.example.mieumonserver.domain.child.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.child.dto.request.AllergyRegisterRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildAllergy;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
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
class ChildAllergyServiceTest {

    @Mock
    private ChildService childService;

    @Mock
    private ChildAllergyRepository childAllergyRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private ChildAllergyService childAllergyService;

    @BeforeEach
    void setUp() {
        childAllergyService = new ChildAllergyService(childService, childAllergyRepository, new IngredientService(ingredientRepository, ingredientAliasRepository));
    }

    @Test
    void 처음_등록하는_알레르기는_새로_생성한다() {
        Child child = childOf(1L, 10L);
        Ingredient ingredient = ingredientOf(100L, "우유");
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(childAllergyRepository.findByChildAndIngredientId(child, 100L)).thenReturn(Optional.empty());
        when(childAllergyRepository.save(any(ChildAllergy.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ChildAllergyResponse response =
                childAllergyService.upsert(10L, 1L, 100L, new AllergyRegisterRequest(AllergyStatus.HAS));

        assertThat(response.ingredientId()).isEqualTo(100L);
        assertThat(response.ingredientName()).isEqualTo("우유");
        assertThat(response.status()).isEqualTo(AllergyStatus.HAS);
    }

    @Test
    void 이미_등록된_알레르기는_상태만_변경한다() {
        Child child = childOf(1L, 10L);
        Ingredient ingredient = ingredientOf(100L, "우유");
        ChildAllergy existing = ChildAllergy.builder()
                .child(child)
                .ingredientId(100L)
                .status(AllergyStatus.UNKNOWN)
                .build();
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(childAllergyRepository.findByChildAndIngredientId(child, 100L)).thenReturn(Optional.of(existing));

        ChildAllergyResponse response =
                childAllergyService.upsert(10L, 1L, 100L, new AllergyRegisterRequest(AllergyStatus.HAS));

        assertThat(response.status()).isEqualTo(AllergyStatus.HAS);
        assertThat(existing.getStatus()).isEqualTo(AllergyStatus.HAS);
        verify(childAllergyRepository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    void 존재하지_않는_성분이면_알레르기_등록에_실패한다() {
        Child child = childOf(1L, 10L);
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () -> childAllergyService.upsert(10L, 1L, 100L, new AllergyRegisterRequest(AllergyStatus.HAS)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 아이의_알레르기_목록을_성분_이름과_함께_조회한다() {
        Child child = childOf(1L, 10L);
        ChildAllergy allergy = ChildAllergy.builder()
                .child(child)
                .ingredientId(100L)
                .status(AllergyStatus.HAS)
                .build();
        when(childService.getOwnedChild(10L, 1L)).thenReturn(child);
        when(childAllergyRepository.findAllByChild(child)).thenReturn(List.of(allergy));
        when(ingredientRepository.findAllById(List.of(100L))).thenReturn(List.of(ingredientOf(100L, "우유")));

        List<ChildAllergyResponse> responses = childAllergyService.getAllergies(10L, 1L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).ingredientName()).isEqualTo("우유");
        assertThat(responses.get(0).status()).isEqualTo(AllergyStatus.HAS);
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
                Ingredient.builder().name(name).type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
    }
}
