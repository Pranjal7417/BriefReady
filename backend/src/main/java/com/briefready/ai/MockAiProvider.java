package com.briefready.ai;

import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Deterministic {@link AiProvider} implementation restricted to {@code dev} and {@code test} profiles.
 */
@Component
@Profile({"dev", "test"})
public class MockAiProvider implements AiProvider {

    private static final int MAX_QUOTE_LENGTH = 80;

    @Override
    public BriefAnalysisResponse analyze(AnalyzeRequest request) {
        if (request == null || request.originalRequest() == null || request.originalRequest().isBlank()) {
            throw new AiProviderException("AnalyzeRequest and originalRequest must not be blank");
        }

        String originalRequest = request.originalRequest();
        String sourceQuote = extractLeadingQuote(originalRequest);

        Requirement confirmed = new Requirement(
                "REQ-1",
                "Core Scope",
                "Deliver the primary capability described in the client request.",
                RequirementClassification.CONFIRMED,
                sourceQuote,
                "Explicitly stated in the opening client request text."
        );

        Requirement unclear = new Requirement(
                "REQ-2",
                "Operational Details",
                "Define target user roles, edge-case workflows, and non-functional expectations.",
                RequirementClassification.UNCLEAR,
                sourceQuote,
                "High-level intent is present, but concrete boundaries and role rules are unspecified."
        );

        Requirement missing = new Requirement(
                "REQ-3",
                "Acceptance Criteria",
                "Formal sign-off criteria, ownership boundaries, and target delivery milestones.",
                RequirementClassification.MISSING,
                null,
                "No acceptance criteria or sign-off responsibilities were provided in the request."
        );

        EvidenceItem evidence = new EvidenceItem(
                "EV-1",
                sourceQuote,
                true,
                0,
                sourceQuote.length(),
                List.of("REQ-1", "REQ-2")
        );

        Deliverable deliverable = new Deliverable(
                "DEL-1",
                "MVP application module covering confirmed core request scope",
                sourceQuote,
                true,
                false
        );

        ClarificationQuestion question = new ClarificationQuestion(
                "Q-1",
                "What specific acceptance criteria and target timeline must be met for MVP sign-off?",
                QuestionPriority.HIGH,
                "Acceptance criteria and milestone ownership are missing from the pasted request."
        );

        DraftBrief draftBrief = new DraftBrief(
                "Mock Project Brief (Development Sample)",
                "Deterministic sample brief generated from the submitted client request for local development and testing.",
                List.of("Core workflow extracted from confirmed client request"),
                List.of("Unspecified third-party integrations pending client confirmation"),
                "Pending client timeline confirmation",
                List.of("Development mock mode: no external AI call executed"),
                List.of("Client confirms scope boundaries and acceptance checklist prior to kickoff")
        );

        Contradiction contradiction = new Contradiction(
                "CON-1",
                "Sample scope-vs-timeline risk placeholder for development verification.",
                List.of(sourceQuote, "No explicit timeline or acceptance threshold provided"),
                "Moderate risk of scope expansion without milestone sign-off."
        );

        ReadinessAssessment readiness = new ReadinessAssessment(
                ReadinessStatus.READY,
                ReadinessStatus.READY,
                ReadinessStatus.NEEDS_CLARIFICATION,
                ReadinessStatus.MISSING,
                ReadinessStatus.NEEDS_CLARIFICATION,
                ReadinessStatus.MISSING,
                java.util.Map.of(
                        "scope", "Scope is ready with confirmed core request details.",
                        "deliverables", "Deliverables are ready with 1 confirmed deliverable.",
                        "timeline", "Timeline needs clarification: target delivery date is unspecified.",
                        "responsibilities", "Responsibilities are missing from the sample request.",
                        "constraints", "Constraints need clarification in development mock output.",
                        "acceptanceCriteria", "Acceptance Criteria are missing from the sample request."
                )
        );

        return new BriefAnalysisResponse(
                originalRequest,
                List.of(confirmed),
                List.of(unclear),
                List.of(missing),
                List.of(evidence),
                List.of(deliverable),
                List.of(question),
                draftBrief,
                List.of(contradiction),
                readiness
        );
    }

    private String extractLeadingQuote(String text) {
        if (text.length() <= MAX_QUOTE_LENGTH) {
            return text;
        }
        int end = MAX_QUOTE_LENGTH;
        if (Character.isLetterOrDigit(text.charAt(end - 1)) && Character.isLetterOrDigit(text.charAt(end))) {
            int lastSpace = text.lastIndexOf(' ', end - 1);
            if (lastSpace > 10) {
                end = lastSpace;
            }
        }
        return text.substring(0, end).stripTrailing();
    }
}
