package org.example.mieumonserver.domain.activity.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.entity.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    List<Favorite> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    Optional<Favorite> findByUserIdAndProductId(Long userId, Long productId);

    void deleteAllByUserId(Long userId);
}
