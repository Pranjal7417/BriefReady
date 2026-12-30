package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Explicit record of a technical stack choice, separating user-approved decisions
 * from unapproved proposals and from original AI advisory recommendations.
 */
public record UserApprovedTechDecision(
        @NotNull(message = "category must not be null")
        TechGuidanceCategory category,

        @NotNull(message = "selectionSource must not be null")
        TechSelectionSource selectionSource,

        @NotBlank(message = "selectedTechnology must not be blank")
        String selectedTechnology,

        @NotBlank(message = "decisionStatusLabel must not be blank")
        String decisionStatusLabel,

        boolean userApproved
) {
}
