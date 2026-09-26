package org.example.mieumonserver.domain.chat.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;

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
        return sha256Hex(canonical);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
