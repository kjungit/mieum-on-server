package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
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

class GeminiAiExplanationClientTest {

    private MockRestServiceServer server;
    private GeminiAiExplanationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiAiExplanationClient(builder, "test-api-key", "gemini-2.0-flash");
    }

    private AiExplanationPrompt prompt() {
        return new AiExplanationPrompt(
                "오늘밥상 파채양념",
                "WARNING",
                true,
                List.of("대두"),
                List.of("밀"),
                List.of("제조사 권장 연령(36개월 이상) 미만"),
                List.of("나트륨"),
                List.of("100g당 나트륨 50mg을 넘습니다."));
    }

    @Test
    void 모델은_uri에_api_key는_헤더에_담아_호출한다() {
        server.expect(requestTo(containsString("/v1beta/models/gemini-2.0-flash:generateContent")))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"대두가 들어 있어 주의가 필요합니다."}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThat(client.explain(prompt())).isEqualTo("대두가 들어 있어 주의가 필요합니다.");
        server.verify();
    }

    @Test
    void 규칙으로_확정된_판정값을_프롬프트에_그대로_담는다() {
        server.expect(requestTo(containsString(":generateContent")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("종합 등급: WARNING")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("제품명: 오늘밥상 파채양념")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("알레르기 주의 성분: 대두")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("알레르기 재확인 필요 성분: 밀")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("그 외 주의 성분: 나트륨")))
                .andExpect(jsonPath("$.contents[0].parts[0].text")
                        .value(containsString("영양 기준 초과: 100g당 나트륨 50mg을 넘습니다.")))
                .andExpect(jsonPath("$.contents[0].parts[0].text")
                        .value(containsString("등급을 새로 판단하거나 뒤집지 말고")))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"설명"}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        client.explain(prompt());

        server.verify();
    }

    @Test
    void 비어있는_목록은_프롬프트에_넣지_않는다() {
        server.expect(requestTo(containsString(":generateContent")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.not(
                        containsString("알레르기 주의 성분"))))
                .andRespond(withSuccess(
                        """
                        {"candidates":[{"content":{"parts":[{"text":"설명"}]}}]}
                        """,
                        MediaType.APPLICATION_JSON));

        client.explain(
                new AiExplanationPrompt("제품", "SAFE", false, List.of(), List.of(), List.of(), List.of(), List.of()));

        server.verify();
    }

    @Test
    void 후보가_비어있으면_예외를_던진다() {
        server.expect(requestTo(containsString(":generateContent")))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.explain(prompt()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("AI 설명 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(containsString(":generateContent"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.explain(prompt()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("AI 설명 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
