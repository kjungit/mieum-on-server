package org.example.mieumonserver.domain.user.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.user.entity.OauthProvider;
import org.example.mieumonserver.domain.user.entity.UserOauthAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserOauthAccountRepository extends JpaRepository<UserOauthAccount, Long> {

    Optional<UserOauthAccount> findByProviderAndProviderUserId(OauthProvider provider, String providerUserId);

    void deleteAllByUserId(Long userId);

    List<UserOauthAccount> findAllByUserId(Long userId);
}
