package org.example.mieumonserver.batch;

import java.util.List;
import org.example.mieumonserver.domain.activity.repository.FavoriteRepository;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.activity.repository.RecentViewRepository;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 탈퇴 회원 한 명의 개인정보를 물리 삭제한다. 한 명씩 독립 트랜잭션으로 처리해, 한 건이 실패해도
 * 나머지 사용자의 파기가 함께 롤백되지 않게 한다 ({@link WithdrawnUserPurgeJob}이 호출한다).
 *
 * <p><b>삭제 순서가 중요하다.</b> FK 때문에 자식 행부터 지워야 한다 — 스캔 항목 → 스캔 →
 * (아이에 매달린 것들) → 아이 → 사용자에 매달린 것들 → 사용자. OCR 스캔은 {@code child_id}도
 * 참조하므로 아이보다 먼저 지운다.
 */
@Component
public class WithdrawnUserPurger {

    private final UserRepository userRepository;
    private final ChildRepository childRepository;
    private final ChildAllergyRepository childAllergyRepository;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;
    private final IntakeRecordRepository intakeRecordRepository;
    private final FavoriteRepository favoriteRepository;
    private final RecentViewRepository recentViewRepository;
    private final RawIngredientScanRepository rawIngredientScanRepository;
    private final RawIngredientScanItemRepository rawIngredientScanItemRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ImageStorage imageStorage;

    public WithdrawnUserPurger(
            UserRepository userRepository,
            ChildRepository childRepository,
            ChildAllergyRepository childAllergyRepository,
            ChildCautionIngredientRepository childCautionIngredientRepository,
            IntakeRecordRepository intakeRecordRepository,
            FavoriteRepository favoriteRepository,
            RecentViewRepository recentViewRepository,
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository,
            RefreshTokenRepository refreshTokenRepository,
            ImageStorage imageStorage) {
        this.userRepository = userRepository;
        this.childRepository = childRepository;
        this.childAllergyRepository = childAllergyRepository;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
        this.intakeRecordRepository = intakeRecordRepository;
        this.favoriteRepository = favoriteRepository;
        this.recentViewRepository = recentViewRepository;
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.imageStorage = imageStorage;
    }

    @Transactional
    public void purge(Long userId) {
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
        userRepository.deleteById(userId);

        // 업로드된 원재료 사진은 DB 밖에 있다. 행만 지우면 사진이 그대로 남아 파기가 되지 않는다.
        // DB 삭제가 커밋되지 않으면 파일도 지우면 안 되므로 커밋 이후에 지우는 편이 이상적이지만,
        // 여기서는 실패해도 배치를 멈추지 않는 ImageStorage.delete 계약에 맡긴다.
        scans.forEach(scan -> imageStorage.delete(scan.getImageUrl()));
    }
}
