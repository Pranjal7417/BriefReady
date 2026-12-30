package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Complete evidence-grounded brief analysis contract returned by {@code POST /api/v1/briefs/analyze}.
 */
public record BriefAnalysisResponse(
        @NotBlank(message = "originalRequest must not be blank")
        @Size(max = 20000, message = "originalRequest must not exceed 20000 characters")
        String originalRequest,

        @NotNull(message = "confirmedRequirements must not be null")
        @Size(max = 100, message = "confirmedRequirements must not exceed 100 items")
        List<@Valid Requirement> confirmedRequirements,

        @NotNull(message = "unclearRequirements must not be null")
        @Size(max = 100, message = "unclearRequirements must not exceed 100 items")
        List<@Valid Requirement> unclearRequirements,

        @NotNull(message = "missingDecisions must not be null")
        @Size(max = 100, message = "missingDecisions must not exceed 100 items")
        List<@Valid Requirement> missingDecisions,

        @NotNull(message = "evidence must not be null")
        @Size(max = 200, message = "evidence must not exceed 200 items")
        List<@Valid EvidenceItem> evidence,

        @NotNull(message = "deliverables must not be null")
        @Size(max = 100, message = "deliverables must not exceed 100 items")
        List<@Valid Deliverable> deliverables,

        @NotNull(message = "clarificationQuestions must not be null")
        @Size(max = 100, message = "clarificationQuestions must not exceed 100 items")
        List<@Valid ClarificationQuestion> clarificationQuestions,

        @NotNull(message = "draftBrief must not be null")
        @Valid
        DraftBrief draftBrief,

        @NotNull(message = "contradictions must not be null")
        @Size(max = 50, message = "contradictions must not exceed 50 items")
        List<@Valid Contradiction> contradictions,

        @NotNull(message = "readinessAssessment must not be null")
        @Valid
        ReadinessAssessment readinessAssessment
) {
    public BriefAnalysisResponse {
        confirmedRequirements = confirmedRequirements == null ? null : List.copyOf(confirmedRequirements);
        unclearRequirements = unclearRequirements == null ? null : List.copyOf(unclearRequirements);
        missingDecisions = missingDecisions == null ? null : List.copyOf(missingDecisions);
        evidence = evidence == null ? null : List.copyOf(evidence);
        deliverables = deliverables == null ? null : List.copyOf(deliverables);
        clarificationQuestions = clarificationQuestions == null ? null : List.copyOf(clarificationQuestions);
        contradictions = contradictions == null ? null : List.copyOf(contradictions);
    }
}
