package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DeliverableAndReadinessConsistencyTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Client Portal Brief",
            "Overview",
            List.of(),
            List.of(),
            null,
            List.of(),
            List.of()
    );

    private static final ReadinessAssessment PLACEHOLDER_READINESS = new ReadinessAssessment(
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING
    );

    @Test
    void promotesDeliverablesBackedByVerifiedPositiveRequirementsEvenWhenProviderMarksUnconfirmed() {
        String source = "Build a customer portal web app with role-based login and invoice PDF export, "
                + "though exact user roles are still open and mobile apps are excluded.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Deliverables", "Customer portal web application", RequirementClassification.CONFIRMED, "customer portal web app", "Explicit portal deliverable."),
                        new Requirement("REQ-2", "Features", "Role-based login", RequirementClassification.CONFIRMED, "role-based login", "Confirmed authentication feature."),
                        new Requirement("REQ-3", "Features", "Invoice PDF export", RequirementClassification.CONFIRMED, "invoice PDF export", "Confirmed export feature."),
                        new Requirement("REQ-4", "Constraints", "Exclude mobile apps", RequirementClassification.CONFIRMED, "mobile apps are excluded", "Explicit exclusion.")
                ),
                List.of(
                        // Broad overlapping quote attached by provider to an unresolved detail
                        new Requirement("REQ-5", "Features", "Exact user role permissions", RequirementClassification.UNCLEAR, "role-based login and invoice PDF export, though exact user roles are still open", "Exact roles unspecified.")
                ),
                List.of(
                        new Requirement("REQ-6", "Acceptance Criteria", "UAT sign-off rules", RequirementClassification.MISSING, null, "Not provided.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Customer portal web application", "customer portal web app", false, false),
                        new Deliverable("DEL-2", "Invoice PDF export module", "REQ-3", false, false),
                        new Deliverable("DEL-3", "User role permission matrix", "exact user roles are still open", false, false),
                        new Deliverable("DEL-4", "Native mobile application", "mobile apps", true, false),
                        new Deliverable("DEL-5", "Forged billing engine", "fabricated billing quote", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-1", "REQ-2", "REQ-3", "REQ-4");
        assertThat(response.unclearRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-5");

        assertThat(response.deliverables()).hasSize(5);
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(0).source()).isEqualTo("customer portal web app");

        assertThat(response.deliverables().get(1).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).source()).isEqualTo("invoice PDF export");

        // Unresolved role matrix, negated exclusion, and unverified claim must remain unconfirmed
        assertThat(response.deliverables().get(2).confirmed()).isFalse();
        assertThat(response.deliverables().get(3).confirmed()).isFalse();
        assertThat(response.deliverables().get(3).source()).isNull();
        assertThat(response.deliverables().get(4).confirmed()).isFalse();
        assertThat(response.deliverables().get(4).source()).isNull();

        assertThat(response.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(response.readinessAssessment().deliverables()).isNotEqualTo(ReadinessStatus.MISSING);
    }

    @Test
    void mapsCategoryAliasesAndNeverMarksExplicitDeliverablesMissing() {
        String source = "Deliver an admin analytics dashboard package and invoice PDF exporter by July 15, owned by client Ops, hosted on AWS.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Key Deliverables", "Admin analytics dashboard package", RequirementClassification.CONFIRMED, "admin analytics dashboard package", "Explicit deliverable."),
                        new Requirement("REQ-2", "Project Deliverables", "Invoice PDF exporter", RequirementClassification.CONFIRMED, "invoice PDF exporter", "Explicit deliverable."),
                        new Requirement("REQ-3", "Target Timeline", "Deliver by July 15", RequirementClassification.CONFIRMED, "by July 15", "Concrete date."),
                        new Requirement("REQ-4", "Ownership & Roles", "Client Ops owns rollout", RequirementClassification.CONFIRMED, "owned by client Ops", "Explicit owner."),
                        new Requirement("REQ-5", "Hosting & Budget", "Hosted on AWS", RequirementClassification.CONFIRMED, "hosted on AWS", "Explicit hosting constraint.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::category)
                .containsExactly(
                        "Deliverables",
                        "Deliverables",
                        "Dates & Deadlines",
                        "Responsibilities",
                        "Constraints"
                );
        assertThat(response.deliverables())
                .hasSize(2)
                .allSatisfy(del -> assertThat(del.confirmed()).isTrue());

        ReadinessAssessment readiness = response.readinessAssessment();
        assertThat(readiness.deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.timeline()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.responsibilities()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.constraints()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);
    }

    @Test
    void requiresClarificationForIncompleteOrConditionalTimelinesInsteadOfReadyOrMissing() {
        String source = "Build a customer portal web app and please launch by next month if possible.";

        AiProvider providerWithConfirmedConditionalDate = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Deliverables", "Customer portal web app", RequirementClassification.CONFIRMED, "customer portal web app", "Explicit portal."),
                        new Requirement("REQ-2", "Delivery Timeline", "Launch by next month if possible", RequirementClassification.CONFIRMED, "launch by next month if possible", "Conditional timeline.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse first = new BriefAnalysisService(providerWithConfirmedConditionalDate)
                .analyze(new AnalyzeRequest(source));

        assertThat(first.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-1");
        assertThat(first.unclearRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-2");
        assertThat(first.draftBrief().timeline()).startsWith("To be confirmed");
        assertThat(first.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(first.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(first.clarificationQuestions())
                .anySatisfy(q -> assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH));

        // Even if AI puts an incomplete timeline under MISSING, source phrase promotes it to UNCLEAR / NEEDS_CLARIFICATION
        AiProvider providerWithMissingTimeline = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Deliverables", "Customer portal web app", RequirementClassification.CONFIRMED, "customer portal web app", "Explicit portal.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-2", "Timeline & Milestones", "Exact target launch date unspecified", RequirementClassification.MISSING, null, "Only relative target provided.")
                ),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse second = new BriefAnalysisService(providerWithMissingTimeline)
                .analyze(new AnalyzeRequest(source));

        assertThat(second.missingDecisions()).isEmpty();
        assertThat(second.unclearRequirements())
                .hasSize(1)
                .first()
                .satisfies(req -> {
                    assertThat(req.category()).isEqualTo("Dates & Deadlines");
                    assertThat(req.evidence()).containsIgnoringCase("next month if possible");
                });
        assertThat(second.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
    }
}
