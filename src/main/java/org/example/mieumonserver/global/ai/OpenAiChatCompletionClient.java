package org.example.mieumonserver.global.ai;

import org.example.mieumonserver.global.ai.OpenAiChat.ChatResponse;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * OpenAI 답변 생성(Chat Completions) 연동. {@code ai.vendor=openai}일 때만 빈으로 등록된다.
 * 판정(등급 등)은 이미 {@link ChatPrompt}에 구조화되어 들어오므로, 여기서는 그 값을 그대로
 * 프롬프트에 박아 "AI가 새로 판정하지 않고 설명만 하도록" 강제한다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "openai")
public class OpenAiChatCompletionClient implements ChatCompletionClient {

    private static final String SYSTEM_INSTRUCTION =
            "너는 식품 성분 안내 챗봇이다. 분석 기준은 사용자 본인이나 가족(아이 포함)일 수 있으며 [분석 결과]의 '분석 기준' 줄을 따른다. "
                    + "사용자 메시지의 [분석 결과]와 [참고 자료]에 있는 내용만 근거로 답하고, 제공되지 않은 사실을 지어내지 마라. "
                    + "[분석 결과]가 없으면 일반적인 성분 지식만 답하고 특정 사람·제품에 대한 안전 여부를 단정하지 마라. "
                    + "답변은 한국어로, 3~4문장 이내로 간결하게 작성한다.";

    private final RestClient restClient;
    private final String model;

    public OpenAiChatCompletionClient(
            RestClient.Builder restClientBuilder,
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.chat-model}") String model) {
        this.restClient = restClientBuilder
                .baseUrl(OpenAiChat.BASE_URL)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        this.model = model;
    }

    @Override
    public String answer(ChatPrompt prompt) {
        try {
            ChatResponse response = restClient
                    .post()
                    .uri(OpenAiChat.PATH)
                    .body(OpenAiChat.request(model, SYSTEM_INSTRUCTION, renderPrompt(prompt)))
                    .retrieve()
                    .body(ChatResponse.class);
            String text = OpenAiChat.firstText(response);
            if (text == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "챗봇 응답이 비어 있습니다.");
            }
            return text;
        } catch (RestClientException e) {
            throw BusinessException.externalApiFailure("챗봇 답변 생성에 실패했습니다.", e);
        }
    }

    private String renderPrompt(ChatPrompt prompt) {
        StringBuilder sb = new StringBuilder("[질문]\n").append(prompt.question());

        if (prompt.personalized()) {
            sb.append("\n\n[분석 결과]");
            sb.append("\n분석 기준: ").append(prompt.subject());
            sb.append("\n종합 등급: ").append(prompt.overallGrade());
            sb.append("\n재확인 필요: ").append(prompt.needsReview());
            OpenAiChat.appendList(sb, "알레르기 주의 성분", prompt.allergyWarningIngredients());
            OpenAiChat.appendList(sb, "연령 주의", prompt.ageWarnings());
            OpenAiChat.appendList(sb, "그 외 주의 성분", prompt.cautionWarnings());
        }

        if (!prompt.knowledgeSnippets().isEmpty()) {
            sb.append("\n\n[참고 자료]");
            for (ChatPrompt.KnowledgeSnippet snippet : prompt.knowledgeSnippets()) {
                sb.append("\n- ").append(snippet.title()).append(": ").append(snippet.content());
                if (snippet.sourceOrg() != null) {
                    sb.append(" (출처: ").append(snippet.sourceOrg()).append(')');
                }
            }
        }
        return sb.toString();
    }
}
