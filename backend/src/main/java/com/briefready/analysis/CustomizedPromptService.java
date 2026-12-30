package com.briefready.analysis;

import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.ToolCustomizationProfile;
import org.springframework.stereotype.Service;

/**
 * Orchestrates tool-customized prompt generation across both {@link PromptDeliveryMode#MASTER}
 * and {@link PromptDeliveryMode#PHASE_WISE} modes without assuming unavailable tool capabilities.
 */
@Service
public class CustomizedPromptService {

    private final CodingPromptService codingPromptService;
    private final PhasedPromptService phasedPromptService;

    public CustomizedPromptService(
            CodingPromptService codingPromptService,
            PhasedPromptService phasedPromptService
    ) {
        this.codingPromptService = codingPromptService;
        this.phasedPromptService = phasedPromptService;
    }

    public CustomizedPromptResponse generate(CustomizedPromptRequest request) {
        if (request == null || request.briefAnalysis() == null || request.developerPreferences() == null
                || request.blueprint() == null || request.deliveryMode() == null) {
            throw new IllegalArgumentException("CustomizedPromptRequest required fields must not be null");
        }

        ToolCustomizationProfile toolProfile = ToolPromptCustomizationSupport.buildProfile(
                request.developerPreferences(),
                request.deliveryMode()
        );

        if (request.deliveryMode() == PromptDeliveryMode.MASTER) {
            PromptTargetMode targetMode = request.targetMode() != null
                    ? request.targetMode()
                    : PromptTargetMode.MASTER;
            CodingPromptResponse masterPrompt = codingPromptService.generate(new CodingPromptRequest(
                    request.briefAnalysis(),
                    request.developerPreferences(),
                    request.blueprint(),
                    targetMode,
                    request.additionalEngineeringNotes()
            ));
            return new CustomizedPromptResponse(PromptDeliveryMode.MASTER, toolProfile, masterPrompt, null);
        }

        PhasedPromptResponse phaseWise = phasedPromptService.generate(new PhasedPromptRequest(
                request.briefAnalysis(),
                request.developerPreferences(),
                request.blueprint(),
                request.maxCharsPerPrompt()
        ));
        return new CustomizedPromptResponse(PromptDeliveryMode.PHASE_WISE, toolProfile, null, phaseWise);
    }
}
