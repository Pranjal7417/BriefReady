package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Editable structured project brief derived from confirmed and flagged request details.
 */
public record DraftBrief(
        @NotBlank(message = "draftBrief title must not be blank")
        String title,

        @NotBlank(message = "draftBrief overview must not be blank")
        String overview,

        @NotNull(message = "draftBrief inScope must not be null")
        List<@NotBlank(message = "inScope item must not be blank") String> inScope,

        @NotNull(message = "draftBrief outOfScope must not be null")
        List<@NotBlank(message = "outOfScope item must not be blank") String> outOfScope,

        String timeline,

        @NotNull(message = "draftBrief constraints must not be null")
        List<@NotBlank(message = "constraint item must not be blank") String> constraints,

        @NotNull(message = "draftBrief acceptanceCriteria must not be null")
        List<@NotBlank(message = "acceptanceCriterion item must not be blank") String> acceptanceCriteria,

        List<@NotBlank(message = "responsibility item must not be blank") String> responsibilities,

        List<@NotBlank(message = "designAndPerformance item must not be blank") String> designAndPerformance,

        List<OpenBriefDecision> openDecisions
) {
    public DraftBrief {
        inScope = inScope == null ? null : List.copyOf(inScope);
        outOfScope = outOfScope == null ? null : List.copyOf(outOfScope);
        constraints = constraints == null ? null : List.copyOf(constraints);
        acceptanceCriteria = acceptanceCriteria == null ? null : List.copyOf(acceptanceCriteria);
        responsibilities = responsibilities == null ? List.of() : List.copyOf(responsibilities);
        designAndPerformance = designAndPerformance == null ? List.of() : List.copyOf(designAndPerformance);
        openDecisions = openDecisions == null ? List.of() : List.copyOf(openDecisions);
    }

    public DraftBrief(
            String title,
            String overview,
            List<String> inScope,
            List<String> outOfScope,
            String timeline,
            List<String> constraints,
            List<String> acceptanceCriteria
    ) {
        this(
                title,
                overview,
                inScope,
                outOfScope,
                timeline,
                constraints,
                acceptanceCriteria,
                List.of(),
                List.of(),
                List.of()
        );
    }
}
