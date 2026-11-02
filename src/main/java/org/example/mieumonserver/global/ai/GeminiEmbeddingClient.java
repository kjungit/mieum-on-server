package org.example.mieumonserver.global.ai;

import java.util.List;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Gemini 임베딩 API(embedContent) 연동. {@code ai.vendor=gemini}일 때만 빈으로 등록되고, 그 외에는
 * {@link NotConfiguredEmbeddingClient}가 대신 등록된다.
 *
 * <p><b>중요</b>: 모델의 실제 출력 차원(text-embedding-004 기준 768)이 knowledge_chunks.embedding의
 * vector 차원(V10__add_chat_rag.sql)과 반드시 일치해야 한다 — 다른 임베딩 모델로 바꾸면 마이그레이션도
 * 함께 갱신해야 한다. 요청/응답 스키마는 Google Generative Language API v1beta 기준으로 작성했으며,
 * 실제 연동 전 최신 API 문서로 한 번 더 검증이 필요하다 — 벤더가 스펙을 바꾸면 이 클래스만 고치면
 * 되도록 {@link EmbeddingClient} 인터페이스 뒤에 격리해뒀다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "gemini")
public class GeminiEmbeddingClient implements EmbeddingClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public GeminiEmbeddingClient(
            RestClient.Builder restClientBuilder,
            @Value("${ai.gemini.api-key}") String apiKey,
            @Value("${ai.gemini.embedding-model}") String model) {
        this.restClient =
                restClientBuilder.baseUrl("https://generativelanguage.googleapis.com").build();
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public float[] embed(String text) {
        try {
            EmbedResponse response = restClient
                    .post()
                    .uri("/v1beta/models/{model}:embedContent", model)
                    .header("x-goog-api-key", apiKey)
                    .body(new EmbedRequest("models/" + model, new Content(List.of(new Part(text)))))
                    .retrieve()
                    .body(EmbedResponse.class);
            if (response == null || response.embedding() == null || response.embedding().values() == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "임베딩 응답이 비어 있습니다.");
            }
            List<Float> values = response.embedding().values();
            float[] embedding = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                embedding[i] = values.get(i);
            }
            return embedding;
        } catch (RestClientException e) {
            throw BusinessException.externalApiFailure("임베딩 생성에 실패했습니다.", e);
        }
    }

    private record EmbedRequest(String model, Content content) {}

    private record Content(List<Part> parts) {}

    private record Part(String text) {}

    private record EmbedResponse(Embedding embedding) {}

    private record Embedding(List<Float> values) {}
}
