package org.example.mieumonserver.domain.ingredient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.example.mieumonserver.domain.ingredient.entity.Severity;

/**
 * 영양소/분모/연령 구간은 받지 않는다 — 그걸 바꾸면 다른 규칙이 되는 것이라 수정이 아니라 새 행을
 * 넣어야 한다. description을 필수로 둔 이유는 사용자에게 그대로 노출되는 문구이기 때문이다.
 */
public record NutritionThresholdUpdateRequest(
        @NotNull @PositiveOrZero BigDecimal thresholdValue,
        @NotNull Severity severity,
        @NotBlank String description) {}
