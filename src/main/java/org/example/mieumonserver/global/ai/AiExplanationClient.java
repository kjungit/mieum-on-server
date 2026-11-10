package org.example.mieumonserver.global.ai;

/**
 * AI 자연어 설명 생성 추상화. AI는 판정하지 않는다 — 이미 규칙 기반으로 결정된 구조화된
 * 결과({@link AiExplanationPrompt})를 사람이 이해하기 쉬운 문장으로 바꾸는 역할만 한다
 * (기획서 v1 3장). {@code ai.vendor} 프로퍼티로 구현체를 고른다 — {@code openai}면
 * {@link OpenAiAiExplanationClient}, {@code none}(기본값)이면
 * {@link NotConfiguredAiExplanationClient}가 등록된다.
 */
public interface AiExplanationClient {

    String explain(AiExplanationPrompt prompt);
}
