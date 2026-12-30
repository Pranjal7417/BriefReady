package com.briefready.api.brief.dto;

/**
 * Identifies who supplied or selected a questionnaire answer.
 * Only explicit {@link #CLIENT} answers with explicit approval can qualify as client-approved decisions.
 */
public enum DecisionRespondentRole {
    DEVELOPER,
    USER,
    CLIENT,
    AI
}
