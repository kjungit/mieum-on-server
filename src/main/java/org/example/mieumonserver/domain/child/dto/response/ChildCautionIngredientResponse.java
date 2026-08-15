package org.example.mieumonserver.domain.child.dto.response;

import java.time.LocalDateTime;

public record ChildCautionIngredientResponse(Long id, Long ingredientId, String ingredientName, LocalDateTime createdAt) {}
