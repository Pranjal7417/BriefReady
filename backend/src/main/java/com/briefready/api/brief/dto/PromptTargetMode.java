package com.briefready.api.brief.dto;

/**
 * Target execution scope for generated copyable AI development prompts,
 * supporting explicit {@link #MASTER} and {@link #PHASE_WISE} modes alongside scoped slices.
 */
public enum PromptTargetMode {
    MASTER,
    PHASE_WISE,
    FULL_MVP,
    PHASED_PLAN,
    BACKEND_API,
    FRONTEND_UI,
    TEST_PLAN
}
