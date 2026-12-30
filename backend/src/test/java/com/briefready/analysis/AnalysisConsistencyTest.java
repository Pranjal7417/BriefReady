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

class AnalysisConsistencyTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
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
    void keepsExcludedFeaturesOnlyInOutOfScopeAndBlocksFromInScopeDeliverablesAndConstraints() {
        String source = "Build a B2B client portal with PDF invoice export. Do not include mobile apps or e-commerce checkout.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "B2B client portal", RequirementClassification.CONFIRMED, "B2B client portal", "Explicit project type."),
                        new Requirement("REQ-2", "Features", "PDF invoice export", RequirementClassification.CONFIRMED, "PDF invoice export", "Explicit positive feature."),
                        new Requirement("REQ-3", "Constraints", "Do not include mobile apps", RequirementClassification.CONFIRMED, "Do not include mobile apps", "Explicit exclusion."),
                        new Requirement("REQ-4", "Features", "Exclude e-commerce checkout", RequirementClassification.CONFIRMED, "e-commerce checkout", "Client excluded e-commerce checkout.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "PDF invoice export module", "PDF invoice export", true, false),
                        new Deliverable("DEL-2", "Mobile apps", "mobile apps", true, false),
                        new Deliverable("DEL-3", "Exclude e-commerce checkout", "e-commerce checkout", true, false)
                ),
                List.of(),
                new DraftBrief(
                        "B2B Client Portal",
                        "Summary",
                        List.of("Do not include mobile apps", "Exclude e-commerce checkout"),
                        List.of("Mobile apps"),
                        null,
                        List.of("Do not include mobile apps"),
                        List.of()
                ),
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.draftBrief().outOfScope())
                .contains("Mobile apps")
                .anyMatch(item -> item.toLowerCase().contains("e-commerce checkout"));

        assertThat(response.draftBrief().inScope())
                .contains("B2B client portal", "PDF invoice export")
                .noneMatch(item -> item.toLowerCase().contains("mobile"))
                .noneMatch(item -> item.toLowerCase().contains("e-commerce"));

        assertThat(response.draftBrief().constraints())
                .noneMatch(item -> item.toLowerCase().contains("mobile"))
                .noneMatch(item -> item.toLowerCase().contains("e-commerce"));

        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
        assertThat(response.deliverables().get(2).confirmed()).isFalse();
    }

    @Test
    void detectsVagueTermsSuchAsModernAndAsapAndMarksUnclear() {
        String source = "We need a modern, sleek visual look with clean UI launched ASAP, supporting CSV export.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Features", "Modern, sleek visual style", RequirementClassification.CONFIRMED, "modern, sleek", "Requested UI style."),
                        new Requirement("REQ-2", "Features", "Clean UI design", RequirementClassification.CONFIRMED, "clean UI", "Requested look and feel."),
                        new Requirement("REQ-3", "Dates & Deadlines", "Launch ASAP", RequirementClassification.CONFIRMED, "launched ASAP", "Requested launch target."),
                        new Requirement("REQ-4", "Features", "CSV export", RequirementClassification.CONFIRMED, "CSV export", "Explicit export format.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "CSV export module", "CSV export", true, false),
                        new Deliverable("DEL-2", "Modern UI styling", "modern, sleek", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-4");

        assertThat(response.unclearRequirements())
                .extracting(Requirement::id)
                .containsExactlyInAnyOrder("REQ-1", "REQ-2", "REQ-3");

        assertThat(response.draftBrief().timeline()).startsWith("To be confirmed");
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
    }

    @Test
    void identifiesMissingDecisionsWithoutInventingRequirementsAndGeneratesQuestionsForEveryReadinessGap() {
        String source = "Build a customer invoice portal with role-based login.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Customer invoice portal", RequirementClassification.CONFIRMED, "customer invoice portal", "Explicitly requested."),
                        new Requirement("REQ-2", "Features", "Role-based login", RequirementClassification.CONFIRMED, "role-based login", "Explicitly requested."),
                        // Absent decision placed incorrectly under CONFIRMED without evidence -> reclassified to MISSING
                        new Requirement("REQ-3", "Acceptance Criteria", "Sign-off rules not defined in request", RequirementClassification.CONFIRMED, null, "Not stated in request."),
                        // Hallucinated positive requirement with no source evidence -> never stays CONFIRMED or confirmed deliverable
                        new Requirement("REQ-4", "Features", "AI fraud scoring engine", RequirementClassification.CONFIRMED, "AI fraud scoring", "Not in client text.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-5", "Responsibilities", "Hosting ownership unassigned", RequirementClassification.MISSING, "fabricated quote", "Not mentioned.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Customer invoice portal", "customer invoice portal", true, false),
                        new Deliverable("DEL-2", "AI fraud scoring engine", "AI fraud scoring", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        // Confirmed requirements remain strictly grounded; ungrounded REQ-4 never stays confirmed
        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id)
                .containsExactly("REQ-1", "REQ-2");
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.deliverables().get(1).confirmed()).isFalse();
        assertThat(response.draftBrief().inScope())
                .contains("Customer invoice portal", "Role-based login")
                .doesNotContain("AI fraud scoring engine");

        // Missing decisions identified with null evidence
        assertThat(response.missingDecisions())
                .extracting(Requirement::id)
                .containsExactlyInAnyOrder("REQ-3", "REQ-5");
        assertThat(response.missingDecisions())
                .allSatisfy(req -> assertThat(req.evidence()).isNull());

        // Readiness gaps (Timeline=MISSING, Constraints=MISSING, AcceptanceCriteria=MISSING, Deliverables=NEEDS_CLARIFICATION, Responsibilities=MISSING)
        // must all generate clarification questions even when missingDecisions only listed REQ-3 and REQ-5
        ReadinessAssessment readiness = response.readinessAssessment();
        assertThat(readiness.timeline()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(readiness.constraints()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(readiness.acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(readiness.responsibilities()).isEqualTo(ReadinessStatus.MISSING);

        assertThat(response.clarificationQuestions())
                .extracting(q -> q.question().toLowerCase())
                .anyMatch(q -> q.contains("launch date") || q.contains("milestone") || q.contains("timeline"))
                .anyMatch(q -> q.contains("budget") || q.contains("limits"))
                .anyMatch(q -> q.contains("sign-off rules"))
                .anyMatch(q -> q.contains("hosting ownership"));
        assertThat(response.clarificationQuestions().get(0).priority()).isEqualTo(QuestionPriority.HIGH);
    }
}
