package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.URL;

public record AnalysisEvidenceCreateRequest(
        @NotBlank String title, @NotBlank String sourceOrg, @URL String sourceUrl, String description) {}
