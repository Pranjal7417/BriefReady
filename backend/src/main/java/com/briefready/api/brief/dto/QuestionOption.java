package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Selectable option presented for {@link QuestionInputType#SINGLE_CHOICE} or
 * {@link QuestionInputType#MULTIPLE_CHOICE} questionnaire prompts.
 */
public record QuestionOption(
        @NotBlank(message = "option id must not be blank")
        String id,

        @NotBlank(message = "option label must not be blank")
        @Size(max = 200, message = "option label must not exceed 200 characters")
        String label,

        @Size(max = 500, message = "option description must not exceed 500 characters")
        String description
) {
}
