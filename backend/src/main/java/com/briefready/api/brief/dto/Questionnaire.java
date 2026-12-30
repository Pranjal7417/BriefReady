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
 * Stateless questionnaire container grouping prioritized interactive clarification questions.
 */
public record Questionnaire(
        @NotBlank(message = "questionnaire id must not be blank")
        String id,

        @NotBlank(message = "questionnaire title must not be blank")
        @Size(max = 200, message = "questionnaire title must not exceed 200 characters")
        String title,

        @NotNull(message = "questions must not be null")
        @Size(max = 50, message = "questions must not exceed 50 items")
        List<@Valid QuestionnaireQuestion> questions
) {
    public Questionnaire {
        questions = questions == null ? null : List.copyOf(questions);
    }

    @JsonIgnore
    @AssertTrue(message = "questionnaire question ids must be unique")
    public boolean isQuestionIdsUnique() {
        if (questions == null) {
            return true;
        }
        Set<String> ids = new HashSet<>();
        for (QuestionnaireQuestion question : questions) {
            if (question != null && question.id() != null && !question.id().isBlank()) {
                if (!ids.add(question.id().trim())) {
                    return false;
                }
            }
        }
        return true;
    }
}
