package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Structured, evidence-grounded development blueprint derived solely from confirmed/refined
 * brief requirements and developer-selected technologies while preserving every unresolved decision.
 */
public record DevelopmentBlueprintResponse(
        @NotBlank(message = "projectTitle must not be blank")
        String projectTitle,

        @NotBlank(message = "blueprintSummary must not be blank")
        String blueprintSummary,

        @NotNull(message = "architecture must not be null")
        @Valid
        BlueprintArchitecture architecture,

        @NotEmpty(message = "modules must not be empty")
        List<@Valid BlueprintModule> modules,

        @NotEmpty(message = "workflows must not be empty")
        List<@Valid BlueprintWorkflow> workflows,

        @NotNull(message = "dataRequirements must not be null")
        @Valid
        BlueprintDataRequirements dataRequirements,

        @NotNull(message = "security must not be null")
        @Valid
        BlueprintSecuritySpec security,

        @NotNull(message = "testing must not be null")
        @Valid
        BlueprintTestingSpec testing,

        @NotNull(message = "unresolvedDecisions must not be null")
        List<@Valid UnresolvedBlueprintDecision> unresolvedDecisions,

        @NotBlank(message = "provenanceBoundaryNote must not be blank")
        String provenanceBoundaryNote
) {
    public DevelopmentBlueprintResponse {
        modules = modules == null ? List.of() : List.copyOf(modules);
        workflows = workflows == null ? List.of() : List.copyOf(workflows);
        unresolvedDecisions = unresolvedDecisions == null ? List.of() : List.copyOf(unresolvedDecisions);
    }
}
