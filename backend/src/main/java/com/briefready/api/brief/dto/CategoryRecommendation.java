package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Advisory technology recommendation for a single architecture domain, kept strictly distinct
 * from client-confirmed requirements and deliverables.
 */
public record CategoryRecommendation(
        @NotNull(message = "category must not be null")
        TechGuidanceCategory category,

        @NotBlank(message = "recommendedChoice must not be blank")
        @Size(max = 160, message = "recommendedChoice must not exceed 160 characters")
        String recommendedChoice,

        @NotBlank(message = "rationale must not be blank")
        @Size(max = 800, message = "rationale must not exceed 800 characters")
        String rationale,

        @NotEmpty(message = "alternatives must contain at least one suitable alternative")
        List<@Valid TechnologyAlternative> alternatives,

        @NotNull(message = "avoidedTechnologies must not be null")
        List<@NotBlank(message = "avoided technology entry must not be blank") String> avoidedTechnologies,

        @NotNull(message = "groundedBriefReferences must not be null")
        List<@NotBlank(message = "grounded brief reference must not be blank") String> groundedBriefReferences
) {
    public CategoryRecommendation {
        alternatives = alternatives == null ? null : List.copyOf(alternatives);
        avoidedTechnologies = avoidedTechnologies == null ? null : List.copyOf(avoidedTechnologies);
        groundedBriefReferences = groundedBriefReferences == null ? null : List.copyOf(groundedBriefReferences);
    }
}
