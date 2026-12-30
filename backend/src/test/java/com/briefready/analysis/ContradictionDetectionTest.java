package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Contradiction;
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

class ContradictionDetectionTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
            "Overview",
            List.of("Portal"),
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
    void detectsDeadlineConflictShowsBothStatementsNeverPicksWinnerAndGeneratesQuestion() {
        String source = "We need the client portal built in 2 weeks. Also, the final launch deadline is June 30.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Dates & Deadlines", "Launch in 2 weeks", RequirementClassification.CONFIRMED, "built in 2 weeks", "Early timeline mention."),
                        new Requirement("REQ-2", "Dates & Deadlines", "Launch June 30", RequirementClassification.CONFIRMED, "deadline is June 30", "Later timeline mention.")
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

        assertThat(response.contradictions()).hasSize(1);
        Contradiction contradiction = response.contradictions().get(0);
        assertThat(contradiction.conflictingStatements()).hasSize(2);
        assertThat(contradiction.conflictingStatements().get(0)).contains("2 weeks");
        assertThat(contradiction.conflictingStatements().get(1)).contains("June 30");

        // Never automatically chooses a winner: both conflicting deadlines become UNCLEAR
        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.unclearRequirements()).hasSize(2);
        assertThat(response.draftBrief().timeline()).startsWith("To be confirmed");
        assertThat(response.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);

        assertThat(response.clarificationQuestions())
                .isNotEmpty()
                .anySatisfy(q -> {
                    assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH);
                    assertThat(q.question()).contains("2 weeks").contains("June 30");
                });
    }

    @Test
    void detectsResponsibilityConflictShowsBothStatementsAndGeneratesQuestion() {
        String source = "Our IT team will manage production hosting. Your team must manage production hosting and servers.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Responsibilities", "Client IT manages hosting", RequirementClassification.CONFIRMED, "Our IT team will manage production hosting", "Stated in sentence 1.")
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

        assertThat(response.contradictions()).hasSize(1);
        assertThat(response.contradictions().get(0).conflictingStatements())
                .containsExactly(
                        "Our IT team will manage production hosting",
                        "Your team must manage production hosting and servers"
                );
        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.readinessAssessment().responsibilities()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(response.clarificationQuestions())
                .anySatisfy(q -> {
                    assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH);
                    assertThat(q.question())
                            .contains("Our IT team will manage production hosting")
                            .contains("Your team must manage production hosting and servers");
                });
    }

    @Test
    void detectsFeatureConstraintConflictShowsBothStatementsAndBlocksConfirmedDeliverable() {
        String source = "Keep it lightweight with no external integrations for now, though it must integrate with QuickBooks nightly.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Constraints", "No external integrations", RequirementClassification.CONFIRMED, "no external integrations for now", "Constraint clause."),
                        new Requirement("REQ-2", "Features", "QuickBooks nightly integration", RequirementClassification.CONFIRMED, "integrate with QuickBooks nightly", "Feature clause.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "QuickBooks nightly sync integration", "integrate with QuickBooks nightly", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.contradictions()).hasSize(1);
        assertThat(response.contradictions().get(0).conflictingStatements()).hasSize(2);
        assertThat(response.contradictions().get(0).conflictingStatements().get(0)).contains("no external integrations");
        assertThat(response.contradictions().get(0).conflictingStatements().get(1)).contains("QuickBooks");

        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.deliverables().get(0).confirmed()).isFalse();
        assertThat(response.clarificationQuestions())
                .anySatisfy(q -> assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH));
    }

    @Test
    void detectsScopeStatementConflictShowsBothStatementsAndGeneratesQuestion() {
        String source = "Keep it MVP only with basic pages. We also require a full enterprise multi-tenant ERP and native iOS apps.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "MVP only portal", RequirementClassification.CONFIRMED, "MVP only with basic pages", "Scope clause 1.")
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

        assertThat(response.contradictions()).hasSize(1);
        assertThat(response.contradictions().get(0).conflictingStatements())
                .containsExactly(
                        "Keep it MVP only with basic pages",
                        "We also require a full enterprise multi-tenant ERP and native iOS apps"
                );
        assertThat(response.confirmedRequirements()).isEmpty();
        assertThat(response.clarificationQuestions())
                .anySatisfy(q -> {
                    assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH);
                    assertThat(q.question())
                            .contains("Keep it MVP only with basic pages")
                            .contains("full enterprise multi-tenant ERP");
                });
    }
}
