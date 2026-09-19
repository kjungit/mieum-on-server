package org.example.mieumonserver.domain.user.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import org.example.mieumonserver.domain.user.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    void deleteAllByUserId(Long userId);

    /** 만료된 토큰은 인증에 쓸 수 없으니 남겨둘 이유가 없다 — 정리 배치가 주기적으로 지운다. */
    long deleteAllByExpiresAtBefore(LocalDateTime threshold);
}
