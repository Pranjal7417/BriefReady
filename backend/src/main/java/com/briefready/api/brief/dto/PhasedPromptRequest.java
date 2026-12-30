package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Stateless request payload generating small, dependency-ordered sequential coding prompts
 * from a verified {@link DevelopmentBlueprintResponse}.
 */
public record PhasedPromptRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotNull(message = "blueprint must not be null")
        @Valid
        DevelopmentBlueprintResponse blueprint,

        @Min(value = 400, message = "maxCharsPerPrompt must be at least 400 characters")
        @Max(value = 3000, message = "maxCharsPerPrompt must not exceed 3000 characters")
        Integer maxCharsPerPrompt
) {
    public PhasedPromptRequest(
            BriefAnalysisResponse briefAnalysis,
            DeveloperPreferences developerPreferences,
            DevelopmentBlueprintResponse blueprint
    ) {
        this(briefAnalysis, developerPreferences, blueprint, 1800);
    }

    public int effectiveMaxCharsPerPrompt() {
        return maxCharsPerPrompt == null ? 1800 : maxCharsPerPrompt;
    }
}
