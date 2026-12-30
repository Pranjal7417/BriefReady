package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Stateless request payload generating a complete, copyable AI coding prompt from a verified
 * {@link DevelopmentBlueprintResponse}, refined {@link BriefAnalysisResponse}, and
 * {@link DeveloperPreferences}.
 */
public record CodingPromptRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotNull(message = "blueprint must not be null")
        @Valid
        DevelopmentBlueprintResponse blueprint,

        @NotNull(message = "targetMode must not be null")
        PromptTargetMode targetMode,

        @Size(max = 1000, message = "additionalEngineeringNotes must not exceed 1000 characters")
        String additionalEngineeringNotes
) {
}
