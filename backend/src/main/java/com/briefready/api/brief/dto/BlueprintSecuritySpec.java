package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Security controls aligned with selected security stack and confirmed scope boundaries,
 * explicitly calling out unresolved security, role, or compliance decisions.
 */
public record BlueprintSecuritySpec(
        @NotBlank(message = "selectedSecurityApproach must not be blank")
        String selectedSecurityApproach,

        @NotNull(message = "baselineControls must not be null")
        List<@NotBlank String> baselineControls,

        @NotNull(message = "unresolvedSecurityDecisions must not be null")
        List<@NotBlank String> unresolvedSecurityDecisions
) {
    public BlueprintSecuritySpec {
        baselineControls = baselineControls == null ? List.of() : List.copyOf(baselineControls);
        unresolvedSecurityDecisions = unresolvedSecurityDecisions == null ? List.of() : List.copyOf(unresolvedSecurityDecisions);
    }
}
