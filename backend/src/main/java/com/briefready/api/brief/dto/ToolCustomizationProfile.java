package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Explicit tool-specific prompt tailoring metadata that avoids assuming unavailable
 * external integrations, plugins, or execution capabilities.
 */
public record ToolCustomizationProfile(
        @NotNull(message = "tool must not be null")
        AiCodingTool tool,

        @NotBlank(message = "displayName must not be blank")
        String displayName,

        @NotNull(message = "deliveryMode must not be null")
        PromptDeliveryMode deliveryMode,

        @NotEmpty(message = "executionGuidance must not be empty")
        List<@NotBlank String> executionGuidance,

        @NotEmpty(message = "doNotAssumeCapabilities must not be empty")
        List<@NotBlank String> doNotAssumeCapabilities
) {
    public ToolCustomizationProfile {
        executionGuidance = executionGuidance == null ? List.of() : List.copyOf(executionGuidance);
        doNotAssumeCapabilities = doNotAssumeCapabilities == null ? List.of() : List.copyOf(doNotAssumeCapabilities);
    }
}
