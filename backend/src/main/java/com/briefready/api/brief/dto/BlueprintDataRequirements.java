package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Data storage mode, grounded entities/payloads, and open data decisions.
 */
public record BlueprintDataRequirements(
        @NotBlank(message = "storageMode must not be blank")
        String storageMode,

        @NotNull(message = "confirmedDataEntities must not be null")
        List<@NotBlank String> confirmedDataEntities,

        @NotNull(message = "stateAndRetentionNotes must not be null")
        List<@NotBlank String> stateAndRetentionNotes,

        @NotNull(message = "unresolvedDataDecisions must not be null")
        List<@NotBlank String> unresolvedDataDecisions
) {
    public BlueprintDataRequirements {
        confirmedDataEntities = confirmedDataEntities == null ? List.of() : List.copyOf(confirmedDataEntities);
        stateAndRetentionNotes = stateAndRetentionNotes == null ? List.of() : List.copyOf(stateAndRetentionNotes);
        unresolvedDataDecisions = unresolvedDataDecisions == null ? List.of() : List.copyOf(unresolvedDataDecisions);
    }
}
