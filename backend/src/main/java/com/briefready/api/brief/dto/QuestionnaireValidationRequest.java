package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Stateless request payload for validating a {@link QuestionnaireSubmission} against its
 * {@link Questionnaire} while distinguishing original client-confirmed baseline requirements.
 */
public record QuestionnaireValidationRequest(
        @NotNull(message = "questionnaire must not be null")
        @Valid
        Questionnaire questionnaire,

        @NotNull(message = "submission must not be null")
        @Valid
        QuestionnaireSubmission submission,

        @NotNull(message = "originalConfirmedRequirements must not be null")
        List<@Valid Requirement> originalConfirmedRequirements
) {
    public QuestionnaireValidationRequest {
        originalConfirmedRequirements = originalConfirmedRequirements == null
                ? null
                : List.copyOf(originalConfirmedRequirements);
    }
}
