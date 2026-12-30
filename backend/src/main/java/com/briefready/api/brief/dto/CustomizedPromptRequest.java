package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Unified stateless request payload generating tool-customized prompts in either
 * {@link PromptDeliveryMode#MASTER} or {@link PromptDeliveryMode#PHASE_WISE} mode.
 */
public record CustomizedPromptRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotNull(message = "blueprint must not be null")
        @Valid
        DevelopmentBlueprintResponse blueprint,

        @NotNull(message = "deliveryMode must not be null")
        PromptDeliveryMode deliveryMode,

        PromptTargetMode targetMode,

        @Min(value = 400, message = "maxCharsPerPrompt must be at least 400 characters")
        @Max(value = 3000, message = "maxCharsPerPrompt must not exceed 3000 characters")
        Integer maxCharsPerPrompt,

        @Size(max = 1000, message = "additionalEngineeringNotes must not exceed 1000 characters")
        String additionalEngineeringNotes
) {
}
