package org.example.mieumonserver.global.ai;

import java.util.List;

/**
 * Gemini {@code generateContent} API의 요청/응답 스키마. 챗봇 답변과 AI 설명이 같은
 * 엔드포인트를 쓰므로 클라이언트별로 중복 선언하지 않고 여기 모아둔다.
 *
 * <p>응답에는 여기 정의하지 않은 필드(safetyRatings, usageMetadata 등)도 오지만,
 * 알 수 없는 프로퍼티는 무시되므로 실제로 쓰는 것만 선언한다.
 */
final class GeminiContents {

    private GeminiContents() {}

    record GenerateRequest(List<Content> contents) {}

    record Content(List<Part> parts) {}

    record Part(String text) {}

    record GenerateResponse(List<Candidate> candidates) {}

    record Candidate(Content content) {}

    /**
     * 단일 텍스트 프롬프트 요청을 만든다 — 두 클라이언트 모두 멀티턴 없이 한 번에 보낸다.
     */
    static GenerateRequest singleTextRequest(String text) {
        return new GenerateRequest(List.of(new Content(List.of(new Part(text)))));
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
     * 첫 번째 후보의 텍스트를 꺼낸다. 비어 있으면 호출자가 자신의 메시지로 예외를 던지도록
     * {@code null}을 반환한다.
     */
    static String firstText(GenerateResponse response) {
        if (response == null
                || response.candidates() == null
                || response.candidates().isEmpty()
                || response.candidates().get(0).content() == null
                || response.candidates().get(0).content().parts() == null
                || response.candidates().get(0).content().parts().isEmpty()) {
            return null;
        }
        return response.candidates().get(0).content().parts().get(0).text();
    }
}
