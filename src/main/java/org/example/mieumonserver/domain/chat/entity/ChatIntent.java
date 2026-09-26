package org.example.mieumonserver.domain.chat.entity;

/**
 * ChatIntentClassifier가 키워드 기반으로 분류하는 질문 성격. KNOWLEDGE/PERSONALIZED는 LLM을
 * 호출해 답하고, NEEDS_CONTEXT는 LLM 호출 없이 안내 문구만 반환한다.
 */
public enum ChatIntent {
    KNOWLEDGE,
    PERSONALIZED,
    NEEDS_CONTEXT
}
