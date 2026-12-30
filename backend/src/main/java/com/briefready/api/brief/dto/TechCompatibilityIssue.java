package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Explains a detected incompatibility or constraint mismatch across selected stack technologies.
 */
public record TechCompatibilityIssue(
        @NotNull(message = "severity must not be null")
        CompatibilitySeverity severity,

        @NotBlank(message = "issue code must not be blank")
        String code,

        @NotEmpty(message = "affectedCategories must contain at least one category")
        List<@NotNull TechGuidanceCategory> affectedCategories,

        @NotBlank(message = "explanation must not be blank")
        String explanation,

        @NotBlank(message = "suggestedResolution must not be blank")
        String suggestedResolution
) {
    public TechCompatibilityIssue {
        affectedCategories = affectedCategories == null ? null : List.copyOf(affectedCategories);
    }
}
