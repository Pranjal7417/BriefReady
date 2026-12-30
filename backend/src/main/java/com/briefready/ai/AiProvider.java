package com.briefready.ai;

import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;

/**
 * Provider-independent Service Provider Interface (SPI) for analyzing client requests
 * into structured, evidence-grounded project briefs.
 */
@FunctionalInterface
public interface AiProvider {

    /**
     * Analyzes the supplied client request and produces a structured brief response.
     *
     * @param request the validated client request payload
     * @return structured analysis response matching the API contract
     * @throws AiProviderException if the provider is unavailable, times out, or returns unusable output
     */
    BriefAnalysisResponse analyze(AnalyzeRequest request);
}
