package com.briefready.analysis;

import com.briefready.ai.DeterministicPaymentGuidanceSupport;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import org.springframework.stereotype.Service;

/**
 * Stateless service generating context-aware payment gateway comparisons strictly
 * for payment-related projects without fabricating pricing or country availability.
 */
@Service
public class PaymentGuidanceService {

    public PaymentGuidance advise(TechGuidanceRequest request) {
        if (request == null || request.briefAnalysis() == null || request.developerPreferences() == null) {
            throw new IllegalArgumentException("TechGuidanceRequest, briefAnalysis, and developerPreferences must not be null");
        }
        return DeterministicPaymentGuidanceSupport.buildGuidance(
                request.briefAnalysis(),
                request.developerPreferences()
        );
    }
}
