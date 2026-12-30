package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Stateless brief refinement outcome containing the updated {@link BriefAnalysisResponse},
 * provenance-separated {@link QuestionnaireValidationResponse}, resolved vs. unresolved tracking,
 * and before/after readiness assessments with transparent scoring breakdowns.
 */
public record RefineBriefResponse(
        @NotNull(message = "refinedBriefAnalysis must not be null")
        @Valid
        BriefAnalysisResponse refinedBriefAnalysis,

        @NotNull(message = "validationSummary must not be null")
        @Valid
        QuestionnaireValidationResponse validationSummary,

        @NotNull(message = "resolvedQuestionIds must not be null")
        List<@NotBlank String> resolvedQuestionIds,

        @NotNull(message = "keptUnresolvedQuestionIds must not be null")
        List<@NotBlank String> keptUnresolvedQuestionIds,

        @NotNull(message = "readinessBefore must not be null")
        @Valid
        ReadinessAssessment readinessBefore,

        @NotNull(message = "readinessAfter must not be null")
        @Valid
        ReadinessAssessment readinessAfter,

        @NotNull(message = "readinessScoreBefore must not be null")
        @Valid
        ReadinessScoreSummary readinessScoreBefore,

        @NotNull(message = "readinessScoreAfter must not be null")
        @Valid
        ReadinessScoreSummary readinessScoreAfter
) {
    public RefineBriefResponse {
        resolvedQuestionIds = resolvedQuestionIds == null ? List.of() : List.copyOf(resolvedQuestionIds);
        keptUnresolvedQuestionIds = keptUnresolvedQuestionIds == null ? List.of() : List.copyOf(keptUnresolvedQuestionIds);
    }

    public RefineBriefResponse(
            BriefAnalysisResponse refinedBriefAnalysis,
            QuestionnaireValidationResponse validationSummary,
            List<String> resolvedQuestionIds,
            List<String> keptUnresolvedQuestionIds,
            ReadinessAssessment readinessBefore,
            ReadinessAssessment readinessAfter
    ) {
        this(
                refinedBriefAnalysis,
                validationSummary,
                resolvedQuestionIds,
                keptUnresolvedQuestionIds,
                readinessBefore,
                readinessAfter,
                summarizeReadiness(readinessBefore),
                summarizeReadiness(readinessAfter)
        );
    }

    private static ReadinessScoreSummary summarizeReadiness(ReadinessAssessment readiness) {
        if (readiness == null) {
            return new ReadinessScoreSummary(0, 0, 6, 6, 0, "((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100", java.util.Map.of());
        }
        java.util.Map<String, ReadinessStatus> statuses = new java.util.LinkedHashMap<>();
        statuses.put("scope", readiness.scope());
        statuses.put("deliverables", readiness.deliverables());
        statuses.put("timeline", readiness.timeline());
        statuses.put("responsibilities", readiness.responsibilities());
        statuses.put("constraints", readiness.constraints());
        statuses.put("acceptanceCriteria", readiness.acceptanceCriteria());

        int ready = 0;
        int clarify = 0;
        int missing = 0;
        for (ReadinessStatus status : statuses.values()) {
            if (status == ReadinessStatus.READY) {
                ready++;
            } else if (status == ReadinessStatus.NEEDS_CLARIFICATION) {
                clarify++;
            } else {
                missing++;
            }
        }
        int total = statuses.size();
        int scorePercent = (int) Math.round(((ready * 1.0 + clarify * 0.5) / total) * 100.0);
        return new ReadinessScoreSummary(
                ready,
                clarify,
                missing,
                total,
                scorePercent,
                "((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100",
                statuses
        );
    }
}
