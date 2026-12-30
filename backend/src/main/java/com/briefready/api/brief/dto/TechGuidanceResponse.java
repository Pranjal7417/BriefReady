package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Advisory technology recommendation payload covering frontend, backend, database,
 * security, testing, and deployment, paired with independent technology explanations
 * and context-aware payment guidance (included only for payment-related projects).
 * Strictly separated from client requirements.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TechGuidanceResponse(
        @NotBlank(message = "advisoryDisclaimer must not be blank")
        String advisoryDisclaimer,

        @NotBlank(message = "architectureOverview must not be blank")
        @Size(max = 1200, message = "architectureOverview must not exceed 1200 characters")
        String architectureOverview,

        @NotNull(message = "recommendations must not be null")
        @Size(min = 6, max = 6, message = "recommendations must cover all 6 domains")
        List<@Valid CategoryRecommendation> recommendations,

        @NotNull(message = "unnecessaryTechnologiesAvoided must not be null")
        List<@NotBlank(message = "avoided technology entry must not be blank") String> unnecessaryTechnologiesAvoided,

        @NotNull(message = "unresolvedBriefBlockers must not be null")
        List<@NotBlank(message = "unresolved blocker entry must not be blank") String> unresolvedBriefBlockers,

        @NotNull(message = "technologyExplanations must not be null")
        List<@Valid TechnologyExplanation> technologyExplanations,

        @Valid
        PaymentGuidance paymentGuidance
) {
    public TechGuidanceResponse {
        recommendations = recommendations == null ? null : List.copyOf(recommendations);
        unnecessaryTechnologiesAvoided = unnecessaryTechnologiesAvoided == null
                ? null
                : List.copyOf(unnecessaryTechnologiesAvoided);
        unresolvedBriefBlockers = unresolvedBriefBlockers == null
                ? null
                : List.copyOf(unresolvedBriefBlockers);
        technologyExplanations = technologyExplanations == null
                ? List.of()
                : List.copyOf(technologyExplanations);
    }

    public TechGuidanceResponse(
            String advisoryDisclaimer,
            String architectureOverview,
            List<CategoryRecommendation> recommendations,
            List<String> unnecessaryTechnologiesAvoided,
            List<String> unresolvedBriefBlockers
    ) {
        this(
                advisoryDisclaimer,
                architectureOverview,
                recommendations,
                unnecessaryTechnologiesAvoided,
                unresolvedBriefBlockers,
                List.of(),
                null
        );
    }

    public TechGuidanceResponse(
            String advisoryDisclaimer,
            String architectureOverview,
            List<CategoryRecommendation> recommendations,
            List<String> unnecessaryTechnologiesAvoided,
            List<String> unresolvedBriefBlockers,
            List<TechnologyExplanation> technologyExplanations
    ) {
        this(
                advisoryDisclaimer,
                architectureOverview,
                recommendations,
                unnecessaryTechnologiesAvoided,
                unresolvedBriefBlockers,
                technologyExplanations,
                null
        );
    }

    @JsonIgnore
    @AssertTrue(message = "recommendations must cover each TechGuidanceCategory exactly once")
    public boolean isAllSixCategoriesCovered() {
        if (recommendations == null || recommendations.size() != TechGuidanceCategory.values().length) {
            return false;
        }
        Set<TechGuidanceCategory> seen = EnumSet.noneOf(TechGuidanceCategory.class);
        for (CategoryRecommendation rec : recommendations) {
            if (rec == null || rec.category() == null || !seen.add(rec.category())) {
                return false;
            }
        }
        return seen.size() == TechGuidanceCategory.values().length;
    }
}
