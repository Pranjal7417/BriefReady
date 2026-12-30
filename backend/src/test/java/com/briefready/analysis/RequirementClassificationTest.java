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

class RequirementClassificationTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
            "Overview",
            List.of("Portal"),
            List.of(),
            "June 30",
            List.of(),
            List.of()
    );

    private static final ReadinessAssessment SAMPLE_READINESS = new ReadinessAssessment(
            ReadinessStatus.READY,
            ReadinessStatus.NEEDS_CLARIFICATION,
            ReadinessStatus.READY,
            ReadinessStatus.MISSING,
            ReadinessStatus.NEEDS_CLARIFICATION,
            ReadinessStatus.MISSING
    );

    @Test
    void keepsExplicitSupportedRequirementAsConfirmed() {
        String source = "Build a B2B web portal with Admin and Client login by June 30.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Features",
                        "Admin and Client login",
                        RequirementClassification.CONFIRMED,
                        "Admin and Client login",
                        "Explicitly stated user roles."
                )),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Role-based login module", "Admin and Client login", true, false)),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .hasSize(1)
                .first()
                .satisfies(req -> {
                    assertThat(req.classification()).isEqualTo(RequirementClassification.CONFIRMED);
                    assertThat(req.evidence()).isEqualTo("Admin and Client login");
                });
        assertThat(response.unclearRequirements()).isEmpty();
        assertThat(response.missingDecisions()).isEmpty();
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
    }

    @Test
    void classifiesVagueIncompleteOrConflictingMentionsAsUnclear() {
        String source = "We need a client dashboard launched ASAP, maybe with billing, and no integrations even though QuickBooks sync is desired.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement(
                                "REQ-1",
                                "Dates & Deadlines",
                                "Target launch ASAP",
                                RequirementClassification.CONFIRMED,
                                "launched ASAP",
                                "Timeline mention."
                        ),
                        new Requirement(
                                "REQ-2",
                                "Features",
                                "Possible billing module",
                                RequirementClassification.CONFIRMED,
                                "maybe with billing",
                                "Feature mention."
                        ),
                        new Requirement(
                                "REQ-3",
                                "Constraints",
                                "External integration scope",
                                RequirementClassification.CONFIRMED,
                                "no integrations even though QuickBooks sync is desired",
                                "Conflicting integration preference."
                        )
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.unclearRequirements())
                .hasSize(3)
                .allSatisfy(req -> assertThat(req.classification()).isEqualTo(RequirementClassification.UNCLEAR));
    }

    @Test
    void classifiesAbsentDecisionsAsMissingWithNullEvidence() {
        String source = "Build a marketing landing page with 4 sections.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Acceptance Criteria",
                        "No acceptance criteria provided in the request",
                        RequirementClassification.CONFIRMED,
                        "Acceptance criteria required",
                        "Not specified anywhere in client text."
                )),
                List.of(),
                List.of(new Requirement(
                        "REQ-2",
                        "Responsibilities",
                        "Hosting and content ownership",
                        RequirementClassification.MISSING,
                        "should be null",
                        "Client vs delivery ownership omitted."
                )),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.missingDecisions())
                .hasSize(2)
                .allSatisfy(req -> {
                    assertThat(req.classification()).isEqualTo(RequirementClassification.MISSING);
                    assertThat(req.evidence()).isNull();
                });
    }

    @Test
    void ensuresMissingItemsNeverBecomeConfirmedDeliverables() {
        String source = "Build an admin dashboard for uploading PDF invoices.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Features",
                        "Uploading PDF invoices",
                        RequirementClassification.CONFIRMED,
                        "uploading PDF invoices",
                        "Explicitly stated."
                )),
                List.of(),
                List.of(
                        new Requirement(
                                "REQ-3",
                                "Acceptance Criteria",
                                "Automated QA sign-off suite",
                                RequirementClassification.MISSING,
                                null,
                                "Absent from request."
                        )
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "PDF invoice upload tool", "uploading PDF invoices", true, false),
                        new Deliverable("DEL-2", "Automated QA sign-off suite", "REQ-3", true, false),
                        new Deliverable("DEL-3", "Automated QA sign-off suite", "uploading PDF invoices", true, false),
                        new Deliverable("DEL-4", "Hosting setup (TBD)", "admin dashboard", true, false),
                        new Deliverable("DEL-5", "Client-added custom workshop", "USER_ADDED", true, true)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.deliverables())
                .anySatisfy(d -> {
                    assertThat(d.id()).isEqualTo("DEL-1");
                    assertThat(d.confirmed()).isTrue();
                })
                .anySatisfy(d -> {
                    assertThat(d.description()).isEqualTo("Automated QA sign-off suite");
                    assertThat(d.confirmed()).isFalse();
                })
                .anySatisfy(d -> {
                    assertThat(d.id()).isEqualTo("DEL-4");
                    assertThat(d.confirmed()).isFalse();
                })
                .anySatisfy(d -> {
                    assertThat(d.id()).isEqualTo("DEL-5");
                    assertThat(d.confirmed()).isTrue();
                    assertThat(d.userAdded()).isTrue();
                });
        assertThat(response.deliverables())
                .filteredOn(d -> d.description().equals("Automated QA sign-off suite"))
                .hasSize(1)
                .allSatisfy(d -> assertThat(d.confirmed()).isFalse());
    }
}
