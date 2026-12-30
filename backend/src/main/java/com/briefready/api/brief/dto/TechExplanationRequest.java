package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Stateless request payload to generate independent plain-language explanations
 * for a set of recommended technologies grounded in a project brief and preferences.
 */
public record TechExplanationRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotEmpty(message = "recommendations must not be empty")
        @Size(max = 20, message = "recommendations must not exceed 20 items")
        List<@Valid CategoryRecommendation> recommendations
) {
    public TechExplanationRequest {
        recommendations = recommendations == null ? null : List.copyOf(recommendations);
    }
}
