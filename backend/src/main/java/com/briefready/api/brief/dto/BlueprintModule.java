package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Single software module strictly derived from confirmed scope and deliverables.
 */
public record BlueprintModule(
        @NotBlank(message = "module id must not be blank")
        String id,

        @NotBlank(message = "module name must not be blank")
        String name,

        @NotBlank(message = "module responsibility must not be blank")
        String responsibility,

        @NotNull(message = "groundedSourceIds must not be null")
        List<@NotBlank String> groundedSourceIds,

        @NotNull(message = "dependentOpenDecisions must not be null")
        List<@NotBlank String> dependentOpenDecisions
) {
    public BlueprintModule {
        groundedSourceIds = groundedSourceIds == null ? List.of() : List.copyOf(groundedSourceIds);
        dependentOpenDecisions = dependentOpenDecisions == null ? List.of() : List.copyOf(dependentOpenDecisions);
    }
}
