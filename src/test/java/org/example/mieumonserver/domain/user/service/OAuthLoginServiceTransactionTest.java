package org.example.mieumonserver.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.example.mieumonserver.domain.user.dto.response.TokenResponse;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.domain.user.util.RefreshTokenHasher;
import org.example.mieumonserver.global.oauth.OneTimeCodeStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 클래스 레벨 {@code @Transactional}을 일부러 달지 않는다 — 테스트가 쓰기 트랜잭션을 미리 열어두면
 * 서비스의 readOnly 트랜잭션 경계가 가려져서, 실제 요청에서만 나는 "readOnly 트랜잭션 안의 INSERT"
 * 실패를 잡을 수 없다(CI의 PostgreSQL은 이 INSERT를 거부한다).
 */
@SpringBootTest
class OAuthLoginServiceTransactionTest {

    @Autowired
    private OAuthLoginService oAuthLoginService;

    @Autowired
    private OneTimeCodeStore oneTimeCodeStore;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Long userId;

    @AfterEach
    void tearDown() {
        if (userId != null) {
            transactionTemplate.executeWithoutResult(status -> {
                refreshTokenRepository.deleteAllByUserId(userId);
                userRepository.deleteById(userId);
            });
        }
    }

    @Test
    void 교환코드로_발급한_refresh_토큰이_저장된다() {
        User user = userRepository.save(User.builder()
                .email("oauth-tx@mieumon.com")
                .nickname("보호자")
                .build());
        userId = user.getId();
        String code = oneTimeCodeStore.issue(String.valueOf(userId), Duration.ofSeconds(60));

        TokenResponse response = oAuthLoginService.exchangeCode(code);

        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenHasher.hash(response.refreshToken())))
                .isPresent();
    }
}
