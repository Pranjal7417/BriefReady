package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Independent, beginner-accessible explanation for a single recommended technology,
 * kept distinct from client requirements and written without unnecessary technical jargon.
 */
public record TechnologyExplanation(
        @NotBlank(message = "technology explanation id must not be blank")
        String id,

        @NotBlank(message = "technology name must not be blank")
        @Size(max = 120, message = "technology name must not exceed 120 characters")
        String name,

        @NotNull(message = "technology category must not be null")
        TechGuidanceCategory category,

        @NotBlank(message = "whatItIs must not be blank")
        @Size(max = 400, message = "whatItIs must not exceed 400 characters")
        String whatItIs,

        @NotBlank(message = "whyRecommended must not be blank")
        @Size(max = 500, message = "whyRecommended must not exceed 500 characters")
        String whyRecommended,

        @NotBlank(message = "projectSpecificUse must not be blank")
        @Size(max = 500, message = "projectSpecificUse must not exceed 500 characters")
        String projectSpecificUse,

        @NotEmpty(message = "advantages must contain at least one item")
        List<@NotBlank(message = "advantage must not be blank") String> advantages,

        @NotEmpty(message = "limitations must contain at least one item")
        List<@NotBlank(message = "limitation must not be blank") String> limitations,

        @NotBlank(message = "beginnerExplanation must not be blank")
        @Size(max = 600, message = "beginnerExplanation must not exceed 600 characters")
        String beginnerExplanation
) {
    public TechnologyExplanation {
        advantages = advantages == null ? null : List.copyOf(advantages);
        limitations = limitations == null ? null : List.copyOf(limitations);
    }
}
