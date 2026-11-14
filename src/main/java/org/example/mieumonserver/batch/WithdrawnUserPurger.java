package org.example.mieumonserver.batch;

import java.util.List;
import org.example.mieumonserver.domain.activity.repository.FavoriteRepository;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.activity.repository.RecentViewRepository;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserOauthAccountRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 탈퇴 회원 한 명의 개인정보를 물리 삭제한다. 한 명씩 독립 트랜잭션으로 처리해, 한 건이 실패해도
 * 나머지 사용자의 파기가 함께 롤백되지 않게 한다 ({@link WithdrawnUserPurgeJob}이 호출한다).
 *
 * <p><b>삭제 순서가 중요하다.</b> FK 때문에 자식 행부터 지워야 한다 — 스캔 항목 → 스캔 →
 * (아이에 매달린 것들) → 아이 → 사용자에 매달린 것들(OAuth 연동 계정 포함) → 사용자. OCR 스캔은
 * {@code child_id}도 참조하므로 아이보다 먼저 지운다.
 *
 * <p><b>업로드된 이미지는 여기서 지우지 않는다.</b> DB 삭제가 커밋되기 전에 파일부터 지우면,
 * 이 트랜잭션이 이후 실패해도 파일은 되돌릴 수 없다 — 그래서 삭제 대상 이미지 URL만 돌려주고,
 * 실제 파일 삭제는 이 메서드가 예외 없이 반환된(=트랜잭션이 커밋될) 이후 호출자
 * ({@link WithdrawnUserPurgeJob})가 한다.
 */
@Component
public class WithdrawnUserPurger {

    private final UserRepository userRepository;
    private final UserOauthAccountRepository userOauthAccountRepository;
    private final ChildRepository childRepository;
    private final ChildAllergyRepository childAllergyRepository;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;
    private final IntakeRecordRepository intakeRecordRepository;
    private final FavoriteRepository favoriteRepository;
    private final RecentViewRepository recentViewRepository;
    private final RawIngredientScanRepository rawIngredientScanRepository;
    private final RawIngredientScanItemRepository rawIngredientScanItemRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ChatAnswerCacheRepository chatAnswerCacheRepository;

    public WithdrawnUserPurger(
            UserRepository userRepository,
            UserOauthAccountRepository userOauthAccountRepository,
            ChildRepository childRepository,
            ChildAllergyRepository childAllergyRepository,
            ChildCautionIngredientRepository childCautionIngredientRepository,
            IntakeRecordRepository intakeRecordRepository,
            FavoriteRepository favoriteRepository,
            RecentViewRepository recentViewRepository,
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository,
            RefreshTokenRepository refreshTokenRepository,
            ChatAnswerCacheRepository chatAnswerCacheRepository) {
        this.userRepository = userRepository;
        this.userOauthAccountRepository = userOauthAccountRepository;
        this.childRepository = childRepository;
        this.childAllergyRepository = childAllergyRepository;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
        this.intakeRecordRepository = intakeRecordRepository;
        this.favoriteRepository = favoriteRepository;
        this.recentViewRepository = recentViewRepository;
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.chatAnswerCacheRepository = chatAnswerCacheRepository;
    }

    /** 반환값은 삭제 완료 후 지워야 할 업로드 이미지 URL 목록이다 — 실제 파일 삭제는 호출자 몫이다. */
    @Transactional
    public List<String> purge(Long userId) {
        List<RawIngredientScan> scans = rawIngredientScanRepository.findAllByUserId(userId);
        if (!scans.isEmpty()) {
            rawIngredientScanItemRepository.deleteAllByRawIngredientScanIn(scans);
            rawIngredientScanRepository.deleteAllByUserId(userId);
        }

        List<Child> children = childRepository.findAllByUserId(userId);
        if (!children.isEmpty()) {
            childAllergyRepository.deleteAllByChildIn(children);
            childCautionIngredientRepository.deleteAllByChildIn(children);
            intakeRecordRepository.deleteAllByChildIdIn(
                    children.stream().map(Child::getId).toList());
            childRepository.deleteAll(children);
        }

        favoriteRepository.deleteAllByUserId(userId);
        recentViewRepository.deleteAllByUserId(userId);
        refreshTokenRepository.deleteAllByUserId(userId);
        // chat_answer_cache는 FK가 없어(V10) 안 지워도 삭제가 실패하지 않는다 — 그래서 더더욱
        // 명시적으로 지워야 개인화된 답변(아이의 알레르기/월령)이 조용히 남지 않는다.
        chatAnswerCacheRepository.deleteAllByUserId(userId);
        // user_oauth_accounts는 user_id에 FK를 걸고 있어(V1__init_schema.sql) 소셜 로그인으로 연동된
        // 계정이 하나라도 있으면 이걸 안 지우고 userRepository.deleteById만 호출하는 순간 FK 위반으로
        // 파기 전체가 실패한다.
        userOauthAccountRepository.deleteAllByUserId(userId);
        userRepository.deleteById(userId);

        return scans.stream().map(RawIngredientScan::getImageUrl).toList();
    }
}
