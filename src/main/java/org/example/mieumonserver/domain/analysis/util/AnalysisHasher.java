package org.example.mieumonserver.domain.analysis.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.stream.Stream;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.CautionFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.IngredientAgeFindingResponse;

/**
 * AI 설명 캐시 키 = product_id + 구조화된 분석결과 조합의 해시 — 기획서 v1 §11.1 이슈#9.
 * 원본 수치(영양정보)는 포함하지 않는다 — 기획서가 예시로 든 캐시 키(ageWarning/allergyWarning/
 * highSodium/sugarIncluded 같은 플래그 성격)와 일치시킨다. 목록 항목은 정렬해서 순서가 달라도
 * 같은 해시가 나오게 한다.
 */
public final class AnalysisHasher {

    private AnalysisHasher() {}

    public static String hash(Long productId, AnalysisResponse analysis) {
        return sha256Hex(buildCanonicalString(productId, analysis));
    }

    private static String buildCanonicalString(Long productId, AnalysisResponse analysis) {
        StringBuilder sb = new StringBuilder();
        sb.append("product=").append(productId);
        sb.append(";grade=").append(analysis.overallGrade());
        sb.append(";needsReview=").append(analysis.needsReview());
        sb.append(";manufacturerWarning=").append(analysis.age().manufacturerWarning());
        sb.append(";ageFindings=")
                .append(sortedJoin(analysis.age().ingredientFindings().stream()
                        .map(AnalysisHasher::ageFindingKey)));
        sb.append(";allergyWarnings=")
                .append(sortedJoin(analysis.allergyWarnings().stream()
                        .map(f -> String.valueOf(f.ingredientId()))));
        sb.append(";allergyNeedsReview=")
                .append(sortedJoin(analysis.allergyNeedsReview().stream()
                        .map(f -> String.valueOf(f.ingredientId()))));
        sb.append(";cautionFindings=")
                .append(sortedJoin(analysis.cautionFindings().stream()
                        .map(AnalysisHasher::cautionFindingKey)));
        return sb.toString();
    }

    private static String ageFindingKey(IngredientAgeFindingResponse finding) {
        return finding.ingredientId() + ":" + finding.severity();
    }

    private static String cautionFindingKey(CautionFindingResponse finding) {
        return finding.ingredientId() + ":" + finding.ruleType() + ":" + finding.severity();
    }

    private static String sortedJoin(Stream<String> stream) {
        return stream.sorted().reduce((a, b) -> a + "," + b).orElse("");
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
