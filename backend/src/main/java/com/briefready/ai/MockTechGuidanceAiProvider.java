package com.briefready.ai;

import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Deterministic {@link TechGuidanceAiProvider} active in {@code dev} and {@code test} profiles.
 */
@Component
@Profile({"dev", "test"})
public class MockTechGuidanceAiProvider implements TechGuidanceAiProvider {

    @Override
    public TechGuidanceResponse recommend(TechGuidanceRequest request) {
        if (request == null || request.briefAnalysis() == null || request.developerPreferences() == null) {
            throw new AiProviderException("TechGuidanceRequest, briefAnalysis, and developerPreferences must not be null", false);
        }
        return DeterministicTechGuidanceSupport.buildFallbackResponse(request);
    }
}
