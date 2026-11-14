package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class OpenAiChatCompletionClientTest {

    private static final String URL = "https://api.openai.com/v1/chat/completions";

    private MockRestServiceServer server;
    private OpenAiChatCompletionClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiChatCompletionClient(builder, "test-api-key", "gpt-4.1-mini");
    }

    private static String reply(String content) {
        // 실제 응답처럼 쓰지 않는 필드(id, usage, refusal 등)를 함께 넣어 무시되는지도 확인한다.
        return """
                {"id":"chatcmpl-1","object":"chat.completion","model":"gpt-4.1-mini",
                 "choices":[{"index":0,"message":{"role":"assistant","content":%s,"refusal":null},"finish_reason":"stop"}],
                 "usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}
                """.formatted(content == null ? "null" : "\"" + content + "\"");
    }

    private static ChatPrompt knowledgeQuestion(String question) {
        return new ChatPrompt(null, question, false, null, false, List.of(), List.of(), List.of(), List.of());
    }

    @Test
    void 키는_Bearer_헤더로_지시문은_system_질문은_user_메시지로_보낸다() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(jsonPath("$.model").value("gpt-4.1-mini"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[0].content").value(containsString("성분 안내 챗봇")))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("돌 전 아기에게 꿀은?")))
                .andRespond(withSuccess(reply("돌 전에는 피하는 것이 좋습니다."), MediaType.APPLICATION_JSON));

        String answer = client.answer(knowledgeQuestion("돌 전 아기에게 꿀은?"));

        assertThat(answer).isEqualTo("돌 전에는 피하는 것이 좋습니다.");
        server.verify();
    }

    @Test
    void 개인화가_아니면_분석_결과_블록을_넣지_않는다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.messages[1].content").value(not(containsString("[분석 결과]"))))
                .andExpect(jsonPath("$.messages[1].content").value(not(containsString("종합 등급:"))))
                .andRespond(withSuccess(reply("답변"), MediaType.APPLICATION_JSON));

        client.answer(new ChatPrompt(null, "질문", false, "WARNING", true, List.of("대두"), List.of(), List.of(), List.of()));

        server.verify();
    }

    @Test
    void 개인화면_분석_결과와_참고_자료를_함께_담는다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("종합 등급: WARNING")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("알레르기 주의 성분: 대두")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("출처: 식약처")))
                .andRespond(withSuccess(reply("답변"), MediaType.APPLICATION_JSON));

        client.answer(new ChatPrompt(null, 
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
    void 선택지가_비어있으면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(knowledgeQuestion("질문")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("챗봇 응답이 비어 있습니다.");
    }

    @Test
    void 모델이_답변을_거부해_content가_없으면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withSuccess(reply(null), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(knowledgeQuestion("질문")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("챗봇 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.answer(knowledgeQuestion("질문")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("챗봇 답변 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
