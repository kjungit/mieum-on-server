package org.example.mieumonserver.global.ai;

import java.util.List;

/**
 * OpenAI Chat Completions API({@code POST /v1/chat/completions})의 요청/응답 스키마와 프롬프트 조립
 * 도우미. 챗봇 답변과 AI 설명이 같은 엔드포인트·모델을 쓰므로 클라이언트별로 중복 선언하지 않고
 * 여기 모아둔다.
 *
 * <p>응답에는 여기 정의하지 않은 필드(id, usage, refusal 등)도 오지만, 알 수 없는 프로퍼티는
 * 무시되므로 실제로 쓰는 것만 선언한다.
 */
final class OpenAiChat {

    static final String BASE_URL = "https://api.openai.com";
    static final String PATH = "/v1/chat/completions";

    private OpenAiChat() {}

    record ChatRequest(String model, List<Message> messages) {}

    record Message(String role, String content) {}

    record ChatResponse(List<Choice> choices) {}

    record Choice(Message message) {}

    /**
     * 지시문은 system 메시지로, 질문·분석 결과는 user 메시지로 보낸다 — 멀티턴 없이 한 번에 보낸다.
     */
    static ChatRequest request(String model, String systemInstruction, String userContent) {
        return new ChatRequest(
                model, List.of(new Message("system", systemInstruction), new Message("user", userContent)));
    }

    /**
     * {@code label: item1, item2} 형태로 덧붙인다. {@code items}가 없거나 비어 있으면 아무것도
     * 붙이지 않는다 — 두 클라이언트(AI 설명, 챗봇)가 프롬프트에 조건부 블록을 넣을 때 각자
     * 복사해 쓰다가 null 체크가 서로 어긋난 적이 있어 여기로 모았다.
     */
    static void appendList(StringBuilder sb, String label, List<String> items) {
        if (items != null && !items.isEmpty()) {
            sb.append("\n").append(label).append(": ").append(String.join(", ", items));
        }
    }

    /**
     * 첫 번째 선택지의 텍스트를 꺼낸다. 비어 있으면(모델이 답변을 거부해 content가 null인 경우 포함)
     * 호출자가 자신의 메시지로 예외를 던지도록 {@code null}을 반환한다.
     */
    static String firstText(ChatResponse response) {
        if (response == null
                || response.choices() == null
                || response.choices().isEmpty()
                || response.choices().get(0).message() == null) {
            return null;
        }
        String content = response.choices().get(0).message().content();
        return content == null || content.isBlank() ? null : content;
    }
}
