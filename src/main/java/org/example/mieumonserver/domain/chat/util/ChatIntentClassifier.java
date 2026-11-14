package org.example.mieumonserver.domain.chat.util;

import java.util.List;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;

/**
 * 질문 문장을 LLM 호출 없이 키워드로 분류한다. 판정(성분 위험도)은 규칙 엔진이 하고 AI는
 * 설명만 한다는 원칙(domain/analysis/CLAUDE.md)을 라우팅 단계에도 적용한 것 — "개인화 답변이
 * 필요한가"라는 판단조차 LLM에 맡기지 않는다.
 *
 * <p>"먹여도"(아이)뿐 아니라 "먹어도"(본인)도 개인화 신호다 — 대상이 본인·가족으로 넓어졌다.
 *
 * <p>개인화 키워드가 있어도 프로필/제품 컨텍스트(childId, productId)가 없으면 NEEDS_CONTEXT로
 * 분류해 LLM을 호출하지 않고 안내 문구만 돌려준다 — 비용과 응답 속도 둘 다를 아낀다.
 */
public final class ChatIntentClassifier {

    private static final List<String> PERSONALIZATION_KEYWORDS = List.of(
            "우리 아이",
            "우리아이",
            "우리 애",
            "먹여도",
            "먹어도",
            "먹을 수 있",
            "줘도",
            "괜찮을까",
            "괜찮아",
            "위험해",
            "위험할까",
            "추천해",
            "이 제품",
            "이제품");

    private ChatIntentClassifier() {}

    public static ChatIntent classify(String message, Long childId, Long productId) {
        String normalized = message == null ? "" : message.trim();
        boolean mentionsPersonalization =
                PERSONALIZATION_KEYWORDS.stream().anyMatch(normalized::contains);

        if (!mentionsPersonalization) {
            return ChatIntent.KNOWLEDGE;
        }
        if (childId != null && productId != null) {
            return ChatIntent.PERSONALIZED;
        }
        return ChatIntent.NEEDS_CONTEXT;
    }
}
