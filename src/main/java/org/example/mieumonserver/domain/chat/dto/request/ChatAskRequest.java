package org.example.mieumonserver.domain.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatAskRequest(@NotBlank @Size(max = 500) String message, Long childId, Long productId) {}
