package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Prioritized follow-up question for resolving ambiguities or missing decisions.
 */
public record ClarificationQuestion(
        @NotBlank(message = "question id must not be blank")
        String id,

        @NotBlank(message = "question text must not be blank")
        String question,

        @NotNull(message = "question priority must not be null")
        QuestionPriority priority,

        @NotBlank(message = "question reason must not be blank")
        String reason
) {
}
