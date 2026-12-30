package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Unresolved design, performance, conflict, or project decision surfaced in {@link DraftBrief}
 * and linked directly to its corresponding clarification / interactive question.
 */
public record OpenBriefDecision(
        @NotBlank(message = "open decision id must not be blank")
        String id,

        @NotBlank(message = "open decision description must not be blank")
        String description,

        @NotBlank(message = "open decision category must not be blank")
        String category,

        @NotNull(message = "open decision classification must not be null")
        RequirementClassification classification,

        @NotNull(message = "open decision priority must not be null")
        QuestionPriority priority,

        String linkedQuestionId,

        String linkedQuestionPrompt,

        String interactiveTopicKey
) {
}
