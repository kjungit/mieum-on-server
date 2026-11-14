package org.example.mieumonserver.domain.child.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.child.dto.request.ChildRegisterRequest;
import org.example.mieumonserver.domain.child.dto.request.ChildUpdateRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.Gender;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ChildServiceTest {

    @Mock
    private ChildRepository childRepository;

    @Mock
    private ChildAllergyRepository childAllergyRepository;

    @Mock
    private ChildCautionIngredientRepository childCautionIngredientRepository;

    @Mock
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Mock
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Mock
    private IntakeRecordRepository intakeRecordRepository;

    @Mock
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    @Mock
    private ImageStorage imageStorage;

    private ChildService childService;

    @BeforeEach
    void setUp() {
        childService = new ChildService(
                childRepository,
                childAllergyRepository,
                childCautionIngredientRepository,
                rawIngredientScanRepository,
                rawIngredientScanItemRepository,
                intakeRecordRepository,
                chatAnswerCacheRepository,
                imageStorage);
    }

    @Test
    void 아이를_등록하면_월령이_계산된_응답을_반환한다() {
        ChildRegisterRequest request =
                new ChildRegisterRequest("아이", LocalDate.now().minusMonths(11), Gender.MALE, null);
        when(childRepository.save(any(Child.class))).thenAnswer(invocation -> {
            Child saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        ChildResponse response = childService.register(10L, request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("아이");
        assertThat(response.ageMonths()).isEqualTo(11);
        assertThat(response.gender()).isEqualTo(Gender.MALE);
        assertThat(response.relation()).isEqualTo(ProfileRelation.CHILD);
    }

    @Test
    void 본인_프로필이_이미_있으면_또_만들_수_없다() {
        ChildRegisterRequest request =
                new ChildRegisterRequest("나", LocalDate.of(1990, 1, 1), null, ProfileRelation.SELF);
        when(childRepository.existsByUserIdAndRelation(10L, ProfileRelation.SELF)).thenReturn(true);

        assertThatThrownBy(() -> childService.register(10L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        verify(childRepository, never()).save(any());
    }

    @Test
    void 프로필_목록은_본인이_맨_앞이고_나머지는_등록_순서다() {
        Child second = Child.builder().userId(10L).name("둘째").birthDate(LocalDate.now().minusMonths(3)).build();
        ReflectionTestUtils.setField(second, "id", 3L);
        Child self = Child.builder()
                .userId(10L).name("나").birthDate(LocalDate.of(1990, 1, 1)).relation(ProfileRelation.SELF).build();
        ReflectionTestUtils.setField(self, "id", 2L);
        Child first = Child.builder().userId(10L).name("첫째").birthDate(LocalDate.now().minusMonths(30)).build();
        ReflectionTestUtils.setField(first, "id", 1L);
        when(childRepository.findAllByUserId(10L)).thenReturn(List.of(second, self, first));

        assertThat(childService.getMyChildren(10L)).extracting(ChildResponse::name).containsExactly("나", "첫째", "둘째");
    }

    @Test
    void 본인_소유_아이가_아니면_조회에_실패한다() {
        Child child = childOf(1L, 999L);
        when(childRepository.findById(1L)).thenReturn(Optional.of(child));

        assertThatThrownBy(() -> childService.getChild(10L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 존재하지_않는_아이를_조회하면_실패한다() {
        when(childRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> childService.getChild(10L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 아이_정보를_수정할_수_있다() {
        Child child = childOf(1L, 10L);
        when(childRepository.findById(1L)).thenReturn(Optional.of(child));
        LocalDate newBirthDate = LocalDate.now().minusMonths(5);
        ChildUpdateRequest request = new ChildUpdateRequest("새이름", newBirthDate, Gender.FEMALE);

        ChildResponse response = childService.update(10L, 1L, request);

        assertThat(response.name()).isEqualTo("새이름");
        assertThat(response.gender()).isEqualTo(Gender.FEMALE);
        assertThat(response.ageMonths()).isEqualTo(5);
    }

    @Test
    void 아이를_삭제하면_아이를_참조하는_행을_먼저_지운다() {
        Child child = childOf(1L, 10L);
        when(childRepository.findById(1L)).thenReturn(Optional.of(child));

        childService.delete(10L, 1L);

        InOrder order = inOrder(
                intakeRecordRepository,
                chatAnswerCacheRepository,
                childAllergyRepository,
                childCautionIngredientRepository,
                childRepository);
        order.verify(intakeRecordRepository).deleteAllByChildId(1L);
        order.verify(chatAnswerCacheRepository).deleteAllByChildId(1L);
        order.verify(childAllergyRepository).deleteAllByChild(child);
        order.verify(childCautionIngredientRepository).deleteAllByChild(child);
        order.verify(childRepository).delete(child);
    }

    @Test
    void 내_아이_목록을_조회할_수_있다() {
        when(childRepository.findAllByUserId(10L)).thenReturn(List.of(childOf(1L, 10L), childOf(2L, 10L)));

        List<ChildResponse> responses = childService.getMyChildren(10L);

        assertThat(responses).hasSize(2);
    }

    private Child childOf(Long id, Long userId) {
        Child child = Child.builder()
                .userId(userId)
                .name("아이")
                .birthDate(LocalDate.now().minusMonths(6))
                .gender(null)
                .build();
        ReflectionTestUtils.setField(child, "id", id);
        return child;
    }
}
