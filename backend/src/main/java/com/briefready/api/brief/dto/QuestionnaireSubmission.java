package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stateless submission bundle pairing a questionnaire identifier with user-supplied answers.
 */
public record QuestionnaireSubmission(
        @NotBlank(message = "questionnaireId must not be blank")
        String questionnaireId,

        @NotEmpty(message = "answers must not be empty")
        @Size(max = 50, message = "answers must not exceed 50 items")
        List<@Valid QuestionnaireAnswer> answers
) {
    public QuestionnaireSubmission {
        answers = answers == null ? null : List.copyOf(answers);
    }

    @JsonIgnore
    @AssertTrue(message = "answers must not contain duplicate questionId entries")
    public boolean isAnswerQuestionIdsUnique() {
        if (answers == null) {
            return true;
        }
        Set<String> questionIds = new HashSet<>();
        for (QuestionnaireAnswer answer : answers) {
            if (answer != null && answer.questionId() != null && !answer.questionId().isBlank()) {
                if (!questionIds.add(answer.questionId().trim())) {
                    return false;
                }
            }
        }
        return true;
    }
}
