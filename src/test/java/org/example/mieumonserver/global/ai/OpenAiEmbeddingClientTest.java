package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Collections;
import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class OpenAiEmbeddingClientTest {

    private static final String URL = "https://api.openai.com/v1/embeddings";

    private MockRestServiceServer server;
    private OpenAiEmbeddingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiEmbeddingClient(builder, "test-api-key", "text-embedding-3-small");
    }

    private static String vector(int size) {
        return "[" + String.join(",", Collections.nCopies(size, "0.25")) + "]";
    }

    @Test
    void DB_컬럼에_맞춰_768차원을_요청하고_벡터를_꺼낸다() {
        server.expect(requestTo(URL))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(jsonPath("$.model").value("text-embedding-3-small"))
                .andExpect(jsonPath("$.input").value("대두 알레르기"))
                .andExpect(jsonPath("$.dimensions").value(768))
                .andRespond(withSuccess(
                        """
                        {"object":"list","data":[{"object":"embedding","index":0,"embedding":%s}],
                         "model":"text-embedding-3-small","usage":{"prompt_tokens":5,"total_tokens":5}}
                        """.formatted(vector(768)),
                        MediaType.APPLICATION_JSON));

        float[] embedding = client.embed("대두 알레르기");

        assertThat(embedding).hasSize(768);
        assertThat(embedding[0]).isEqualTo(0.25f);
        server.verify();
    }

    @Test
    void 차원이_다르면_DB에_넣기_전에_예외를_던진다() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess(
                        "{\"data\":[{\"embedding\":%s}]}".formatted(vector(1536)), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embed("텍스트"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 차원이 768이 아닙니다(1536)");
    }

    @Test
    void data가_비어있으면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embed("텍스트"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.embed("텍스트"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
