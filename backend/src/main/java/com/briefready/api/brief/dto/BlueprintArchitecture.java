package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Structured architecture overview grounded in refined brief constraints and developer tech selections.
 */
public record BlueprintArchitecture(
        @NotBlank(message = "architecture style must not be blank")
        String style,

        @NotBlank(message = "architecture rationale must not be blank")
        String rationale,

        @NotNull(message = "layerTechnologies must not be null")
        Map<@NotNull TechGuidanceCategory, @NotBlank String> layerTechnologies,

        @NotNull(message = "approvedTechnicalDecisions must not be null")
        List<@Valid UserApprovedTechDecision> approvedTechnicalDecisions,

        @NotNull(message = "unapprovedTechnicalSelections must not be null")
        List<@Valid UserApprovedTechDecision> unapprovedTechnicalSelections,

        @NotNull(message = "outOfScopeGuardrails must not be null")
        List<@NotBlank String> outOfScopeGuardrails
) {
    public BlueprintArchitecture {
        layerTechnologies = layerTechnologies == null ? Map.of() : Map.copyOf(layerTechnologies);
        approvedTechnicalDecisions = approvedTechnicalDecisions == null ? List.of() : List.copyOf(approvedTechnicalDecisions);
        unapprovedTechnicalSelections = unapprovedTechnicalSelections == null ? List.of() : List.copyOf(unapprovedTechnicalSelections);
        outOfScopeGuardrails = outOfScopeGuardrails == null ? List.of() : List.copyOf(outOfScopeGuardrails);
    }
}
