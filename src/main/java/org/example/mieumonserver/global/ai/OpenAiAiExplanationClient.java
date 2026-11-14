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
 * OpenAI 기반 AI 설명 생성. {@code ai.vendor=openai}일 때만 빈으로 등록되며, 챗봇과 같은
 * Chat Completions 엔드포인트·모델을 쓴다.
 *
 * <p><b>AI는 판정하지 않는다</b>(기획서 v1 3장): 등급·경고는 이미 규칙 기반으로 결정되어
 * {@link AiExplanationPrompt}에 담겨 들어온다. 프롬프트에 그 값을 그대로 박고 새로 판단하지
 * 말라고 못박아, 모델이 등급을 뒤집거나 없는 성분을 지어내지 못하게 한다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "openai")
public class OpenAiAiExplanationClient implements AiExplanationClient {

    private static final String SYSTEM_INSTRUCTION =
            "너는 식품 성분 분석 결과를 사용자에게 설명하는 도우미다. 분석 기준은 사용자 본인이나 가족(아이 포함)일 수 있다. 사용자 메시지의 [분석 결과]는 이미 규칙 기반으로 "
                    + "확정된 값이다. 등급을 새로 판단하거나 뒤집지 말고, 주어지지 않은 성분·수치·근거를 지어내지 마라. "
                    + "왜 이런 결과가 나왔는지를 사용자가 이해할 수 있게 풀어 설명한다. "
                    + "답변은 한국어로, 3~4문장 이내로 간결하게 작성한다.";

    private final RestClient restClient;
    private final String model;

    public OpenAiAiExplanationClient(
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
    public String explain(AiExplanationPrompt prompt) {
        try {
            ChatResponse response = restClient
                    .post()
                    .uri(OpenAiChat.PATH)
                    .body(OpenAiChat.request(model, SYSTEM_INSTRUCTION, renderPrompt(prompt)))
                    .retrieve()
                    .body(ChatResponse.class);
            String text = OpenAiChat.firstText(response);
            if (text == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "AI 설명 응답이 비어 있습니다.");
            }
            return text;
        } catch (RestClientException e) {
            throw BusinessException.externalApiFailure("AI 설명 생성에 실패했습니다.", e);
        }
    }

    private String renderPrompt(AiExplanationPrompt prompt) {
        StringBuilder sb = new StringBuilder("[분석 결과]");
        sb.append("\n분석 기준: ").append(prompt.subject());
        sb.append("\n제품명: ").append(prompt.productName());
        sb.append("\n종합 등급: ").append(prompt.overallGrade());
        sb.append("\n재확인 필요: ").append(prompt.needsReview());
        OpenAiChat.appendList(sb, "알레르기 주의 성분", prompt.allergyWarningIngredients());
        OpenAiChat.appendList(sb, "알레르기 재확인 필요 성분", prompt.allergyNeedsReviewIngredients());
        OpenAiChat.appendList(sb, "연령 주의", prompt.ageWarnings());
        OpenAiChat.appendList(sb, "그 외 주의 성분", prompt.cautionWarnings());
        OpenAiChat.appendList(sb, "영양 기준 초과", prompt.nutritionWarnings());
        return sb.toString();
    }
}
