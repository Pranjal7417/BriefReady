package com.briefready.api.brief.dto;

/**
 * Indicates whether a developer chose an AI recommendation, a listed alternative,
 * or a custom technology entry.
 */
public enum TechSelectionSource {
    RECOMMENDED,
    ALTERNATIVE,
    CUSTOM,
    NOT_REQUIRED
}
