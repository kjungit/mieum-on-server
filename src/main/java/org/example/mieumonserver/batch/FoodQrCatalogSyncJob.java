package org.example.mieumonserver.batch;

import org.example.mieumonserver.domain.product.service.FoodQrCatalogSyncService;
import org.example.mieumonserver.domain.product.service.FoodQrCatalogSyncService.SyncResult;
import org.example.mieumonserver.global.alert.AlertNotifier;
import org.example.mieumonserver.global.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 푸드QR 제품 목록을 자체 DB와 맞춰 제품명 검색에 걸리게 한다(기획서 v1 §11.1 이슈#14). 비교·저장 규칙은
 * {@link FoodQrCatalogSyncService} 참고. 푸드QR 연동이 설정된 경우({@code foodqr.vendor=portal})에만 등록된다.
 */
@Component
@ConditionalOnProperty(name = "foodqr.vendor", havingValue = "portal")
public class FoodQrCatalogSyncJob {

    private static final Logger log = LoggerFactory.getLogger(FoodQrCatalogSyncJob.class);

    private final FoodQrCatalogSyncService syncService;
    private final AlertNotifier alertNotifier;
    private final int maxProductsPerRun;

    public FoodQrCatalogSyncJob(
            FoodQrCatalogSyncService syncService,
            AlertNotifier alertNotifier,
            @Value("${app.foodqr-sync.max-products-per-run:500}") int maxProductsPerRun) {
        this.syncService = syncService;
        this.alertNotifier = alertNotifier;
        this.maxProductsPerRun = maxProductsPerRun;
    }

    @Scheduled(cron = "${app.batch.foodqr-catalog-sync-cron:0 0 5 * * *}", zone = "Asia/Seoul")
    public void run() {
        try {
            SyncResult result = syncService.sync(maxProductsPerRun);
            log.info(
                    "푸드QR 카탈로그 동기화: 목록 {}건, 갱신 {}/{}건, 신규 {}/{}건, 실패 {}건, 다음으로 미룸 {}건",
                    result.catalogSize(), result.refreshed(), result.outdated(), result.imported(), result.missing(),
                    result.failed(), result.remaining());
        } catch (BusinessException e) {
            // cause(ResourceAccessException)의 메시지에 요청 URL이 통째로 들어 있어 스택트레이스를 찍지 않는다.
            log.warn("푸드QR 카탈로그 동기화 실패 — 목록을 받지 못했습니다: {}", e.getMessage());
            // 하루 한 번 도는 배치라 실패하면 다음 날까지 아무도 모른다 — 바로 알린다.
            alertNotifier.send("푸드QR 카탈로그 동기화 실패", "목록을 받지 못했습니다: " + e.getMessage());
        }
    }
}
