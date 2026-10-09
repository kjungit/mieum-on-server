package org.example.mieumonserver.global.ai;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * AI 연동이 설정되지 않은 상태의 기본 구현체 — {@link NotConfiguredChatCompletionClient}와
 * 동일한 패턴. 앱은 정상 기동하지만 실제로 호출하면 설정이 안 되어 있다는 걸 명확히 알려준다.
 * {@code ai.vendor=gemini}면 {@link GeminiAiExplanationClient}가 대신 등록된다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredAiExplanationClient implements AiExplanationClient {

    @Override
    public String explain(AiExplanationPrompt prompt) {
        throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "AI 설명 생성 연동이 아직 설정되지 않았습니다.");
    }
}
