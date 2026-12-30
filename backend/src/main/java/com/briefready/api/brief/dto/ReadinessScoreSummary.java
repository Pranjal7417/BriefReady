package com.briefready.api.brief.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * Transparent numeric readiness breakdown computed deterministically across the six
 * {@link ReadinessAssessment} dimensions ({@code READY = 1.0}, {@code NEEDS_CLARIFICATION = 0.5},
 * {@code MISSING = 0.0}).
 */
public record ReadinessScoreSummary(
        @Min(0) @Max(6)
        int readyCount,

        @Min(0) @Max(6)
        int needsClarificationCount,

        @Min(0) @Max(6)
        int missingCount,

        @Min(1)
        int totalDimensions,

        @Min(0) @Max(100)
        int scorePercent,

        @NotBlank(message = "scoringFormula must not be blank")
        String scoringFormula,

        @NotNull(message = "dimensionStatuses must not be null")
        Map<@NotBlank String, @NotNull ReadinessStatus> dimensionStatuses
) {
    public ReadinessScoreSummary {
        dimensionStatuses = dimensionStatuses == null ? Map.of() : Map.copyOf(dimensionStatuses);
    }
}
