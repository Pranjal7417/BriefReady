package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Structured validation issue reported when an answer violates question constraints or approval rules.
 */
public record AnswerValidationError(
        @NotBlank(message = "questionId must not be blank")
        String questionId,

        @NotBlank(message = "error code must not be blank")
        String code,

        @NotBlank(message = "error message must not be blank")
        String message
) {
}
