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

class EvidenceIntegrityImprovementTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
            "Overview",
            List.of("Portal"),
            List.of(),
            null,
            List.of(),
            List.of()
    );

    private static final ReadinessAssessment SAMPLE_READINESS = new ReadinessAssessment(
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING,
            ReadinessStatus.MISSING
    );

    @Test
    void rejectsNegatedPositiveClaimsAndBlocksNegatedDeliverables() {
        String source = "Build a client web portal with PDF uploads. Do not include mobile apps or SSO login.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Features", "PDF uploads", RequirementClassification.CONFIRMED, "PDF uploads", "Explicitly requested."),
                        new Requirement("REQ-2", "Features", "Mobile apps support", RequirementClassification.CONFIRMED, "mobile apps", "Mentioned in request."),
                        new Requirement("REQ-3", "Features", "SSO login integration", RequirementClassification.CONFIRMED, "SSO login", "Mentioned in request."),
                        new Requirement("REQ-4", "Constraints", "Do not include mobile apps", RequirementClassification.CONFIRMED, "Do not include mobile apps", "Explicit exclusion constraint.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "PDF uploads module", "PDF uploads", true, false),
                        new Deliverable("DEL-2", "Mobile apps deliverable", "mobile apps", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-1", "REQ-4");

        assertThat(response.unclearRequirements())
                .extracting(Requirement::id)
                .containsExactlyInAnyOrder("REQ-2", "REQ-3");
        assertThat(response.unclearRequirements())
                .allSatisfy(req -> {
                    assertThat(req.evidence()).isNull();
                    assertThat(req.explanation()).contains("negates");
                });

        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
        assertThat(response.deliverables().get(1).source()).isNull();
    }

    @Test
    void rejectsPartialWordMatchesAndTooShortQuotesAndProducesOrderedHighlightOffsets() {
        String source = "Create a company blog portal with role-based login.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Features", "User login", RequirementClassification.CONFIRMED, "log", "Partial word inside blog."),
                        new Requirement("REQ-2", "Features", "Role-based login", RequirementClassification.CONFIRMED, "role-based login", "Exact phrase."),
                        new Requirement("REQ-3", "Project Type", "Company blog portal", RequirementClassification.CONFIRMED, "company blog portal", "Exact phrase.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-4", "Deliverables", "Unrequested QA sign-off report", RequirementClassification.MISSING, null, "Not mentioned.")
                ),
                List.of(
                        new EvidenceItem("EV-MISSING", "role-based login", true, 0, 5, List.of("REQ-4"))
                ),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                SAMPLE_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-2", "REQ-3");
        assertThat(response.unclearRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-1");

        // Verified highlight spans preserve exact offsets and exclude MISSING IDs from links
        assertThat(response.evidence()).hasSize(2);
        assertThat(response.evidence().get(0).quote()).isEqualTo("role-based login");
        assertThat(response.evidence().get(0).startOffset()).isEqualTo(source.indexOf("role-based login"));
        assertThat(response.evidence().get(0).endOffset())
                .isEqualTo(source.indexOf("role-based login") + "role-based login".length());
        assertThat(response.evidence().get(0).relatedRequirementIds()).containsExactly("REQ-2");
        assertThat(response.evidence().get(0).relatedRequirementIds()).doesNotContain("REQ-4");

        assertThat(response.evidence().get(1).quote()).isEqualTo("company blog portal");
        assertThat(response.evidence().get(1).startOffset()).isEqualTo(source.indexOf("company blog portal"));
        assertThat(response.evidence().get(1).endOffset())
                .isEqualTo(source.indexOf("company blog portal") + "company blog portal".length());

        // MISSING decision of category Deliverables must never enter the checklist
        assertThat(response.deliverables()).isEmpty();
    }
}
