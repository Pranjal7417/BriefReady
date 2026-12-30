package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.ai.AiProviderException;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ReadinessAssessment;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Stateless application service coordinating requirement extraction, deterministic classification,
 * evidence validation, contradiction detection, deterministic brief generation, clarification questions,
 * and readiness assessment via the configured {@link AiProvider}.
 */
@Service
public class BriefAnalysisService {

    static final int MIN_REQUEST_LENGTH = 10;
    static final int MAX_REQUEST_LENGTH = 20_000;

    private final AiProvider aiProvider;

    public BriefAnalysisService(AiProvider aiProvider) {
        this.aiProvider = aiProvider;
    }

    /**
     * Extracts, classifies, validates evidence, detects contradictions, and deterministically generates
     * a {@link BriefAnalysisResponse}.
     *
     * @param request validated analysis request
     * @return evidence-grounded {@link BriefAnalysisResponse}
     */
    public BriefAnalysisResponse analyze(AnalyzeRequest request) {
        if (request == null || request.originalRequest() == null || request.originalRequest().isBlank()) {
            throw new AiProviderException("AnalyzeRequest and originalRequest must not be blank", false);
        }

        String originalRequest = request.originalRequest();
        if (originalRequest.length() < MIN_REQUEST_LENGTH || originalRequest.length() > MAX_REQUEST_LENGTH) {
            throw new AiProviderException(
                    "Client request length must be between " + MIN_REQUEST_LENGTH + " and " + MAX_REQUEST_LENGTH + " characters",
                    false
            );
        }

        BriefAnalysisResponse raw = aiProvider.analyze(request);
        if (raw == null) {
            throw new AiProviderException("AI provider returned an empty brief analysis response", false);
        }

        return buildGroundedResponse(request.originalRequest(), raw);
    }

    private BriefAnalysisResponse buildGroundedResponse(String originalRequest, BriefAnalysisResponse raw) {
        RequirementClassifier.ClassificationResult classified = RequirementClassifier.classify(
                originalRequest,
                raw.confirmedRequirements(),
                raw.unclearRequirements(),
                raw.missingDecisions()
        );

        ContradictionDetector.DetectionResult conflictResult = ContradictionDetector.detect(
                originalRequest,
                classified.confirmed(),
                classified.unclear(),
                raw.contradictions()
        );

        List<EvidenceItem> verifiedEvidence = EvidenceValidator.validateAndLinkEvidence(
                originalRequest,
                raw.evidence(),
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.mergedIdRemap(),
                classified.preservedEvidenceQuotesById()
        );

        List<Deliverable> deliverablesChecklist = BriefGenerator.buildDeliverablesChecklist(
                originalRequest,
                raw.deliverables(),
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.missing(),
                classified.mergedIdRemap()
        );

        ReadinessAssessment readinessAssessment = ReadinessAssessor.assess(
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.missing(),
                deliverablesChecklist,
                conflictResult.contradictions()
        );

        List<ClarificationQuestion> clarificationQuestions = ClarificationQuestionGenerator.generate(
                originalRequest,
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.missing(),
                conflictResult.contradictions(),
                readinessAssessment,
                raw.clarificationQuestions()
        );

        DraftBrief draftBrief = BriefGenerator.generateDraftBrief(
                originalRequest,
                raw.draftBrief(),
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.missing(),
                deliverablesChecklist,
                conflictResult.contradictions(),
                clarificationQuestions
        );

        return new BriefAnalysisResponse(
                originalRequest,
                conflictResult.updatedConfirmed(),
                conflictResult.updatedUnclear(),
                classified.missing(),
                verifiedEvidence,
                deliverablesChecklist,
                clarificationQuestions,
                draftBrief,
                conflictResult.contradictions(),
                readinessAssessment
        );
    }
}
