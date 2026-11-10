package org.example.mieumonserver.domain.child.service;

import java.util.Comparator;
import java.util.List;
import org.example.mieumonserver.domain.activity.repository.IntakeRecordRepository;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.child.dto.request.ChildRegisterRequest;
import org.example.mieumonserver.domain.child.dto.request.ChildUpdateRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.example.mieumonserver.domain.child.repository.ChildAllergyRepository;
import org.example.mieumonserver.domain.child.repository.ChildCautionIngredientRepository;
import org.example.mieumonserver.domain.child.repository.ChildRepository;
import org.example.mieumonserver.domain.child.util.AgeCalculator;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional(readOnly = true)
public class ChildService {

    private final ChildRepository childRepository;
    private final ChildAllergyRepository childAllergyRepository;
    private final ChildCautionIngredientRepository childCautionIngredientRepository;
    private final RawIngredientScanRepository rawIngredientScanRepository;
    private final RawIngredientScanItemRepository rawIngredientScanItemRepository;
    private final IntakeRecordRepository intakeRecordRepository;
    private final ChatAnswerCacheRepository chatAnswerCacheRepository;
    private final ImageStorage imageStorage;

    public ChildService(
            ChildRepository childRepository,
            ChildAllergyRepository childAllergyRepository,
            ChildCautionIngredientRepository childCautionIngredientRepository,
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository,
            IntakeRecordRepository intakeRecordRepository,
            ChatAnswerCacheRepository chatAnswerCacheRepository,
            ImageStorage imageStorage) {
        this.childRepository = childRepository;
        this.childAllergyRepository = childAllergyRepository;
        this.childCautionIngredientRepository = childCautionIngredientRepository;
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
        this.intakeRecordRepository = intakeRecordRepository;
        this.chatAnswerCacheRepository = chatAnswerCacheRepository;
        this.imageStorage = imageStorage;
    }

    /**
     * 본인(SELF) 프로필은 회원당 하나다 — 둘이면 "나 기준"이 무엇인지 정해지지 않는다. DB에도 부분 유니크
     * 인덱스(V18)가 있지만, 사용자에게 보여줄 메시지를 위해 먼저 확인한다.
     */
    @Transactional
    public ChildResponse register(Long userId, ChildRegisterRequest request) {
        ProfileRelation relation = request.relation() == null ? ProfileRelation.CHILD : request.relation();
        if (relation == ProfileRelation.SELF && childRepository.existsByUserIdAndRelation(userId, ProfileRelation.SELF)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "본인 프로필은 하나만 만들 수 있어요.");
        }
        Child child = Child.builder()
                .userId(userId)
                .name(request.name())
                .birthDate(request.birthDate())
                .gender(request.gender())
                .relation(relation)
                .build();
        return toResponse(childRepository.save(child));
    }

    /** 본인 프로필이 있으면 맨 앞에, 나머지는 등록 순서다 — 화면이 따로 정렬하지 않아도 되게 한다. */
    public List<ChildResponse> getMyChildren(Long userId) {
        return childRepository.findAllByUserId(userId).stream()
                .sorted(Comparator.comparing((Child child) -> !child.isSelf()).thenComparing(Child::getId))
                .map(this::toResponse)
                .toList();
    }

    public ChildResponse getChild(Long userId, Long childId) {
        return toResponse(getOwnedChild(userId, childId));
    }

    @Transactional
    public ChildResponse update(Long userId, Long childId, ChildUpdateRequest request) {
        Child child = getOwnedChild(userId, childId);
        child.updateProfile(request.name(), request.birthDate(), request.gender());
        return toResponse(child);
    }

    /**
     * 아이를 참조하는 행을 FK 순서대로 먼저 지운다 — 스캔 항목 → 스캔 → 섭취기록 → 알레르기/주의성분
     * → 아이 ({@code WithdrawnUserPurger}와 같은 순서). 스캔 기록은 아이 정보(알레르기 판단 맥락)와
     * 함께 남길 이유가 없어 같이 삭제한다.
     *
     * <p>ocr/activity/chat의 Service가 아니라 Repository를 직접 쓰는 이유: {@code RawIngredientScanService}가
     * 이미 {@code ChildService}에 의존하고 있어 Service끼리 호출하면 순환 의존이 된다.
     */
    @Transactional
    public void delete(Long userId, Long childId) {
        Child child = getOwnedChild(userId, childId);

        List<RawIngredientScan> scans = rawIngredientScanRepository.findAllByChildId(childId);
        if (!scans.isEmpty()) {
            rawIngredientScanItemRepository.deleteAllByRawIngredientScanIn(scans);
            rawIngredientScanRepository.deleteAllByChildId(childId);
        }
        intakeRecordRepository.deleteAllByChildId(childId);
        chatAnswerCacheRepository.deleteAllByChildId(childId);
        childAllergyRepository.deleteAllByChild(child);
        childCautionIngredientRepository.deleteAllByChild(child);
        childRepository.delete(child);

        deleteImagesAfterCommit(scans.stream().map(RawIngredientScan::getImageUrl).toList());
    }

    /**
     * 파일 삭제는 되돌릴 수 없으므로 DB 삭제가 커밋된 뒤에만 한다 — 먼저 지웠다가 트랜잭션이
     * 롤백되면 스캔 행은 남는데 이미지만 사라진다.
     */
    private void deleteImagesAfterCommit(List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                imageUrls.forEach(imageStorage::delete);
            }
        });
    }

    Child getOwnedChild(Long userId, Long childId) {
        Child child = childRepository
                .findById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "프로필을 찾을 수 없습니다."));
        if (!child.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "프로필을 찾을 수 없습니다.");
        }
        return child;
    }

    private ChildResponse toResponse(Child child) {
        return ChildResponse.from(child, AgeCalculator.calculateAgeMonths(child.getBirthDate()));
    }
}
