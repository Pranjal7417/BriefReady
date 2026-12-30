package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BriefGenerationTest {

    private static final ReadinessAssessment SAMPLE_READINESS = new ReadinessAssessment(
            ReadinessStatus.READY,
            ReadinessStatus.READY,
            ReadinessStatus.READY,
            ReadinessStatus.MISSING,
            ReadinessStatus.READY,
            ReadinessStatus.READY
    );

    @Test
    void generatesDeterministicDraftBriefAndChecklistFromValidatedConfirmedData() {
        String source = "Build a B2B client portal with PDF invoice upload, launch by June 15, hosted on AWS only, and signed off after UAT passes all 5 test cases.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "B2B client portal", RequirementClassification.CONFIRMED, "B2B client portal", "Explicitly stated."),
                        new Requirement("REQ-2", "Deliverables", "PDF invoice upload module", RequirementClassification.CONFIRMED, "PDF invoice upload", "Explicit deliverable."),
                        new Requirement("REQ-3", "Dates & Deadlines", "Launch by June 15", RequirementClassification.CONFIRMED, "launch by June 15", "Explicit date."),
                        new Requirement("REQ-4", "Constraints", "Hosted on AWS only", RequirementClassification.CONFIRMED, "hosted on AWS only", "Explicit hosting constraint."),
                        new Requirement("REQ-5", "Acceptance Criteria", "Signed off after UAT passes all 5 test cases", RequirementClassification.CONFIRMED, "signed off after UAT passes all 5 test cases", "Explicit sign-off criteria.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "PDF invoice upload module", "PDF invoice upload", true, false),
                        new Deliverable("DEL-2", "Ungrounded analytics suite", "fabricated quote", true, false)
                ),
                List.of(),
                new DraftBrief(
                        "",
                        "Raw LLM overview that should be replaced deterministically",
                        List.of("Hallucinated feature"),
                        List.of("Native mobile app"),
                        "2 weeks (hallucinated)",
                        List.of("Hallucinated budget"),
                        List.of("Hallucinated criteria")
                ),
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));
        DraftBrief brief = response.draftBrief();

        assertThat(brief.title()).isEqualTo("B2B client portal");
        assertThat(brief.overview()).contains("B2B client portal").contains("5 confirmed requirement(s)");
        assertThat(brief.inScope()).contains("B2B client portal", "PDF invoice upload module");
        assertThat(brief.inScope()).doesNotContain("Hallucinated feature", "Ungrounded analytics suite");
        assertThat(brief.outOfScope()).containsExactly("Native mobile app");
        assertThat(brief.timeline()).isEqualTo("Launch by June 15");
        assertThat(brief.constraints()).containsExactly("Hosted on AWS only");
        assertThat(brief.acceptanceCriteria()).containsExactly("Signed off after UAT passes all 5 test cases");

        assertThat(response.deliverables()).hasSize(2);
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
    }

    @Test
    void marksUnclearAndMissingSectionsAsToBeConfirmedAndBlocksUnconfirmedDeliverables() {
        String source = "We need a client dashboard launched ASAP with automated email notifications.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Features", "Client dashboard", RequirementClassification.CONFIRMED, "client dashboard", "Explicit feature.")
                ),
                List.of(
                        new Requirement("REQ-2", "Dates & Deadlines", "Target launch ASAP", RequirementClassification.UNCLEAR, "launched ASAP", "Vague timeline."),
                        new Requirement("REQ-3", "Features", "Automated email notifications", RequirementClassification.UNCLEAR, "automated email notifications", "Triggers unspecified.")
                ),
                List.of(
                        new Requirement("REQ-4", "Constraints", "Budget cap and hosting rules", RequirementClassification.MISSING, null, "Not mentioned."),
                        new Requirement("REQ-5", "Acceptance Criteria", "QA sign-off checklist", RequirementClassification.MISSING, null, "Not mentioned.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Client dashboard UI", "client dashboard", true, false),
                        new Deliverable("DEL-2", "Automated email notifications service", "automated email notifications", true, false)
                ),
                List.of(),
                new DraftBrief(
                        "Client Dashboard Brief",
                        "Should be replaced",
                        List.of(),
                        List.of(),
                        "Tomorrow",
                        List.of(),
                        List.of()
                ),
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));
        DraftBrief brief = response.draftBrief();

        assertThat(brief.title()).isEqualTo("Client Dashboard Brief");
        assertThat(brief.overview()).contains("to be confirmed");
        assertThat(brief.timeline()).startsWith("To be confirmed").contains("Target launch ASAP");
        assertThat(brief.constraints()).containsExactly("To be confirmed: Budget cap and hosting rules");
        assertThat(brief.acceptanceCriteria()).containsExactly("To be confirmed: QA sign-off checklist");

        assertThat(brief.inScope()).containsExactly("Client dashboard", "Client dashboard UI");
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
    }

    @Test
    void addsConfirmedDeliverableCategoryRequirementsToChecklistAndDefaultsEmptySectionsToToBeConfirmed() {
        String source = "Deliver an interactive onboarding checklist PDF for new enterprise customers.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement(
                                "REQ-1",
                                "Deliverables",
                                "Interactive onboarding checklist PDF",
                                RequirementClassification.CONFIRMED,
                                "interactive onboarding checklist PDF",
                                "Explicit deliverable."
                        )
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.deliverables())
                .hasSize(1)
                .first()
                .satisfies(del -> {
                    assertThat(del.confirmed()).isTrue();
                    assertThat(del.description()).isEqualTo("Interactive onboarding checklist PDF");
                    assertThat(del.source()).isEqualTo("interactive onboarding checklist PDF");
                });

        assertThat(response.draftBrief().timeline()).isEqualTo("To be confirmed");
        assertThat(response.draftBrief().constraints()).containsExactly("To be confirmed");
        assertThat(response.draftBrief().acceptanceCriteria()).containsExactly("To be confirmed");
    }
}
