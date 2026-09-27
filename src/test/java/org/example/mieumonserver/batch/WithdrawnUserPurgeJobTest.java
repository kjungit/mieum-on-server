package org.example.mieumonserver.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.example.mieumonserver.domain.activity.entity.Favorite;
import org.example.mieumonserver.domain.activity.entity.IntakeRecord;
import org.example.mieumonserver.domain.activity.entity.MealType;
import org.example.mieumonserver.domain.activity.entity.RecentView;
import org.example.mieumonserver.domain.activity.repository.FavoriteRepository;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.activity.repository.RecentViewRepository;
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
import org.example.mieumonserver.domain.user.entity.OauthProvider;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserOauthAccount;
import org.example.mieumonserver.domain.user.repository.UserOauthAccountRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개인정보를 되돌릴 수 없게 지우는 배치다. "지워야 할 것을 지우는지"보다 "지우면 안 되는 것을
 * 건드리지 않는지"를 더 촘촘히 검증한다.
 */
@SpringBootTest
@Transactional
class WithdrawnUserPurgeJobTest {

    private static final int RETENTION_DAYS = 365;

    @Autowired
    private WithdrawnUserPurgeJob purgeJob;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserOauthAccountRepository userOauthAccountRepository;

    @Autowired
    private ChildRepository childRepository;

    @Autowired
    private ChildAllergyRepository childAllergyRepository;

    @Autowired
    private IntakeRecordRepository intakeRecordRepository;

    @Autowired
    private FavoriteRepository favoriteRepository;

    @Autowired
    private RecentViewRepository recentViewRepository;

    @Autowired
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Autowired
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Autowired
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private ImageStorage imageStorage;

    @Test
    void 보관기간이_지난_탈퇴_회원의_개인정보를_전부_파기한다() {
        Long userId = withdrawnUserWithData(RETENTION_DAYS + 1);

        purgeJob.purgeExpired(LocalDateTime.now());
        flush();

        assertThat(userRepository.findById(userId)).isEmpty();
        assertThat(childRepository.findAllByUserId(userId)).isEmpty();
        assertThat(favoriteRepository.findAllByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
        assertThat(recentViewRepository.findTop20ByUserIdOrderByViewedAtDesc(userId))
                .isEmpty();
        assertThat(rawIngredientScanRepository.findAllByUserId(userId)).isEmpty();
        assertThat(childAllergyRepository.findAll()).isEmpty();
        assertThat(intakeRecordRepository.findAll()).isEmpty();
        assertThat(rawIngredientScanItemRepository.findAll()).isEmpty();
        assertThat(chatAnswerCacheRepository.findAll()).isEmpty();
    }

    @Test
    void 보관기간이_아직_지나지_않은_탈퇴_회원은_건드리지_않는다() {
        Long userId = withdrawnUserWithData(RETENTION_DAYS - 1);

        int purged = purgeJob.purgeExpired(LocalDateTime.now());
        flush();

        assertThat(purged).isZero();
        assertThat(userRepository.findById(userId)).isPresent();
        assertThat(childRepository.findAllByUserId(userId)).hasSize(1);
    }

    @Test
    void 탈퇴하지_않은_회원은_아무리_오래돼도_파기하지_않는다() {
        User active = userRepository.save(
                User.builder().email("active@mieumon.com").password("x").nickname("보호자").build());
        childRepository.save(Child.builder()
                .userId(active.getId())
                .name("아이")
                .birthDate(LocalDate.now().minusMonths(12))
                .build());
        flush();

        purgeJob.purgeExpired(LocalDateTime.now());
        flush();

        assertThat(userRepository.findById(active.getId())).isPresent();
        assertThat(childRepository.findAllByUserId(active.getId())).hasSize(1);
    }

    @Test
    void 다른_회원의_데이터는_그대로_남는다() {
        Long expiredUserId = withdrawnUserWithData(RETENTION_DAYS + 1);
        User other = userRepository.save(
                User.builder().email("other@mieumon.com").password("x").nickname("다른보호자").build());
        Child otherChild = childRepository.save(Child.builder()
                .userId(other.getId())
                .name("다른아이")
                .birthDate(LocalDate.now().minusMonths(10))
                .build());
        favoriteRepository.save(Favorite.builder().userId(other.getId()).productId(1L).build());
        flush();

        purgeJob.purgeExpired(LocalDateTime.now());
        flush();

        assertThat(userRepository.findById(expiredUserId)).isEmpty();
        assertThat(userRepository.findById(other.getId())).isPresent();
        assertThat(childRepository.findById(otherChild.getId())).isPresent();
        assertThat(favoriteRepository.findAllByUserIdOrderByCreatedAtDesc(other.getId()))
                .hasSize(1);
    }

    @Test
    void 업로드된_원재료_사진도_함께_지운다() {
        withdrawnUserWithData(RETENTION_DAYS + 1);

        purgeJob.purgeExpired(LocalDateTime.now());

        // DB 행만 지우고 파일을 남기면 파기가 되지 않는다.
        verify(imageStorage).delete("/uploads/scan.jpg");
    }

    /**
     * user_oauth_accounts.user_id는 users(id)에 FK가 걸려 있다 — 소셜 로그인으로 연동된 계정을
     * 안 지우고 userRepository.deleteById만 부르면 FK 위반으로 파기 전체가 실패해 탈퇴 회원이
     * 계속 WITHDRAWN 상태로 남는다.
     */
    @Test
    void 연동된_소셜_로그인_계정도_함께_지운다() {
        Long userId = withdrawnUserWithData(RETENTION_DAYS + 1);
        User user = userRepository.findById(userId).orElseThrow();
        userOauthAccountRepository.save(UserOauthAccount.builder()
                .user(user)
                .provider(OauthProvider.KAKAO)
                .providerUserId("kakao-1")
                .build());
        flush();

        purgeJob.purgeExpired(LocalDateTime.now());
        flush();

        assertThat(userRepository.findById(userId)).isEmpty();
        assertThat(userOauthAccountRepository.findAll()).isEmpty();
    }

    /** 탈퇴한 지 {@code withdrawnDaysAgo}일 지난 회원과 그에 매달린 개인정보 일습을 만든다. */
    private Long withdrawnUserWithData(int withdrawnDaysAgo) {
        User user = userRepository.save(
                User.builder().email("withdrawn@mieumon.com").password("x").nickname("보호자").build());
        user.withdraw();
        ReflectionTestUtils.setField(user, "withdrawnAt", LocalDateTime.now().minusDays(withdrawnDaysAgo));

        Child child = childRepository.save(Child.builder()
                .userId(user.getId())
                .name("아이")
                .birthDate(LocalDate.now().minusMonths(12))
                .build());
        childAllergyRepository.save(ChildAllergy.builder()
                .child(child)
                .ingredientId(1L)
                .status(AllergyStatus.HAS)
                .build());
        intakeRecordRepository.save(IntakeRecord.builder()
                .childId(child.getId())
                .mealType(MealType.LUNCH)
                .recordedDate(LocalDate.now())
                .build());
        favoriteRepository.save(
                Favorite.builder().userId(user.getId()).productId(1L).build());
        recentViewRepository.save(
                RecentView.builder().userId(user.getId()).productId(1L).build());

        RawIngredientScan scan = rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(user.getId())
                .childId(child.getId())
                .imageUrl("/uploads/scan.jpg")
                .ocrRawText("정제수, 설탕")
                .build());
        rawIngredientScanItemRepository.save(RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText("정제수")
                .displayOrder(0)
                .build());
        chatAnswerCacheRepository.save(ChatAnswerCache.builder()
                .questionHash("withdrawn-user-hash")
                .intent(ChatIntent.PERSONALIZED)
                .userId(user.getId())
                .childId(child.getId())
                .answerText("답변")
                .build());
        flush();
        return user.getId();
    }

    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
