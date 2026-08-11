package org.example.mieumonserver.domain.ocr.dto.response;

import org.example.mieumonserver.domain.ocr.entity.MatchStatus;

public record RawIngredientScanItemResponse(
        Long id, String rawText, Long ingredientId, String ingredientName, MatchStatus matchStatus, Integer displayOrder) {}
