package org.example.mieumonserver.batch;

import java.time.LocalDateTime;
import java.util.List;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserStatus;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.alert.AlertNotifier;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 보관기간이 지난 탈퇴 회원의 개인정보를 파기한다 — 기획서 v1 §11.1 이슈#2가 정한
 * "소프트 삭제 후 보관기간 경과 시 배치로 물리 삭제".
 *
 * <p>보관기간을 설정값으로 뺀 이유는 기획서가 "최종 보관기간·법적 근거는 별도 법률 검토로
 * 재확인 필요"라고 남겨뒀기 때문이다. 기간이 바뀌어도 재배포 없이 조정할 수 있어야 한다.
 */
@Component
public class WithdrawnUserPurgeJob {

    private static final Logger log = LoggerFactory.getLogger(WithdrawnUserPurgeJob.class);

    private final UserRepository userRepository;
    private final WithdrawnUserPurger purger;
    private final ImageStorage imageStorage;
    private final AlertNotifier alertNotifier;
    private final int retentionDays;

    public WithdrawnUserPurgeJob(
            UserRepository userRepository,
            WithdrawnUserPurger purger,
            ImageStorage imageStorage,
            AlertNotifier alertNotifier,
            @Value("${app.data-retention.withdrawn-user-days}") int retentionDays) {
        this.userRepository = userRepository;
        this.purger = purger;
        this.imageStorage = imageStorage;
        this.alertNotifier = alertNotifier;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "${app.batch.withdrawn-user-purge-cron:0 30 4 * * *}", zone = "Asia/Seoul")
    public void run() {
        purgeExpired(LocalDateTime.now());
    }

    /**
     * 조회만 트랜잭션 밖에서 하고 삭제는 사용자별 트랜잭션에 맡긴다 — 한 명이 실패해도 나머지는
     * 계속 파기된다. 실패한 사용자는 다음 실행에서 다시 대상이 된다(상태가 그대로이므로).
     */
    public int purgeExpired(LocalDateTime now) {
        LocalDateTime threshold = now.minusDays(retentionDays);
        List<User> targets =
                userRepository.findAllByStatusAndWithdrawnAtBefore(UserStatus.WITHDRAWN, threshold);
        if (targets.isEmpty()) {
            return 0;
        }

        int purged = 0;
        for (User target : targets) {
            try {
                // purge()가 예외 없이 반환됐다면 그 시점에 트랜잭션이 이미 커밋됐다는 뜻이다 —
                // DB 밖 파일(업로드 이미지) 삭제는 그 이후에만 해야 되돌릴 수 없는 상태(DB엔
                // 남았는데 파일만 사라짐)를 막을 수 있다.
                List<String> imageUrls = purger.purge(target.getId());
                imageUrls.forEach(imageStorage::delete);
                purged++;
            } catch (RuntimeException e) {
                // 개인정보라 이메일/닉네임은 로그에 남기지 않는다 — id만 남긴다.
                log.error("탈퇴 회원 파기에 실패했습니다. userId={}", target.getId(), e);
            }
        }
        log.info("보관기간({}일)이 지난 탈퇴 회원 {}/{}명의 개인정보를 파기했습니다.", retentionDays, purged, targets.size());
        if (purged < targets.size()) {
            // 개인정보 파기는 법적 의무라 실패를 방치하면 안 된다. 실패한 사용자는 다음 실행에서 다시 대상이 되지만, 계속 실패하면 사람이 봐야 한다.
            alertNotifier.send("탈퇴 회원 파기 실패", (targets.size() - purged) + "명 파기 실패 (userId는 ERROR 로그 참고)");
        }
        return purged;
    }
}
