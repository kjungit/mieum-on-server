package org.example.mieumonserver.domain.ocr.dto.response;

import java.time.LocalDateTime;

public record RawIngredientScanSummaryResponse(
        Long id, String imageUrl, int matchedCount, int unmatchedCount, LocalDateTime createdAt) {}
