package org.example.mieumonserver.domain.analysis.dto.response;

import java.time.LocalDateTime;

public record AiExplanationResponse(Long id, String explanationText, boolean cached, LocalDateTime createdAt) {}
