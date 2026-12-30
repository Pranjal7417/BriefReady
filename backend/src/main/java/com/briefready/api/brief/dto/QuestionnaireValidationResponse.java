package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Validation and provenance classification result strictly separating original client-confirmed
 * facts, internal user-provided decisions, client-approved decisions, AI recommendations,
 * and unresolved decisions.
 */
public record QuestionnaireValidationResponse(
        boolean valid,

        @NotNull(message = "errors must not be null")
        List<@Valid AnswerValidationError> errors,

        @NotNull(message = "originalClientConfirmed must not be null")
        List<@Valid Requirement> originalClientConfirmed,

        @NotNull(message = "userProvidedDecisions must not be null")
        List<@Valid ValidatedAnswerDecision> userProvidedDecisions,

        @NotNull(message = "clientApprovedDecisions must not be null")
        List<@Valid ValidatedAnswerDecision> clientApprovedDecisions,

        @NotNull(message = "aiRecommendations must not be null")
        List<@Valid ValidatedAnswerDecision> aiRecommendations,

        @NotNull(message = "unresolvedDecisions must not be null")
        List<@Valid ValidatedAnswerDecision> unresolvedDecisions
) {
    public QuestionnaireValidationResponse {
        errors = errors == null ? List.of() : List.copyOf(errors);
        originalClientConfirmed = originalClientConfirmed == null ? List.of() : List.copyOf(originalClientConfirmed);
        userProvidedDecisions = userProvidedDecisions == null ? List.of() : List.copyOf(userProvidedDecisions);
        clientApprovedDecisions = clientApprovedDecisions == null ? List.of() : List.copyOf(clientApprovedDecisions);
        aiRecommendations = aiRecommendations == null ? List.of() : List.copyOf(aiRecommendations);
        unresolvedDecisions = unresolvedDecisions == null ? List.of() : List.copyOf(unresolvedDecisions);
    }
}
