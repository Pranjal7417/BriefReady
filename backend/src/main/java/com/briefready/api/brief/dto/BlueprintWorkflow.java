package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Concrete user or system workflow derived solely from confirmed capabilities,
 * marking any open decision gates instead of inventing missing behavior.
 */
public record BlueprintWorkflow(
        @NotBlank(message = "workflow id must not be blank")
        String id,

        @NotBlank(message = "workflow name must not be blank")
        String name,

        @NotBlank(message = "workflow trigger must not be blank")
        String trigger,

        @NotEmpty(message = "workflow steps must not be empty")
        List<@NotBlank String> steps,

        @NotNull(message = "relatedModuleIds must not be null")
        List<@NotBlank String> relatedModuleIds,

        @NotNull(message = "openDecisionGates must not be null")
        List<@NotBlank String> openDecisionGates
) {
    public BlueprintWorkflow {
        steps = steps == null ? List.of() : List.copyOf(steps);
        relatedModuleIds = relatedModuleIds == null ? List.of() : List.copyOf(relatedModuleIds);
        openDecisionGates = openDecisionGates == null ? List.of() : List.copyOf(openDecisionGates);
    }
}
