package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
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

class ClarificationAndReadinessTest {

    private static final DraftBrief SAMPLE_BRIEF = new DraftBrief(
            "Sample Brief",
            "Overview",
            List.of("Portal"),
            List.of(),
            "June 15",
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
    void prioritizesScopeBlockersDeadlinesAndCriticalDeliverablesAboveMediumAndLowPreferences() {
        String source = "We need an analytics web portal. Launch in 2 weeks. Final deadline is June 30. "
                + "Include automated email reminders, brand visual design details, custom branding copy, "
                + "and an optional dark mode preference if possible.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(new Requirement(
                        "REQ-1",
                        "Project Type",
                        "Analytics web portal",
                        RequirementClassification.CONFIRMED,
                        "analytics web portal",
                        "Explicit project type."
                )),
                List.of(
                        new Requirement(
                                "REQ-2",
                                "Features",
                                "Optional dark mode preference if possible",
                                RequirementClassification.UNCLEAR,
                                "optional dark mode preference if possible",
                                "Non-blocking UI preference."
                        ),
                        new Requirement(
                                "REQ-3",
                                "Content Requirements",
                                "Custom branding copy",
                                RequirementClassification.UNCLEAR,
                                "custom branding copy",
                                "Source of brand copy not stated."
                        ),
                        new Requirement(
                                "REQ-4",
                                "Features",
                                "Brand visual design details",
                                RequirementClassification.UNCLEAR,
                                "brand visual design details",
                                "Design guidelines unspecified."
                        ),
                        new Requirement(
                                "REQ-5",
                                "Features",
                                "Automated email reminders",
                                RequirementClassification.UNCLEAR,
                                "automated email reminders",
                                "Reminder trigger rules are a core scope blocker."
                        )
                ),
                List.of(
                        new Requirement(
                                "REQ-6",
                                "Responsibilities",
                                "Production hosting ownership",
                                RequirementClassification.MISSING,
                                null,
                                "Owner not assigned."
                        ),
                        new Requirement(
                                "REQ-7",
                                "Deliverables",
                                "API specification package deliverable",
                                RequirementClassification.MISSING,
                                null,
                                "Critical deliverable missing from request."
                        )
                ),
                List.of(),
                List.of(),
                List.of(
                        new ClarificationQuestion(
                                "Q-HALLUCINATED",
                                "Which Kubernetes cluster region will you deploy to?",
                                QuestionPriority.HIGH,
                                "Unrelated infrastructure question."
                        )
                ),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));
        List<ClarificationQuestion> questions = response.clarificationQuestions();

        // 7 item-grounded questions + 2 readiness-gap questions (Acceptance Criteria [HIGH], Constraints [MEDIUM])
        assertThat(questions).hasSize(9);
        assertThat(questions).noneMatch(q -> q.question().contains("Kubernetes"));

        // HIGH: deadline conflict, scope blocker (automated email reminders), missing critical deliverable, missing sign-off gap
        assertThat(questions.subList(0, 4))
                .allSatisfy(q -> assertThat(q.priority()).isEqualTo(QuestionPriority.HIGH));
        assertThat(questions.get(0).question()).contains("2 weeks").contains("June 30");
        assertThat(questions.get(1).question()).contains("automated email reminders");
        assertThat(questions.get(2).question()).contains("API specification package");
        assertThat(questions.get(3).question().toLowerCase()).contains("sign-off");

        // MEDIUM: content, design details, responsibilities, and missing budget/technical limits gap
        assertThat(questions.subList(4, 8))
                .allSatisfy(q -> assertThat(q.priority()).isEqualTo(QuestionPriority.MEDIUM));
        assertThat(questions.subList(4, 8))
                .extracting(ClarificationQuestion::question)
                .anyMatch(q -> q.contains("custom branding copy"))
                .anyMatch(q -> q.contains("brand visual design details"))
                .anyMatch(q -> q.contains("production hosting ownership"))
                .anyMatch(q -> q.toLowerCase().contains("budget"));

        // LOW: non-blocking preference
        assertThat(questions.get(8).priority()).isEqualTo(QuestionPriority.LOW);
        assertThat(questions.get(8).question()).contains("dark mode preference");
    }

    @Test
    void computesDeterministicReadinessAndVisibleReasonForEveryStatus() {
        String source = "Build a client portal with role-based login, launched June 15, owned by our IT team, hosted on AWS only, and signed off after UAT passes.";
        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Client portal", RequirementClassification.CONFIRMED, "client portal", "Confirmed."),
                        new Requirement("REQ-2", "Dates & Deadlines", "Launch June 15", RequirementClassification.CONFIRMED, "launched June 15", "Confirmed."),
                        new Requirement("REQ-3", "Responsibilities", "Client IT team owns deployment", RequirementClassification.CONFIRMED, "owned by our IT team", "Confirmed."),
                        new Requirement("REQ-4", "Constraints", "Hosted on AWS only", RequirementClassification.CONFIRMED, "hosted on AWS only", "Confirmed.")
                ),
                List.of(
                        new Requirement("REQ-5", "Features", "Role-based login permissions", RequirementClassification.UNCLEAR, "role-based login", "Specific roles unspecified.")
                ),
                List.of(
                        new Requirement("REQ-6", "Acceptance Criteria", "Formal defect threshold for UAT", RequirementClassification.MISSING, null, "Not specified.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Client portal web app", "client portal", true, false)
                ),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));
        ReadinessAssessment readiness = response.readinessAssessment();

        assertThat(readiness.scope()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(readiness.deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.timeline()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.responsibilities()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.constraints()).isEqualTo(ReadinessStatus.READY);
        assertThat(readiness.acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);

        assertThat(readiness.reasons()).containsOnlyKeys(
                "scope", "deliverables", "timeline", "responsibilities", "constraints", "acceptanceCriteria"
        );
        assertThat(readiness.reasonFor("scope")).contains("needs clarification").contains("1 unclear");
        assertThat(readiness.reasonFor("deliverables")).contains("ready").contains("1 evidence-confirmed");
        assertThat(readiness.reasonFor("timeline")).contains("ready");
        assertThat(readiness.reasonFor("responsibilities")).contains("ready");
        assertThat(readiness.reasonFor("constraints")).contains("ready");
        assertThat(readiness.reasonFor("acceptanceCriteria")).contains("missing").contains("omitted");
    }

    @Test
    void marksAllDimensionsReadyWithReasonsWhenFullyConfirmedAndMissingWithReasonsWhenAbsent() {
        String completeSource = "Build an internal analytics portal deliverable with CSV export, due July 1, client owns data prep, max budget $10k, signed off when 100% tests pass.";
        AiProvider readyProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Analytics portal", RequirementClassification.CONFIRMED, "analytics portal", "Confirmed."),
                        new Requirement("REQ-2", "Deliverables", "Analytics portal with CSV export", RequirementClassification.CONFIRMED, "analytics portal deliverable", "Confirmed."),
                        new Requirement("REQ-3", "Dates & Deadlines", "Due July 1", RequirementClassification.CONFIRMED, "due July 1", "Confirmed."),
                        new Requirement("REQ-4", "Responsibilities", "Client owns data prep", RequirementClassification.CONFIRMED, "client owns data prep", "Confirmed."),
                        new Requirement("REQ-5", "Constraints", "Max budget $10k", RequirementClassification.CONFIRMED, "max budget $10k", "Confirmed."),
                        new Requirement("REQ-6", "Acceptance Criteria", "100% tests pass", RequirementClassification.CONFIRMED, "100% tests pass", "Confirmed.")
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

        BriefAnalysisResponse readyResponse = new BriefAnalysisService(readyProvider)
                .analyze(new AnalyzeRequest(completeSource));

        assertThat(readyResponse.clarificationQuestions()).isEmpty();
        assertThat(readyResponse.readinessAssessment().scope()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().responsibilities()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().constraints()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().acceptanceCriteria()).isEqualTo(ReadinessStatus.READY);
        assertThat(readyResponse.readinessAssessment().reasons().values())
                .hasSize(6)
                .allSatisfy(reason -> assertThat(reason).isNotBlank().contains("ready"));

        AiProvider emptyProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                SAMPLE_BRIEF,
                List.of(),
                PLACEHOLDER_READINESS
        );

        BriefAnalysisResponse missingResponse = new BriefAnalysisService(emptyProvider)
                .analyze(new AnalyzeRequest("We want to discuss a potential software idea next week."));

        assertThat(missingResponse.readinessAssessment().scope()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().deliverables()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().responsibilities()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().constraints()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);
        assertThat(missingResponse.readinessAssessment().reasons().values())
                .hasSize(6)
                .allSatisfy(reason -> assertThat(reason).isNotBlank().contains("missing"));
    }

    @Test
    void generatesConciseClientReadyQuestionsWithoutTechnicalLabelsAndPreservesEvidencePriorityAndDeduplication() {
        String source = "We need a modern dashboard launched next month if possible with automated alerts.";

        List<Requirement> unclear = List.of(
                new Requirement("REQ-1", "Features", "Define automated alerts triggers and channels", RequirementClassification.UNCLEAR, "automated alerts", "Triggers unspecified."),
                // Duplicate unclear item -> must be deduplicated
                new Requirement("REQ-1B", "Features", "Define automated alerts triggers and channels", RequirementClassification.UNCLEAR, "automated alerts", "Duplicate."),
                // Overlapping quote == topic -> must not repeat quote twice
                new Requirement("REQ-2", "Dates & Deadlines", "launched next month if possible", RequirementClassification.UNCLEAR, "launched next month if possible", "Conditional timeline."),
                // Ungrounded unclear item -> no awkward "For Operational Details," prefix and no fabricated evidence in reason
                new Requirement("REQ-3", "Operational Details", "Specify user role permissions", RequirementClassification.UNCLEAR, null, "Exact roles open.")
        );

        List<Requirement> missing = List.of(
                new Requirement("REQ-4", "Responsibilities", "Production hosting ownership unassigned", RequirementClassification.MISSING, null, "Owner not mentioned."),
                new Requirement("REQ-5", "Acceptance Criteria", "Launch sign-off criteria not defined", RequirementClassification.MISSING, null, "Not stated.")
        );

        List<ClarificationQuestion> questions = ClarificationQuestionGenerator.generate(
                source,
                unclear,
                missing,
                List.of(),
                null
        );

        // Deduplicated: 3 unique unclear + 2 unique missing = 5 questions
        assertThat(questions).hasSize(5);

        // Priority ordering preserved (HIGH -> MEDIUM)
        assertThat(questions.get(0).priority()).isEqualTo(QuestionPriority.HIGH);
        assertThat(questions.get(1).priority()).isEqualTo(QuestionPriority.HIGH);
        assertThat(questions.get(2).priority()).isEqualTo(QuestionPriority.HIGH);
        assertThat(questions.get(3).priority()).isEqualTo(QuestionPriority.MEDIUM);
        assertThat(questions.get(4).priority()).isEqualTo(QuestionPriority.MEDIUM);

        // Natural client-ready wording: zero technical category labels or robotic templates
        assertThat(questions)
                .extracting(ClarificationQuestion::question)
                .allSatisfy(q -> {
                    assertThat(q).endsWith("?");
                    assertThat(q).doesNotContain("(Features)");
                    assertThat(q).doesNotContain("(Dates & Deadlines)");
                    assertThat(q).doesNotContain("Operational Details");
                    assertThat(q).doesNotContain("What decision is required for missing");
                    assertThat(q).doesNotContain("can you clarify define ");
                    assertThat(q).doesNotContain("unassigned");
                    assertThat(q).doesNotContain("not defined");
                });

        // Evidence quote preserved in grounded unclear questions and reasons without duplicating quote
        assertThat(questions.get(0).question()).contains("automated alerts").contains("triggers and channels");
        assertThat(questions.get(0).reason()).contains("automated alerts");
        assertThat(questions.get(1).question()).contains("launched next month if possible").contains("target date");
        assertThat(questions.get(2).question()).isEqualTo("What specific conditions are needed for launch sign-off criteria before final approval?");
        assertThat(questions.get(3).question()).isEqualTo("Could you clarify user role permissions?");
        assertThat(questions.get(4).question()).isEqualTo("Who will be responsible for production hosting ownership?");
    }
}
