package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class GeminiChatCompletionClientTest {

    private MockRestServiceServer server;
    private GeminiChatCompletionClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiChatCompletionClient(builder, "test-api-key", "gemini-2.0-flash");
    }

    @Test
    void 답변_텍스트를_추출한다() {
        server.expect(requestTo(containsString("/v1beta/models/gemini-2.0-flash:generateContent")))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("돌 전 아기에게 꿀은?")))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"돌 전에는 피하는 것이 좋습니다."}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        String answer = client.answer(new ChatPrompt(
                "돌 전 아기에게 꿀은?", false, null, false, List.of(), List.of(), List.of(), List.of()));

        assertThat(answer).isEqualTo("돌 전에는 피하는 것이 좋습니다.");
        server.verify();
    }

    @Test
    void 개인화가_아니면_분석_결과_블록을_넣지_않는다() {
        server.expect(requestTo(containsString(":generateContent")))
                // 시스템 지시문 자체에 "[분석 결과]"라는 말이 들어 있으므로, 실제로 값이 채워졌을 때만
                // 나타나는 필드로 검증한다.
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(not(containsString("종합 등급:"))))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(not(containsString("알레르기 주의 성분:"))))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"답변"}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        client.answer(new ChatPrompt("질문", false, "WARNING", true, List.of("대두"), List.of(), List.of(), List.of()));

        server.verify();
    }

    @Test
    void 개인화면_분석_결과와_참고_자료를_함께_담는다() {
        server.expect(requestTo(containsString(":generateContent")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("종합 등급: WARNING")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("알레르기 주의 성분: 대두")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("출처: 식약처")))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"답변"}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        client.answer(new ChatPrompt(
                "질문",
                true,
                "WARNING",
                true,
                List.of("대두"),
                List.of(),
                List.of(),
                List.of(new ChatPrompt.KnowledgeSnippet("대두 알레르기", "내용", "식약처", "https://example.test"))));

        server.verify();
    }

    @Test
    void 후보가_비어있으면_예외를_던진다() {
        server.expect(requestTo(containsString(":generateContent")))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(
                        new ChatPrompt("질문", false, null, false, List.of(), List.of(), List.of(), List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("챗봇 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(containsString(":generateContent"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.answer(
                        new ChatPrompt("질문", false, null, false, List.of(), List.of(), List.of(), List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("챗봇 답변 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
