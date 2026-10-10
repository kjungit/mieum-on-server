package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class NotConfiguredEmbeddingClientTest {

    @Test
    void 호출하면_설정되지_않았다는_예외를_던진다() {
        NotConfiguredEmbeddingClient client = new NotConfiguredEmbeddingClient();

        assertThatThrownBy(() -> client.embed("텍스트"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
