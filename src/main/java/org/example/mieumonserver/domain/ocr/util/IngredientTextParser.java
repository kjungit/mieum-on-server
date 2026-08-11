package org.example.mieumonserver.domain.ocr.util;

import java.util.Arrays;
import java.util.List;

/**
 * OCR 원문에서 원재료 표기를 분리한다. 괄호 안 함량 표기 등은 정규화하지 않는다 — 매칭
 * 실패는 UNMATCHED로 노출하는 기존 정책과 일치하고, 별칭 데이터가 쌓이면 자연히 개선된다.
 */
public final class IngredientTextParser {

    private static final String DELIMITER_REGEX = "[,、]";

    private IngredientTextParser() {}

    public static List<String> parse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        return Arrays.stream(rawText.split(DELIMITER_REGEX))
                .map(String::trim)
                .filter(text -> !text.isEmpty())
                .toList();
    }
}
