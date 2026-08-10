package org.example.mieumonserver.domain.activity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * P1 — MVP(P0) 범위 아님. 사용자 x 제품 조합당 한 행을 유지하고, 다시 볼 때마다 viewedAt을
 * 갱신하는 방식(upsert)을 전제로 한다 — 조회 이력을 전부 남기는 로그 테이블이 아니다.
 */
@Entity
@Table(
        name = "recent_views",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecentView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt;

    @Builder
    private RecentView(Long userId, Long productId) {
        this.userId = userId;
        this.productId = productId;
        this.viewedAt = LocalDateTime.now();
    }

    public void refreshViewedAt() {
        this.viewedAt = LocalDateTime.now();
    }
}
