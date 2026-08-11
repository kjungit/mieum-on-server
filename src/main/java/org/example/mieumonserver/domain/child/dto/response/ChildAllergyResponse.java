package org.example.mieumonserver.domain.child.dto.response;

import org.example.mieumonserver.domain.child.entity.AllergyStatus;

public record ChildAllergyResponse(Long ingredientId, String ingredientName, AllergyStatus status) {}
