package com.briefready.api.brief.dto;

/**
 * High-level delivery mode selecting either a single cohesive Master prompt
 * or sequential Phase-Wise prompts.
 */
public enum PromptDeliveryMode {
    MASTER,
    PHASE_WISE
}
