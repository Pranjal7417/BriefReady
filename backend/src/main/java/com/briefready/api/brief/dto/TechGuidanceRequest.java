package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Stateless request payload pairing a validated {@link BriefAnalysisResponse} with
 * {@link DeveloperPreferences} to produce tailored technical recommendations.
 */
public record TechGuidanceRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences
) {
}
