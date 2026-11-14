package org.example.mieumonserver.domain.child.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import org.example.mieumonserver.domain.activity.entity.IntakeRecord;
import org.example.mieumonserver.domain.activity.entity.MealType;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildAllergy;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB의 FK 제약에 대해 아이 삭제를 검증한다. 목 기반 {@link ChildServiceTest}로는 "아이를 참조하는
 * 다른 테이블 행이 남아 있어 삭제가 실패하는" 문제를 잡을 수 없다. 이미지 삭제가 커밋 이후에
 * 일어나는지도 봐야 해서 클래스 레벨 {@code @Transactional}을 달지 않는다.
 */
@SpringBootTest
class ChildDeletionTest {

    @Autowired
    private ChildService childService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ChildRepository childRepository;

    @Autowired
    private ChildAllergyRepository childAllergyRepository;

    @Autowired
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Autowired
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Autowired
    private IntakeRecordRepository intakeRecordRepository;

    @Autowired
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private ImageStorage imageStorage;

    private Long userId;

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            rawIngredientScanItemRepository.deleteAll();
            rawIngredientScanRepository.deleteAll();
            intakeRecordRepository.deleteAll();
            chatAnswerCacheRepository.deleteAll();
            childAllergyRepository.deleteAll();
            childRepository.deleteAll();
            if (userId != null) {
                userRepository.deleteById(userId);
            }
        });
    }

    @Test
    void 스캔과_섭취기록이_있는_아이도_삭제되고_관련_데이터가_함께_지워진다() {
        Long childId = childWithRelatedData();

        childService.delete(userId, childId);

        assertThat(childRepository.findById(childId)).isEmpty();
        assertThat(rawIngredientScanRepository.findAllByChildId(childId)).isEmpty();
        assertThat(rawIngredientScanItemRepository.findAll()).isEmpty();
        assertThat(intakeRecordRepository.findAll()).isEmpty();
        assertThat(chatAnswerCacheRepository.findAll()).isEmpty();
        assertThat(childAllergyRepository.findAll()).isEmpty();
    }

    @Test
    void 삭제가_커밋된_뒤_스캔_이미지_파일을_지운다() {
        Long childId = childWithRelatedData();

        childService.delete(userId, childId);

        verify(imageStorage).delete("/uploads/child-scan.jpg");
    }

    @Test
    void 같은_회원의_다른_아이_스캔은_남는다() {
        Long childId = childWithRelatedData();
        Child sibling = childRepository.save(Child.builder()
                .userId(userId)
                .name("형제")
                .birthDate(LocalDate.now().minusMonths(30))
                .build());
        rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(userId)
                .childId(sibling.getId())
                .imageUrl("/uploads/sibling.jpg")
                .ocrRawText("우유")
                .build());

        childService.delete(userId, childId);

        assertThat(rawIngredientScanRepository.findAllByChildId(sibling.getId())).hasSize(1);
        assertThat(childRepository.findById(sibling.getId())).isPresent();
    }

    private Long childWithRelatedData() {
        User user = userRepository.save(
                User.builder().email("child-delete@mieumon.com").password("x").nickname("보호자").build());
        userId = user.getId();
        Child child = childRepository.save(Child.builder()
                .userId(userId)
                .name("아이")
                .birthDate(LocalDate.now().minusMonths(12))
                .build());
        childAllergyRepository.save(ChildAllergy.builder()
                .child(child)
                .ingredientId(1L)
                .status(AllergyStatus.HAS)
                .build());
        RawIngredientScan scan = rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(userId)
                .childId(child.getId())
                .imageUrl("/uploads/child-scan.jpg")
                .ocrRawText("정제수, 설탕")
                .build());
        rawIngredientScanItemRepository.save(RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText("정제수")
                .displayOrder(0)
                .build());
        intakeRecordRepository.save(IntakeRecord.builder()
                .childId(child.getId())
                .mealType(MealType.LUNCH)
                .recordedDate(LocalDate.now())
                .build());
        chatAnswerCacheRepository.save(ChatAnswerCache.builder()
                .questionHash("child-delete-hash")
                .intent(ChatIntent.PERSONALIZED)
                .userId(userId)
                .childId(child.getId())
                .answerText("답변")
                .build());
        return child.getId();
    }
}
