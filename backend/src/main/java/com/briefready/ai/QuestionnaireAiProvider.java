package com.briefready.ai;

import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;

/**
 * Provider-independent Service Provider Interface (SPI) for generating project-specific
 * interactive clarification questionnaires from unresolved requirements.
 */
@FunctionalInterface
public interface QuestionnaireAiProvider {

    /**
     * Generates a candidate {@link Questionnaire} targeting the {@code UNCLEAR} and {@code MISSING}
     * items in the supplied request without questioning confirmed facts.
     *
     * @param request validated generation request containing source text, requirement lists, and evidence
     * @return structured questionnaire response matching the API contract
     * @throws AiProviderException if the provider is unavailable, times out, or returns unusable output
     */
    Questionnaire generate(QuestionnaireGenerationRequest request);
}
