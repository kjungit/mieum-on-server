package org.example.mieumonserver.global.ai;

import org.example.mieumonserver.global.exception.BusinessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredChatCompletionClient implements ChatCompletionClient {

    @Override
    public String answer(ChatPrompt prompt) {
        throw BusinessException.notConfigured("챗봇 답변 생성");
    }
}
