package org.example.mieumonserver.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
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

class OpenAiAiExplanationClientTest {

    private static final String URL = "https://api.openai.com/v1/chat/completions";
    private static final String REPLY =
            """
            {"choices":[{"index":0,"message":{"role":"assistant","content":"대두가 들어 있어 주의가 필요합니다."}}]}
            """;

    private MockRestServiceServer server;
    private OpenAiAiExplanationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OpenAiAiExplanationClient(builder, "test-api-key", "gpt-4.1-mini");
    }

    private static AiExplanationPrompt warningPrompt() {
        return new AiExplanationPrompt("아이 서준(14개월)", 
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
    void 키는_Bearer_헤더로_보내고_설명_텍스트를_꺼낸다() {
        server.expect(requestTo(URL))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(jsonPath("$.model").value("gpt-4.1-mini"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[0].content").value(containsString("등급을 새로 판단하거나 뒤집지 말고")))
                .andRespond(withSuccess(REPLY, MediaType.APPLICATION_JSON));

        assertThat(client.explain(warningPrompt())).isEqualTo("대두가 들어 있어 주의가 필요합니다.");
        server.verify();
    }

    @Test
    void 규칙으로_확정된_판정값을_프롬프트에_그대로_담는다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("제품명: 오늘밥상 파채양념")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("종합 등급: WARNING")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("알레르기 주의 성분: 대두")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("알레르기 재확인 필요 성분: 밀")))
                .andExpect(jsonPath("$.messages[1].content").value(containsString("영양 기준 초과: 100g당 나트륨 50mg을 넘습니다.")))
                .andRespond(withSuccess(REPLY, MediaType.APPLICATION_JSON));

        client.explain(warningPrompt());

        server.verify();
    }

    @Test
    void 비어있는_목록은_프롬프트에_넣지_않는다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.messages[1].content").value(not(containsString("알레르기 주의 성분:"))))
                .andExpect(jsonPath("$.messages[1].content").value(not(containsString("영양 기준 초과:"))))
                .andRespond(withSuccess(REPLY, MediaType.APPLICATION_JSON));

        client.explain(
                new AiExplanationPrompt("아이 서준(14개월)", "제품", "SAFE", false, List.of(), List.of(), List.of(), List.of(), List.of()));

        server.verify();
    }

    @Test
    void 선택지가_비어있으면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.explain(warningPrompt()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("AI 설명 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.explain(warningPrompt()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("AI 설명 생성에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
