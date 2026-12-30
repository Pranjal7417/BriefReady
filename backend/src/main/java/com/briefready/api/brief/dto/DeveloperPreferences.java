package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stateless developer profile and delivery constraints used to tailor technical guidance
 * and AI coding prompts without altering original client-confirmed facts.
 */
public record DeveloperPreferences(
        @NotNull(message = "experienceLevel must not be null")
        ExperienceLevel experienceLevel,

        @NotEmpty(message = "preferredLanguages must include at least one programming language")
        @Size(max = 10, message = "preferredLanguages must not exceed 10 languages")
        List<@NotBlank(message = "language entry must not be blank") @Size(max = 50, message = "language name must not exceed 50 characters") String> preferredLanguages,

        @NotNull(message = "budgetTier must not be null")
        BudgetTier budgetTier,

        @DecimalMin(value = "0.0", inclusive = true, message = "maxBudgetUsd must not be negative")
        BigDecimal maxBudgetUsd,

        @NotNull(message = "projectComplexity must not be null")
        ProjectComplexity projectComplexity,

        @NotNull(message = "developmentTimeline must not be null")
        @Valid
        DevelopmentTimeline developmentTimeline,

        @NotNull(message = "preferredAiTool must not be null")
        AiCodingTool preferredAiTool,

        @Size(max = 80, message = "customAiToolName must not exceed 80 characters")
        String customAiToolName,

        @Size(max = 500, message = "additionalNotes must not exceed 500 characters")
        String additionalNotes
) {
    public DeveloperPreferences {
        preferredLanguages = preferredLanguages == null ? null : List.copyOf(preferredLanguages);
    }

    @JsonIgnore
    @AssertTrue(message = "customAiToolName must be provided when preferredAiTool is OTHER")
    public boolean isCustomAiToolValid() {
        if (preferredAiTool != AiCodingTool.OTHER) {
            return true;
        }
        return customAiToolName != null && !customAiToolName.isBlank();
    }

    @JsonIgnore
    @AssertTrue(message = "preferredLanguages must not contain duplicate entries")
    public boolean isPreferredLanguagesDistinct() {
        if (preferredLanguages == null) {
            return true;
        }
        Set<String> seen = new HashSet<>();
        for (String lang : preferredLanguages) {
            if (lang != null && !lang.isBlank()) {
                if (!seen.add(lang.trim().toLowerCase(Locale.ROOT))) {
                    return false;
                }
            }
        }
        return true;
    }
}
