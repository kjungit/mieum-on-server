package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class NotConfiguredAiExplanationClientTest {

    @Test
    void 호출하면_설정되지_않았다는_예외를_던진다() {
        NotConfiguredAiExplanationClient client = new NotConfiguredAiExplanationClient();
        AiExplanationPrompt prompt =
                new AiExplanationPrompt("제품", "GREEN", false, List.of(), List.of(), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> client.explain(prompt))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
