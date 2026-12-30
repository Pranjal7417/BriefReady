package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * User-submitted response to a single {@link QuestionnaireQuestion}, supporting choice selections,
 * scalar inputs (text, numeric, ISO date), custom answers, not-sure/skip states, and strict separation
 * between developer/user inputs, AI recommendations, and explicit client approval.
 */
public record QuestionnaireAnswer(
        @NotBlank(message = "questionId must not be blank")
        String questionId,

        @NotNull(message = "inputType must not be null")
        QuestionInputType inputType,

        @NotNull(message = "status must not be null")
        AnswerStatus status,

        @NotNull(message = "selectedOptionIds must not be null")
        List<@NotBlank(message = "selectedOptionId must not be blank") String> selectedOptionIds,

        @Size(max = 2000, message = "textValue must not exceed 2000 characters")
        String textValue,

        BigDecimal numberValue,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        LocalDate dateValue,

        @Size(max = 2000, message = "customAnswer must not exceed 2000 characters")
        String customAnswer,

        @Size(max = 1000, message = "note must not exceed 1000 characters")
        String note,

        DecisionRespondentRole respondentRole,

        boolean clientApproved
) {
    public QuestionnaireAnswer {
        selectedOptionIds = selectedOptionIds == null ? null : List.copyOf(selectedOptionIds);
        respondentRole = respondentRole == null ? DecisionRespondentRole.DEVELOPER : respondentRole;
    }

    public QuestionnaireAnswer(
            String questionId,
            QuestionInputType inputType,
            AnswerStatus status,
            List<String> selectedOptionIds,
            String textValue,
            BigDecimal numberValue,
            LocalDate dateValue,
            String customAnswer,
            String note
    ) {
        this(
                questionId,
                inputType,
                status,
                selectedOptionIds,
                textValue,
                numberValue,
                dateValue,
                customAnswer,
                note,
                DecisionRespondentRole.DEVELOPER,
                false
        );
    }

    @JsonIgnore
    @AssertTrue(message = "answer payload must match status and inputType constraints")
    public boolean isAnswerPayloadValid() {
        if (inputType == null || status == null || selectedOptionIds == null) {
            return true;
        }

        boolean hasOptions = !selectedOptionIds.isEmpty();
        boolean hasText = hasText(textValue);
        boolean hasNumber = numberValue != null;
        boolean hasDate = dateValue != null;
        boolean hasCustom = hasText(customAnswer);

        if (status == AnswerStatus.NOT_SURE || status == AnswerStatus.SKIPPED) {
            return !hasOptions && !hasText && !hasNumber && !hasDate && !hasCustom;
        }

        if (!hasDistinctSelectedIds(selectedOptionIds)) {
            return false;
        }

        return switch (inputType) {
            case SINGLE_CHOICE -> ((selectedOptionIds.size() == 1) ^ hasCustom)
                    && !hasText && !hasNumber && !hasDate;
            case MULTIPLE_CHOICE -> (hasOptions || hasCustom)
                    && !hasText && !hasNumber && !hasDate;
            case TEXT -> (hasText || hasCustom)
                    && !hasOptions && !hasNumber && !hasDate;
            case NUMBER -> (hasNumber || hasCustom)
                    && !hasOptions && !hasText && !hasDate;
            case DATE -> (hasDate || hasCustom)
                    && !hasOptions && !hasText && !hasNumber;
        };
    }

    @JsonIgnore
    @AssertTrue(message = "developer or AI selections and non-answered states cannot be marked clientApproved")
    public boolean isApprovalValidForRespondent() {
        if (!clientApproved) {
            return true;
        }
        return status == AnswerStatus.ANSWERED && respondentRole == DecisionRespondentRole.CLIENT;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean hasDistinctSelectedIds(List<String> ids) {
        Set<String> seen = new HashSet<>();
        for (String id : ids) {
            if (id == null || id.isBlank() || !seen.add(id.trim())) {
                return false;
            }
        }
        return true;
    }
}
