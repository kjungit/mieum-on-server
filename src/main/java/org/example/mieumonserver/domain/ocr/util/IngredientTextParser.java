package org.example.mieumonserver.domain.ocr.util;

import java.util.ArrayList;
import java.util.List;

/**
 * OCR 원문·푸드QR 원재료 표기에서 원재료 항목을 분리한다. 괄호 안 함량 표기 등은 정규화하지
 * 않는다 — 매칭 실패는 UNMATCHED로 노출하는 기존 정책과 일치하고, 별칭 데이터가 쌓이면
 * 자연히 개선된다.
 *
 * <p>원재료 표기는 {@code 고추장[물엿, 소맥분(밀:미국산)], 설탕}처럼 부재료를 괄호/대괄호로
 * 감싸 중첩한다. 단순히 구분자로 쪼개면 부재료가 최상위 원재료로 잘못 올라오므로, 괄호 깊이가
 * 0인 구분자에서만 나눈다.
 */
public final class IngredientTextParser {

    private static final String DELIMITERS = ",、";
    private static final String OPENERS = "([{";
    private static final String CLOSERS = ")]}";

    private IngredientTextParser() {}

    public static List<String> parse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }

        List<String> items = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;

        for (char c : rawText.toCharArray()) {
            if (OPENERS.indexOf(c) >= 0) {
                depth++;
            } else if (CLOSERS.indexOf(c) >= 0) {
                // 여는 괄호 없이 닫는 괄호만 오는 OCR 오인식에도 깊이가 음수로 내려가지 않게 한다.
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && DELIMITERS.indexOf(c) >= 0) {
                addIfNotBlank(items, current);
                current.setLength(0);
                continue;
            }
            current.append(c);
        }
        addIfNotBlank(items, current);

        return List.copyOf(items);
    }

    private static void addIfNotBlank(List<String> items, StringBuilder buffer) {
        String text = buffer.toString().trim();
        if (!text.isEmpty()) {
            items.add(text);
        }
    }
}
