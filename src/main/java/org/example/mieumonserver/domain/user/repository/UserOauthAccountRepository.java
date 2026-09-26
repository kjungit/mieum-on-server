package org.example.mieumonserver.domain.user.repository;

import org.example.mieumonserver.domain.user.entity.UserOauthAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserOauthAccountRepository extends JpaRepository<UserOauthAccount, Long> {

    void deleteAllByUserId(Long userId);
}
