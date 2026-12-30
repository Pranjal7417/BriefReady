package com.briefready.ai;

import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;

/**
 * Provider-independent SPI for generating advisory technology recommendations across
 * frontend, backend, database, security, testing, and deployment.
 */
@FunctionalInterface
public interface TechGuidanceAiProvider {

    /**
     * Produces tailored advisory recommendations grounded in the supplied brief analysis
     * and developer preferences without altering client requirements.
     *
     * @param request validated brief analysis and developer preferences
     * @return advisory recommendation response covering all six domains
     * @throws AiProviderException if the provider fails, times out, or returns unusable output
     */
    TechGuidanceResponse recommend(TechGuidanceRequest request);
}
