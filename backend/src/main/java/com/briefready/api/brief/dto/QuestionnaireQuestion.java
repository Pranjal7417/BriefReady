package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Interactive clarification question derived from analysis gaps, carrying input configuration,
 * priority, capability flags for custom/not-sure/skip handling, and linked requirement references.
 */
public record QuestionnaireQuestion(
        @NotBlank(message = "question id must not be blank")
        String id,

        @NotBlank(message = "question prompt must not be blank")
        @Size(max = 500, message = "question prompt must not exceed 500 characters")
        String question,

        @NotBlank(message = "question reason must not be blank")
        @Size(max = 1000, message = "question reason must not exceed 1000 characters")
        String reason,

        @NotNull(message = "question priority must not be null")
        QuestionPriority priority,

        @NotBlank(message = "question dimension must not be blank")
        String dimension,

        @NotNull(message = "question inputType must not be null")
        QuestionInputType inputType,

        @NotNull(message = "options must not be null")
        List<@Valid QuestionOption> options,

        @NotNull(message = "relatedRequirementIds must not be null")
        List<@NotBlank(message = "relatedRequirementId must not be blank") String> relatedRequirementIds,

        boolean allowCustomAnswer,

        boolean allowNotSure,

        boolean allowSkip,

        @Size(max = 200, message = "placeholder must not exceed 200 characters")
        String placeholder,

        @Size(max = 40, message = "unit must not exceed 40 characters")
        String unit,

        @Valid
        PaymentGuidance paymentGuidance
) {
    public QuestionnaireQuestion {
        options = options == null ? null : List.copyOf(options);
        relatedRequirementIds = relatedRequirementIds == null ? null : List.copyOf(relatedRequirementIds);
    }

    public QuestionnaireQuestion(
            String id,
            String question,
            String reason,
            QuestionPriority priority,
            String dimension,
            QuestionInputType inputType,
            List<QuestionOption> options,
            List<String> relatedRequirementIds,
            boolean allowCustomAnswer,
            boolean allowNotSure,
            boolean allowSkip,
            String placeholder,
            String unit
    ) {
        this(
                id,
                question,
                reason,
                priority,
                dimension,
                inputType,
                options,
                relatedRequirementIds,
                allowCustomAnswer,
                allowNotSure,
                allowSkip,
                placeholder,
                unit,
                null
        );
    }

    @JsonIgnore
    @AssertTrue(message = "choice questions require at least one option and scalar questions must not define choice options")
    public boolean isOptionsValidForInputType() {
        if (inputType == null || options == null) {
            return true;
        }
        return switch (inputType) {
            case SINGLE_CHOICE, MULTIPLE_CHOICE -> !options.isEmpty() && hasDistinctOptionIds(options);
            case TEXT, NUMBER, DATE -> options.isEmpty();
        };
    }

    private static boolean hasDistinctOptionIds(List<QuestionOption> optionList) {
        Set<String> ids = new HashSet<>();
        for (QuestionOption option : optionList) {
            if (option == null || option.id() == null || option.id().isBlank()) {
                return false;
            }
            if (!ids.add(option.id().trim())) {
                return false;
            }
        }
        return true;
    }
}
