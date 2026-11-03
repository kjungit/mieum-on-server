package org.example.mieumonserver.global.ai;

import java.util.List;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * OpenAI 임베딩 API({@code POST /v1/embeddings}) 연동. {@code ai.vendor=openai}일 때만 빈으로
 * 등록되고, 그 외에는 {@link NotConfiguredEmbeddingClient}가 대신 등록된다.
 *
 * <p><b>중요</b>: knowledge_chunks.embedding 컬럼은 {@code vector(768)}이다(V10__add_chat_rag.sql).
 * text-embedding-3 계열은 기본 1536/3072차원이지만 {@code dimensions} 파라미터로 줄일 수 있어서
 * {@link #DIMENSIONS}를 항상 요청에 담는다. 이 값을 바꾸려면 마이그레이션도 함께 바꾸고 재색인해야
 * 한다. 응답 차원이 다르면 DB에 넣기 전에 여기서 실패시킨다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "openai")
public class OpenAiEmbeddingClient implements EmbeddingClient {

    static final int DIMENSIONS = 768;

    private final RestClient restClient;
    private final String model;

    public OpenAiEmbeddingClient(
            RestClient.Builder restClientBuilder,
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.embedding-model}") String model) {
        this.restClient = restClientBuilder
                .baseUrl(OpenAiChat.BASE_URL)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        this.model = model;
    }

    @Override
    public float[] embed(String text) {
        try {
            EmbedResponse response = restClient
                    .post()
                    .uri("/v1/embeddings")
                    .body(new EmbedRequest(model, text, DIMENSIONS))
                    .retrieve()
                    .body(EmbedResponse.class);
            if (response == null
                    || response.data() == null
                    || response.data().isEmpty()
                    || response.data().get(0).embedding() == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "임베딩 응답이 비어 있습니다.");
            }
            List<Float> values = response.data().get(0).embedding();
            if (values.size() != DIMENSIONS) {
                throw new BusinessException(
                        ErrorCode.EXTERNAL_API_ERROR,
                        "임베딩 차원이 " + DIMENSIONS + "이 아닙니다(" + values.size() + ").");
            }
            float[] embedding = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                embedding[i] = values.get(i);
            }
            return embedding;
        } catch (RestClientException e) {
            throw BusinessException.externalApiFailure("임베딩 생성에 실패했습니다.", e);
        }
    }

    private record EmbedRequest(String model, String input, int dimensions) {}

    private record EmbedResponse(List<EmbeddingData> data) {}

    private record EmbeddingData(List<Float> embedding) {}
}
