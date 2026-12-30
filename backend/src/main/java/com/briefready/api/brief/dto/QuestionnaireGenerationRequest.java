package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Stateless request payload for generating a project-specific interactive questionnaire
 * from identified {@code UNCLEAR} and {@code MISSING} requirements, optionally refined
 * conditionally using {@code projectType} and {@code previousAnswers}.
 */
public record QuestionnaireGenerationRequest(
        @NotBlank(message = "originalRequest must not be blank")
        @Size(
                min = 10,
                max = 20000,
                message = "originalRequest must be between 10 and 20000 characters"
        )
        String originalRequest,

        @NotNull(message = "confirmedRequirements must not be null")
        List<@Valid Requirement> confirmedRequirements,

        @NotNull(message = "unclearRequirements must not be null")
        List<@Valid Requirement> unclearRequirements,

        @NotNull(message = "missingDecisions must not be null")
        List<@Valid Requirement> missingDecisions,

        @NotNull(message = "evidence must not be null")
        List<@Valid EvidenceItem> evidence,

        @NotNull(message = "contradictions must not be null")
        List<@Valid Contradiction> contradictions,

        @Size(max = 120, message = "projectType must not exceed 120 characters")
        String projectType,

        List<@Valid QuestionnaireAnswer> previousAnswers
) {
    public QuestionnaireGenerationRequest {
        confirmedRequirements = confirmedRequirements == null ? null : List.copyOf(confirmedRequirements);
        unclearRequirements = unclearRequirements == null ? null : List.copyOf(unclearRequirements);
        missingDecisions = missingDecisions == null ? null : List.copyOf(missingDecisions);
        evidence = evidence == null ? null : List.copyOf(evidence);
        contradictions = contradictions == null ? null : List.copyOf(contradictions);
        previousAnswers = previousAnswers == null ? List.of() : List.copyOf(previousAnswers);
    }

    public QuestionnaireGenerationRequest(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<EvidenceItem> evidence,
            List<Contradiction> contradictions
    ) {
        this(
                originalRequest,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                evidence,
                contradictions,
                null,
                List.of()
        );
    }
}
