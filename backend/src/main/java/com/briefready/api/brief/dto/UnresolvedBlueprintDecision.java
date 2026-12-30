package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Explicitly preserved unresolved requirement, conflict, ownership/timeline gap,
 * or unapproved technology selection surfaced in the blueprint rather than guessed.
 */
public record UnresolvedBlueprintDecision(
        @NotBlank(message = "unresolved item id must not be blank")
        String id,

        @NotBlank(message = "sourceId must not be blank")
        String sourceId,

        @NotBlank(message = "category must not be blank")
        String category,

        @NotBlank(message = "description must not be blank")
        String description,

        @NotNull(message = "priority must not be null")
        QuestionPriority priority,

        @NotBlank(message = "handlingInstruction must not be blank")
        String handlingInstruction
) {
}
