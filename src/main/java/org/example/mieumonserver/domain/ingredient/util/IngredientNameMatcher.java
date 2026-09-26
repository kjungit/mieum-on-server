package org.example.mieumonserver.domain.ingredient.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 원재료 표기 문자열을 성분 마스터(이름/별칭) ID로 매칭한다.
 *
 * <p>실제 표기는 {@code 소맥분(밀:미국산)}, {@code 정제수 90%}처럼 원산지·함량이 붙어 오는
 * 경우가 많다(푸드QR 표본에서 최상위 항목의 35.8%가 괄호를 포함했다). 마스터에 이 변형을
 * 전부 별칭으로 넣는 건 불가능하므로, 정확히 일치하지 않으면 괄호 앞 기본명 등으로 후보를
 * 좁혀 다시 찾는다.
 *
 * <p>마스터를 정규화하지 않고 <b>조회할 문자열만</b> 후보로 바꿔 보는 방식이라, 별칭을
 * 추가했을 때 매칭 결과가 바뀌는 범위를 예측하기 쉽다. 어떤 후보로도 못 찾으면 {@code null}을
 * 반환해 기존대로 UNMATCHED로 노출한다.
 */
public final class IngredientNameMatcher {

    private static final String OPENERS = "([{";

    private IngredientNameMatcher() {}

    public static Long find(Map<String, Long> lookupByName, String rawText) {
        for (String candidate : candidates(rawText)) {
            Long ingredientId = lookupByName.get(candidate);
            if (ingredientId != null) {
                return ingredientId;
            }
        }
        return null;
    }

    /**
     * 좁은 후보부터가 아니라 <b>원문에 가까운 후보부터</b> 시도한다 — 마스터에 원문 그대로
     * 등록된 별칭이 있으면 그쪽이 더 정확한 매칭이기 때문이다.
     */
    static List<String> candidates(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        String trimmed = rawText.trim();
        String head = head(trimmed);

        Set<String> candidates = new LinkedHashSet<>();
        addIfNotBlank(candidates, trimmed);
        addIfNotBlank(candidates, head);
        addIfNotBlank(candidates, withoutSpaces(trimmed));
        addIfNotBlank(candidates, withoutSpaces(head));
        return List.copyOf(new ArrayList<>(candidates));
    }

    /** 괄호 앞부분만 남기고, 뒤에 붙은 함량 표기와 구두점을 떼어낸다. */
    private static String head(String text) {
        int cut = text.length();
        for (int i = 0; i < text.length(); i++) {
            if (OPENERS.indexOf(text.charAt(i)) >= 0) {
                cut = i;
                break;
            }
        }
        String head = text.substring(0, cut);
        head = head.replaceAll("[0-9.,]+\\s*%.*$", "");
        return head.replaceAll("^[\\s·/:]+|[\\s·/:.,]+$", "");
    }

    private static String withoutSpaces(String text) {
        return text.replaceAll("\\s+", "");
    }

    private static void addIfNotBlank(Set<String> candidates, String text) {
        if (text != null && !text.isBlank()) {
            candidates.add(text);
        }
    }
}
