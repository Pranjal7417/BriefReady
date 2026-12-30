package com.briefready.api.brief.dto;

/**
 * Tracks the authoritative origin of a requirement or clarification decision so client sign-off
 * is never confused with internal developer choices or AI recommendations.
 */
public enum DecisionProvenance {
    CLIENT_CONFIRMED_ORIGINAL,
    USER_PROVIDED,
    CLIENT_APPROVED,
    AI_RECOMMENDED,
    UNRESOLVED
}
