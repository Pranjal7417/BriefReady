package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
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

class SplitAmbiguityClassificationTest {

    private static final DraftBrief PLACEHOLDER_BRIEF = new DraftBrief(
            "Draft Brief",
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
    void splitsModernModifierFromConfirmedWebsiteAndPreservesDurationWhileFlaggingStartDateAndDeadline() {
        String source = "Build a modern e-commerce website in 15 days.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement(
                                "REQ-1",
                                "Project Type",
                                "Modern e-commerce website",
                                RequirementClassification.CONFIRMED,
                                "modern e-commerce website",
                                "Client requested a modern e-commerce website."
                        ),
                        new Requirement(
                                "REQ-2",
                                "Dates & Deadlines",
                                "15-day duration",
                                RequirementClassification.CONFIRMED,
                                "15 days",
                                "Client specified a 15-day delivery duration."
                        )
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable(
                                "DEL-1",
                                "Modern e-commerce website",
                                "modern e-commerce website",
                                true,
                                false
                        )
                ),
                List.of(),
                PLACEHOLDER_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        // 1. Confirmed core website & 15-day duration are preserved
        assertThat(response.confirmedRequirements())
                .hasSize(2)
                .extracting(Requirement::id, Requirement::evidence)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("REQ-1", "e-commerce website"),
                        org.assertj.core.groups.Tuple.tuple("REQ-2", "15 days")
                );
        assertThat(response.confirmedRequirements().get(0).description()).isEqualTo("E-commerce website");

        // 2. Only "modern" is flagged as unclear (under Design Details, not blocking core scope)
        assertThat(response.unclearRequirements())
                .singleElement()
                .satisfies(unclear -> {
                    assertThat(unclear.category()).isEqualTo("Design Details");
                    assertThat(unclear.evidence()).isEqualTo("modern");
                    assertThat(unclear.classification()).isEqualTo(RequirementClassification.UNCLEAR);
                });

        // 3. Unresolved start date and calendar deadline are flagged while 15-day duration stays confirmed
        assertThat(response.missingDecisions())
                .anySatisfy(missing -> {
                    assertThat(missing.category()).isEqualTo("Dates & Deadlines");
                    assertThat(missing.description().toLowerCase()).contains("start date");
                });
        assertThat(response.draftBrief().timeline())
                .contains("15-day duration")
                .contains("To be confirmed");

        // 4. Core deliverable remains confirmed in both scope and checklist without vague modifier
        assertThat(response.deliverables())
                .singleElement()
                .satisfies(deliverable -> {
                    assertThat(deliverable.confirmed()).isTrue();
                    assertThat(deliverable.description()).isEqualTo("E-commerce website");
                    assertThat(deliverable.source()).isEqualTo("e-commerce website");
                });
        assertThat(response.draftBrief().inScope())
                .anyMatch(item -> item.toLowerCase().contains("e-commerce website")
                        && !item.toLowerCase().contains("modern"));

        // 5. Evidence integrity is preserved for both confirmed and unclear items
        assertThat(response.evidence())
                .extracting(EvidenceItem::quote)
                .contains("e-commerce website", "15 days", "modern");
        assertThat(response.evidence())
                .allSatisfy(ev -> {
                    assertThat(ev.startOffset()).isGreaterThanOrEqualTo(0);
                    assertThat(source.substring(ev.startOffset(), ev.endOffset())).isEqualTo(ev.quote());
                });

        // 6. Clarification questions target unresolved details ("modern", start date/deadline), not confirmed core website or 15-day duration
        List<String> questions = response.clarificationQuestions().stream()
                .map(ClarificationQuestion::question)
                .toList();
        assertThat(questions).anyMatch(q -> q.contains("\"modern\"") && q.toLowerCase().contains("visual"));
        assertThat(questions).anyMatch(q -> q.toLowerCase().contains("start date"));
        assertThat(questions).noneMatch(q -> q.toLowerCase().contains("e-commerce website"));
        assertThat(questions).noneMatch(q -> q.toLowerCase().contains("15 days"));
        assertThat(questions).noneMatch(q -> q.contains("for for"));

        // 7. Readiness consistency: core scope & deliverables READY, timeline NEEDS_CLARIFICATION
        assertThat(response.readinessAssessment().scope()).isEqualTo(ReadinessStatus.READY);
        assertThat(response.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(response.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(response.readinessAssessment().responsibilities()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(response.readinessAssessment().acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);
    }

    @Test
    void splitsConfirmedDurationFromExplicitUnresolvedStartDateWithoutTriggeringFakeContradiction() {
        String source = "Deliver the e-commerce website in 15 days, start date TBD.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement(
                                "REQ-1",
                                "Project Type",
                                "E-commerce website",
                                RequirementClassification.CONFIRMED,
                                "e-commerce website",
                                "Explicit deliverable."
                        ),
                        new Requirement(
                                "REQ-2",
                                "Dates & Deadlines",
                                "15-day duration with start date TBD",
                                RequirementClassification.CONFIRMED,
                                "15 days, start date TBD",
                                "Duration given, start date open."
                        )
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)
                ),
                List.of(),
                PLACEHOLDER_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));

        assertThat(response.confirmedRequirements())
                .extracting(Requirement::id, Requirement::evidence)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("REQ-1", "e-commerce website"),
                        org.assertj.core.groups.Tuple.tuple("REQ-2", "15 days")
                );

        assertThat(response.unclearRequirements())
                .singleElement()
                .satisfies(unclear -> {
                    assertThat(unclear.category()).isEqualTo("Dates & Deadlines");
                    assertThat(unclear.evidence()).containsIgnoringCase("start date");
                    assertThat(unclear.classification()).isEqualTo(RequirementClassification.UNCLEAR);
                });

        assertThat(response.contradictions()).isEmpty();
        assertThat(response.draftBrief().timeline())
                .contains("15-day duration")
                .contains("To be confirmed");
        assertThat(response.readinessAssessment().scope()).isEqualTo(ReadinessStatus.READY);
        assertThat(response.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(response.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
    }
}
