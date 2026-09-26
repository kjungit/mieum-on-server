package org.example.mieumonserver.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;

public record OAuthExchangeRequest(@NotBlank String code) {}
