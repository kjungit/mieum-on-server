package org.example.mieumonserver.domain.activity.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.entity.Favorite;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    Slice<Favorite> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT f.productId FROM Favorite f WHERE f.userId = :userId")
    List<Long> findProductIdsByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    Optional<Favorite> findByUserIdAndProductId(Long userId, Long productId);

    void deleteAllByUserId(Long userId);
}
