package org.example.mieumonserver.domain.ocr.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record RawIngredientScanResponse(
        Long id,
        Long childId,
        String imageUrl,
        String ocrRawText,
        List<RawIngredientScanItemResponse> items,
        LocalDateTime createdAt) {}
