package org.example.mieumonserver.global.oauth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class NotConfiguredOAuth2ClientTest {

    private final NotConfiguredOAuth2Client client = new NotConfiguredOAuth2Client("카카오");

    @Test
    void 인가_URL_생성을_호출하면_설정되지_않았다는_예외를_던진다() {
        assertThatThrownBy(() -> client.buildAuthorizationUrl("state", "http://localhost/callback"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }

    @Test
    void 사용자_정보_조회를_호출하면_설정되지_않았다는_예외를_던진다() {
        assertThatThrownBy(() -> client.fetchUserInfo("code", "http://localhost/callback"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
