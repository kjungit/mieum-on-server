package org.example.mieumonserver.global.ai;

/**
 * 챗봇 답변 생성 추상화. {@link AiExplanationClient}와 마찬가지로 AI는 판정하지 않는다 —
 * personalized 질문일 때도 판정(등급 등)은 이미 규칙 엔진이 끝낸 뒤 {@link ChatPrompt}에
 * 구조화된 값으로 담겨 들어온다. AI는 그 값 + 검색된 근거 스니펫을 문장으로 엮을 뿐이다.
 */
public interface ChatCompletionClient {

    String answer(ChatPrompt prompt);
}
