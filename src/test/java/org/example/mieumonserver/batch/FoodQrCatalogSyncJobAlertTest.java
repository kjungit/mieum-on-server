package org.example.mieumonserver.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.domain.product.service.FoodQrCatalogSyncService;
import org.example.mieumonserver.global.alert.AlertNotifier;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class FoodQrCatalogSyncJobAlertTest {

    @Test
    void 목록을_받지_못해_동기화가_실패하면_알림을_보낸다() {
        FoodQrCatalogSyncService syncService = mock(FoodQrCatalogSyncService.class);
        when(syncService.sync(anyInt())).thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "푸드QR 조회에 실패했습니다."));
        List<String> titles = new ArrayList<>();
        AlertNotifier notifier = (title, detail) -> titles.add(title);

        new FoodQrCatalogSyncJob(syncService, notifier, 500).run();

        assertThat(titles).containsExactly("푸드QR 카탈로그 동기화 실패");
    }
}
