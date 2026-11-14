package org.example.mieumonserver.domain.chat.util;

import java.util.Locale;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.global.common.Sha256;

/**
 * 챗봇 답변 캐시 키. {@code domain/analysis/util/AnalysisHasher}와 동일한 패턴(SHA-256).
 * personalized 질문은 analysisHash(제품 + 구조화된 분석 결과의 해시)까지 키에 포함해, 아이의
 * 알레르기 등록이나 분석 규칙이 바뀌면 캐시가 자연히 무효화되게 한다.
 */
public final class ChatAnswerHasher {

    private ChatAnswerHasher() {}

    public static String normalize(String question) {
        return question.trim().toLowerCase(Locale.KOREAN).replaceAll("\\s+", " ");
    }

    public static String hash(ChatIntent intent, String normalizedQuestion, String analysisHash) {
        String canonical = "intent=" + intent + ";question=" + normalizedQuestion + ";analysis=" + (analysisHash == null ? "" : analysisHash);
        return Sha256.hex(canonical);
    }
}
