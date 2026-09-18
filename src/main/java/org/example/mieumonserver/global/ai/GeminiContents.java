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
