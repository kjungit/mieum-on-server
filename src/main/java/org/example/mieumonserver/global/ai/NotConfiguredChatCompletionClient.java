package org.example.mieumonserver.global.ai;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredChatCompletionClient implements ChatCompletionClient {

    @Override
    public String answer(ChatPrompt prompt) {
        throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "챗봇 답변 생성 연동이 아직 설정되지 않았습니다.");
    }
}
