package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Stateless request payload pairing AI advisory guidance with a user's selected
 * technologies (recommended, alternative, or custom) for compatibility validation
 * and separation of AI advice from user-approved technical decisions.
 */
public record TechStackSelectionRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotNull(message = "aiGuidance must not be null")
        @Valid
        TechGuidanceResponse aiGuidance,

        @NotEmpty(message = "selections must contain at least one technology selection")
        @Size(max = 20, message = "selections must not exceed 20 items")
        List<@Valid SelectedCategoryTech> selections,

        @Size(max = 120, message = "selectedPaymentGateway must not exceed 120 characters")
        String selectedPaymentGateway
) {
    public TechStackSelectionRequest {
        selections = selections == null ? null : List.copyOf(selections);
    }
}
