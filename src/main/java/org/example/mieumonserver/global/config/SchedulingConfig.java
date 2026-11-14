package org.example.mieumonserver.global.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 스케줄 작업({@code batch} 패키지) 활성화. {@code app.batch.enabled=false}면 @Scheduled 등록
 * 자체가 일어나지 않는다 — 테스트와, 여러 인스턴스 중 배치를 돌리지 않을 인스턴스에서 끈다.
 *
 * <p><b>다중 인스턴스 주의</b>: Spring의 @Scheduled는 인스턴스마다 독립적으로 돈다. 서버를 2대
 * 이상 띄우면 같은 배치가 중복 실행되므로, 그때는 한 대에서만 켜거나 분산 락을 도입해야 한다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.batch.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {}
