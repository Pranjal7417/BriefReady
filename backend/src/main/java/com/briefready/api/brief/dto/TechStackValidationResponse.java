package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Validation and provenance-separation result for developer technology selections.
 * Strictly isolates AI recommendations from explicit user-approved technical decisions.
 */
public record TechStackValidationResponse(
        boolean compatible,

        boolean allRequiredCategoriesSelected,

        @NotNull(message = "compatibilityIssues must not be null")
        List<@Valid TechCompatibilityIssue> compatibilityIssues,

        @NotNull(message = "aiRecommendations must not be null")
        List<@Valid CategoryRecommendation> aiRecommendations,

        @NotNull(message = "userApprovedTechnicalDecisions must not be null")
        List<@Valid UserApprovedTechDecision> userApprovedTechnicalDecisions,

        @NotNull(message = "unapprovedTechProposals must not be null")
        List<@Valid UserApprovedTechDecision> unapprovedTechProposals,

        @NotNull(message = "missingCategories must not be null")
        List<@NotNull TechGuidanceCategory> missingCategories,

        @NotBlank(message = "boundaryNotice must not be blank")
        String boundaryNotice
) {
    public TechStackValidationResponse {
        compatibilityIssues = compatibilityIssues == null ? List.of() : List.copyOf(compatibilityIssues);
        aiRecommendations = aiRecommendations == null ? List.of() : List.copyOf(aiRecommendations);
        userApprovedTechnicalDecisions = userApprovedTechnicalDecisions == null
                ? List.of()
                : List.copyOf(userApprovedTechnicalDecisions);
        unapprovedTechProposals = unapprovedTechProposals == null
                ? List.of()
                : List.copyOf(unapprovedTechProposals);
        missingCategories = missingCategories == null ? List.of() : List.copyOf(missingCategories);
    }
}
