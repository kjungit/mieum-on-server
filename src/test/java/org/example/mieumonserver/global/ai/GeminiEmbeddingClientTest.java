package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class GeminiEmbeddingClientTest {

    private MockRestServiceServer server;
    private GeminiEmbeddingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiEmbeddingClient(builder, "test-api-key", "text-embedding-004");
    }

    @Test
    void 임베딩_벡터를_추출한다() {
        server.expect(requestTo(containsString("/v1beta/models/text-embedding-004:embedContent")))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andRespond(withSuccess(
                        """
                        {"embedding":{"values":[0.1,0.2,0.3]}}
                        """,
                        MediaType.APPLICATION_JSON));

        float[] embedding = client.embed("우유");

        assertThat(embedding).containsExactly(0.1f, 0.2f, 0.3f);
        server.verify();
    }

    @Test
    void embedding_객체가_없으면_예외를_던진다() {
        server.expect(requestTo(containsString(":embedContent")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embed("우유"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 응답이 비어 있습니다.");
    }

    /**
     * embedding 객체는 있는데 values 필드가 빠진 기형 응답을 재현한다 — 이전에는 여기서
     * values.size() 호출 시 미처리 NullPointerException이 났다.
     */
    @Test
    void embedding_값이_없으면_NPE_대신_예외를_던진다() {
        server.expect(requestTo(containsString(":embedContent")))
                .andRespond(withSuccess("{\"embedding\":{}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.embed("우유"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(containsString(":embedContent"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.embed("우유"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("임베딩 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
