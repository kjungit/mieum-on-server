package org.example.mieumonserver.global.ai;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * AI 벤더가 아직 설정되지 않았을 때의 기본 구현체 — {@code NotConfiguredOcrClient}와 동일 패턴.
 * {@code ai.vendor=gemini}면 Gemini 구현체가 대신 등록된다(다른 벤더 구현체는 아직 없다).
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredEmbeddingClient implements EmbeddingClient {

    @Override
    public float[] embed(String text) {
        throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "임베딩 연동이 아직 설정되지 않았습니다.");
    }
}
