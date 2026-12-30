package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceValidationTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
            "Overview",
            List.of("Portal"),
            List.of(),
            "4 weeks",
            List.of(),
            List.of()
    );

    private static final ReadinessAssessment SAMPLE_READINESS = new ReadinessAssessment(
            ReadinessStatus.READY,
            ReadinessStatus.READY,
            ReadinessStatus.READY,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING
    );

    @Test
    void validatesValidQuoteRecordsOffsetsAndPreservesTraceability() {
        String source = "We need a client portal built in 4 weeks with role-based login and automated email reminders.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Features",
                        "Role-based login support",
                        RequirementClassification.CONFIRMED,
                        "role-based login",
                        "Explicitly stated."
                )),
                List.of(new Requirement(
                        "REQ-2",
                        "Features",
                        "Automated email reminders",
                        RequirementClassification.UNCLEAR,
                        "automated email reminders",
                        "Trigger schedule unspecified."
                )),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Role-based login module", "role-based login", true, false)),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements()).hasSize(1);
        assertThat(response.confirmedRequirements().get(0).evidence()).isEqualTo("role-based login");
        assertThat(response.unclearRequirements()).hasSize(1);
        assertThat(response.unclearRequirements().get(0).evidence()).isEqualTo("automated email reminders");

        assertThat(response.evidence()).hasSize(2);
        EvidenceItem ev1 = response.evidence().get(0);
        assertThat(ev1.verified()).isTrue();
        assertThat(ev1.quote()).isEqualTo("role-based login");
        assertThat(ev1.startOffset()).isEqualTo(source.indexOf("role-based login"));
        assertThat(ev1.endOffset()).isEqualTo(source.indexOf("role-based login") + "role-based login".length());
        assertThat(ev1.relatedRequirementIds()).containsExactly("REQ-1");

        EvidenceItem ev2 = response.evidence().get(1);
        assertThat(ev2.verified()).isTrue();
        assertThat(ev2.quote()).isEqualTo("automated email reminders");
        assertThat(ev2.startOffset()).isEqualTo(source.indexOf("automated email reminders"));
        assertThat(ev2.endOffset()).isEqualTo(source.indexOf("automated email reminders") + "automated email reminders".length());
        assertThat(ev2.relatedRequirementIds()).containsExactly("REQ-2");

        assertThat(response.deliverables().get(0).confirmed()).isTrue();
    }

    @Test
    void downgradesConfirmedRequirementWithMissingQuoteAndBlocksDeliverable() {
        String source = "Build an admin dashboard for uploading PDF invoices.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Constraints",
                        "GDPR compliance required",
                        RequirementClassification.CONFIRMED,
                        null,
                        "Assumed compliance constraint."
                )),
                List.of(new Requirement(
                        "REQ-2",
                        "Features",
                        "Export to Excel",
                        RequirementClassification.UNCLEAR,
                        "   ",
                        "Blank quote."
                )),
                List.of(),
                List.of(new EvidenceItem("EV-1", "", true, 0, 5, List.of("REQ-1"))),
                List.of(
                        new Deliverable("DEL-1", "GDPR compliance audit package", "REQ-1", true, false),
                        new Deliverable("DEL-2", "GDPR compliance package", "", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.unclearRequirements())
                .hasSize(2)
                .allSatisfy(req -> {
                    assertThat(req.classification()).isEqualTo(RequirementClassification.UNCLEAR);
                    assertThat(req.evidence()).isNull();
                });

        assertThat(response.evidence()).hasSize(1);
        assertThat(response.evidence().get(0).verified()).isFalse();
        assertThat(response.evidence().get(0).startOffset()).isNull();
        assertThat(response.evidence().get(0).endOffset()).isNull();

        assertThat(response.deliverables())
                .hasSize(2)
                .allSatisfy(del -> assertThat(del.confirmed()).isFalse());
    }

    @Test
    void rejectsAlteredQuotesAcrossRequirementsEvidenceAndDeliverables() {
        String source = "Build a client portal in 4 weeks supporting PDF invoice uploads.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Dates & Deadlines",
                        "Deliver in 2 weeks",
                        RequirementClassification.CONFIRMED,
                        "in 2 weeks",
                        "Altered timeline quote."
                )),
                List.of(new Requirement(
                        "REQ-2",
                        "Features",
                        "Support CSV and Excel invoice uploads",
                        RequirementClassification.UNCLEAR,
                        "CSV invoice uploads",
                        "Altered file format quote."
                )),
                List.of(),
                List.of(new EvidenceItem("EV-1", "in 2 weeks", true, 22, 32, List.of("REQ-1"))),
                List.of(
                        new Deliverable("DEL-1", "CSV invoice importer", "CSV invoice uploads", true, false),
                        new Deliverable("DEL-2", "Deliver in 2 weeks", "supporting PDF invoice uploads", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.unclearRequirements()).hasSize(2);
        assertThat(response.unclearRequirements().get(0).evidence()).isNull();
        assertThat(response.unclearRequirements().get(0).explanation()).contains("Downgraded");
        assertThat(response.unclearRequirements().get(1).evidence()).isNull();
        assertThat(response.unclearRequirements().get(1).explanation()).contains("Unverified evidence quote removed");

        assertThat(response.evidence()).hasSize(1);
        assertThat(response.evidence().get(0).verified()).isFalse();
        assertThat(response.evidence().get(0).startOffset()).isNull();
        assertThat(response.evidence().get(0).endOffset()).isNull();

        assertThat(response.deliverables().get(0).confirmed()).isFalse();
        assertThat(response.deliverables().get(0).source()).isNull();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
    }
}
