package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Stateless response payload pairing a project-specific {@link Questionnaire}
 * with verbatim-verified source evidence preserved from the original client request.
 */
public record QuestionnaireGenerationResponse(
        @NotBlank(message = "originalRequest must not be blank")
        String originalRequest,

        @NotNull(message = "questionnaire must not be null")
        @Valid
        Questionnaire questionnaire,

        @NotNull(message = "preservedEvidence must not be null")
        List<@Valid EvidenceItem> preservedEvidence
) {
    public QuestionnaireGenerationResponse {
        preservedEvidence = preservedEvidence == null ? null : List.copyOf(preservedEvidence);
    }
}
