package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Classified decision derived from validating a {@link QuestionnaireAnswer} against its
 * {@link QuestionnaireQuestion}, preserving explicit provenance and approval requirements.
 */
public record ValidatedAnswerDecision(
        @NotBlank(message = "questionId must not be blank")
        String questionId,

        @NotNull(message = "inputType must not be null")
        QuestionInputType inputType,

        @NotNull(message = "status must not be null")
        AnswerStatus status,

        @NotNull(message = "provenance must not be null")
        DecisionProvenance provenance,

        @NotBlank(message = "resolvedSummary must not be blank")
        String resolvedSummary,

        @NotNull(message = "relatedRequirementIds must not be null")
        List<@NotBlank String> relatedRequirementIds,

        boolean requiresClientSignOff
) {
    public ValidatedAnswerDecision {
        relatedRequirementIds = relatedRequirementIds == null ? List.of() : List.copyOf(relatedRequirementIds);
    }
}
