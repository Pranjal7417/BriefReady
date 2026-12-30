package com.briefready.api.brief.dto;

/**
 * Distinguishes draft preview prompts (generated while critical decisions or required
 * technology stack approvals remain pending) from development-ready build prompts.
 */
public enum PromptReadinessStatus {
    DRAFT_PREVIEW,
    DEVELOPMENT_READY
}
