package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Stateless request payload for refining an analyzed brief using validated questionnaire answers.
 */
public record RefineBriefRequest(
        @NotNull(message = "currentBriefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse currentBriefAnalysis,

        @NotNull(message = "questionnaire must not be null")
        @Valid
        Questionnaire questionnaire,

        @NotNull(message = "submission must not be null")
        @Valid
        QuestionnaireSubmission submission
) {
}
