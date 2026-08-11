package org.example.mieumonserver.domain.child.dto.request;

import jakarta.validation.constraints.NotNull;
import org.example.mieumonserver.domain.child.entity.AllergyStatus;

public record AllergyRegisterRequest(@NotNull AllergyStatus status) {}
