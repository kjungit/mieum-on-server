package org.example.mieumonserver.global.ai;

import java.util.List;
import org.example.mieumonserver.global.ai.GeminiContents.GenerateResponse;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Gemini 기반 AI 설명 생성. {@code ai.vendor=gemini}일 때만 빈으로 등록되며, 챗봇과 같은
 * generateContent 엔드포인트·모델을 쓴다.
 *
 * <p><b>AI는 판정하지 않는다</b>(기획서 v1 3장): 등급·경고는 이미 규칙 기반으로 결정되어
 * {@link AiExplanationPrompt}에 담겨 들어온다. 프롬프트에 그 값을 그대로 박고 새로 판단하지
 * 말라고 못박아, 모델이 등급을 뒤집거나 없는 성분을 지어내지 못하게 한다.
 */
@Component
@ConditionalOnProperty(name = "ai.vendor", havingValue = "gemini")
public class GeminiAiExplanationClient implements AiExplanationClient {

    private static final String SYSTEM_INSTRUCTION =
            "너는 이유식/유아식 분석 결과를 보호자에게 설명하는 도우미다. 아래 [분석 결과]는 이미 규칙 기반으로 "
                    + "확정된 값이다. 등급을 새로 판단하거나 뒤집지 말고, 주어지지 않은 성분·수치·근거를 지어내지 마라. "
                    + "왜 이런 결과가 나왔는지를 보호자가 이해할 수 있게 풀어 설명한다. "
                    + "답변은 한국어로, 3~4문장 이내로 간결하게 작성한다.";

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public GeminiAiExplanationClient(
            RestClient.Builder restClientBuilder,
            @Value("${ai.gemini.api-key}") String apiKey,
            @Value("${ai.gemini.chat-model}") String model) {
        this.restClient =
                restClientBuilder.baseUrl("https://generativelanguage.googleapis.com").build();
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public String explain(AiExplanationPrompt prompt) {
        try {
            GenerateResponse response = restClient
                    .post()
                    .uri("/v1beta/models/{model}:generateContent?key={apiKey}", model, apiKey)
                    .body(GeminiContents.singleTextRequest(renderPrompt(prompt)))
                    .retrieve()
                    .body(GenerateResponse.class);
            String text = GeminiContents.firstText(response);
            if (text == null) {
                throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "AI 설명 응답이 비어 있습니다.");
            }
            return text;
        } catch (RestClientException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "AI 설명 생성에 실패했습니다.");
        }
    }

    private String renderPrompt(AiExplanationPrompt prompt) {
        StringBuilder sb = new StringBuilder(SYSTEM_INSTRUCTION);
        sb.append("\n\n[분석 결과]");
        sb.append("\n제품명: ").append(prompt.productName());
        sb.append("\n종합 등급: ").append(prompt.overallGrade());
        sb.append("\n재확인 필요: ").append(prompt.needsReview());
        appendList(sb, "알레르기 주의 성분", prompt.allergyWarningIngredients());
        appendList(sb, "알레르기 재확인 필요 성분", prompt.allergyNeedsReviewIngredients());
        appendList(sb, "연령 주의", prompt.ageWarnings());
        appendList(sb, "그 외 주의 성분", prompt.cautionWarnings());
        appendList(sb, "영양 기준 초과", prompt.nutritionWarnings());
        return sb.toString();
    }

    private void appendList(StringBuilder sb, String label, List<String> items) {
        if (items != null && !items.isEmpty()) {
            sb.append("\n").append(label).append(": ").append(String.join(", ", items));
        }
    }
}
