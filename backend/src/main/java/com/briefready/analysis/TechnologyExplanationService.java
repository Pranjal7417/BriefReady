package com.briefready.analysis;

import com.briefready.ai.DeterministicTechGuidanceSupport;
import com.briefready.ai.DeterministicTechnologyExplanationSupport;
import com.briefready.api.brief.dto.TechExplanationRequest;
import com.briefready.api.brief.dto.TechExplanationResponse;
import com.briefready.api.brief.dto.TechnologyExplanation;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Stateless service generating independent, beginner-friendly explanations for every discrete
 * technology recommended for a project brief without exposing unnecessary technical jargon
 * or blending recommendations with client requirements.
 */
@Service
public class TechnologyExplanationService {

    public TechExplanationResponse explain(TechExplanationRequest request) {
        if (request == null || request.briefAnalysis() == null
                || request.developerPreferences() == null || request.recommendations() == null) {
            throw new IllegalArgumentException("TechExplanationRequest fields must not be null");
        }

        List<TechnologyExplanation> explanations = DeterministicTechnologyExplanationSupport.explainAll(
                request.briefAnalysis(),
                request.developerPreferences(),
                request.recommendations()
        );

        return new TechExplanationResponse(
                DeterministicTechGuidanceSupport.ADVISORY_DISCLAIMER,
                explanations
        );
    }
}
