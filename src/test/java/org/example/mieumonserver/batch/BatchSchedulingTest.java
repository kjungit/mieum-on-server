package org.example.mieumonserver.batch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;

/**
 * 나머지 테스트는 {@code app.batch.enabled=false}로 돌기 때문에 스케줄 등록 경로가 한 번도
 * 검증되지 않는다. cron 식이 잘못돼 있으면 기동 시점에야 터지므로 여기서 켜고 확인한다.
 */
@SpringBootTest(properties = "app.batch.enabled=true")
class BatchSchedulingTest {

    @Autowired
    private ScheduledTaskHolder scheduledTaskHolder;

    @Test
    void 배치를_켜면_두_작업이_모두_등록된다() {
        Set<ScheduledTask> tasks = scheduledTaskHolder.getScheduledTasks();

        assertThat(tasks).hasSizeGreaterThanOrEqualTo(2);
        assertThat(tasks.toString())
                .contains("ExpiredRefreshTokenCleanupJob")
                .contains("WithdrawnUserPurgeJob");
    }
}
