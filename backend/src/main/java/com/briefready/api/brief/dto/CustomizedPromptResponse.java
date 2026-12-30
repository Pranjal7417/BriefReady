package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Unified response carrying explicit tool-customization boundaries paired with either
 * a single {@code masterPrompt} (when {@code deliveryMode == MASTER}) or sequential
 * {@code phaseWisePrompts} (when {@code deliveryMode == PHASE_WISE}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomizedPromptResponse(
        @NotNull(message = "deliveryMode must not be null")
        PromptDeliveryMode deliveryMode,

        @NotNull(message = "toolProfile must not be null")
        @Valid
        ToolCustomizationProfile toolProfile,

        @Valid
        CodingPromptResponse masterPrompt,

        @Valid
        PhasedPromptResponse phaseWisePrompts
) {
}
