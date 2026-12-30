package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * Dimension-by-dimension assessment of whether the project brief is ready for execution,
 * paired with human-readable reasons explaining each status.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ReadinessAssessment(
        @NotNull(message = "scope readiness must not be null")
        ReadinessStatus scope,

        @NotNull(message = "deliverables readiness must not be null")
        ReadinessStatus deliverables,

        @NotNull(message = "timeline readiness must not be null")
        ReadinessStatus timeline,

        @NotNull(message = "responsibilities readiness must not be null")
        ReadinessStatus responsibilities,

        @NotNull(message = "constraints readiness must not be null")
        ReadinessStatus constraints,

        @NotNull(message = "acceptanceCriteria readiness must not be null")
        ReadinessStatus acceptanceCriteria,

        Map<@NotBlank String, @NotBlank String> reasons
) {
    public ReadinessAssessment {
        reasons = reasons == null ? Map.of() : Map.copyOf(reasons);
    }

    public ReadinessAssessment(
            ReadinessStatus scope,
            ReadinessStatus deliverables,
            ReadinessStatus timeline,
            ReadinessStatus responsibilities,
            ReadinessStatus constraints,
            ReadinessStatus acceptanceCriteria
    ) {
        this(scope, deliverables, timeline, responsibilities, constraints, acceptanceCriteria, Map.of());
    }

    public String reasonFor(String dimension) {
        return reasons.get(dimension);
    }
}
