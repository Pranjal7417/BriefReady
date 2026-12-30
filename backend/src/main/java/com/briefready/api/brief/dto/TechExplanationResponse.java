package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Stateless response containing one independent plain-language explanation per
 * discrete recommended technology.
 */
public record TechExplanationResponse(
        @NotBlank(message = "advisoryDisclaimer must not be blank")
        String advisoryDisclaimer,

        @NotEmpty(message = "explanations must contain at least one technology explanation")
        List<@Valid TechnologyExplanation> explanations
) {
    public TechExplanationResponse {
        explanations = explanations == null ? null : List.copyOf(explanations);
    }
}
