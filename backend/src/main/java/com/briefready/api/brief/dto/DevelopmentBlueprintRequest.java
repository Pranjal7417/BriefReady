package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Stateless request payload pairing refined/analyzed brief requirements with selected
 * technologies and developer preferences to produce a structured development blueprint.
 */
public record DevelopmentBlueprintRequest(
        @NotNull(message = "briefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse briefAnalysis,

        @NotNull(message = "developerPreferences must not be null")
        @Valid
        DeveloperPreferences developerPreferences,

        @NotEmpty(message = "selectedTechnologies must contain at least one selected technology")
        @Size(max = 20, message = "selectedTechnologies must not exceed 20 items")
        List<@Valid SelectedCategoryTech> selectedTechnologies,

        @Size(max = 120, message = "selectedPaymentGateway must not exceed 120 characters")
        String selectedPaymentGateway
) {
    public DevelopmentBlueprintRequest {
        selectedTechnologies = selectedTechnologies == null ? null : List.copyOf(selectedTechnologies);
    }
}
