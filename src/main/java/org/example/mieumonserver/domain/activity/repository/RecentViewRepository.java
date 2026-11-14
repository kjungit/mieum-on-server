package org.example.mieumonserver.domain.activity.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.entity.RecentView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecentViewRepository extends JpaRepository<RecentView, Long> {

    List<RecentView> findTop20ByUserIdOrderByViewedAtDesc(Long userId);

    Optional<RecentView> findByUserIdAndProductId(Long userId, Long productId);

    void deleteAllByUserId(Long userId);
}
