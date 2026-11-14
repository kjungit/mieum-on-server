package org.example.mieumonserver.domain.user.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findAllByStatusAndWithdrawnAtBefore(UserStatus status, LocalDateTime threshold);
}
