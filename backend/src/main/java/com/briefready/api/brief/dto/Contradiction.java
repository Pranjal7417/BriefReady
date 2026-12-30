package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Conflicting statements or scope risks detected across the client request.
 */
public record Contradiction(
        @NotBlank(message = "contradiction id must not be blank")
        String id,

        @NotBlank(message = "contradiction description must not be blank")
        String description,

        @NotEmpty(message = "conflictingStatements must contain at least one statement")
        List<@NotBlank(message = "conflicting statement must not be blank") String> conflictingStatements,

        @NotBlank(message = "contradiction impact must not be blank")
        String impact
) {
    public Contradiction {
        conflictingStatements = conflictingStatements == null ? null : List.copyOf(conflictingStatements);
    }
}
