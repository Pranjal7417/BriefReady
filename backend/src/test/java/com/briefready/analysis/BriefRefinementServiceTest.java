package com.briefready.analysis;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.DecisionProvenance;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BriefRefinementServiceTest {

    private final BriefRefinementService refinementService =
            new BriefRefinementService(new QuestionnaireAnswerValidator());

    @Test
    void refinesRequirementsScopeDeliverablesTimelineAndResponsibilitiesWhilePreservingOriginalsAndSkippedItems() {
        String source = "Build a modern e-commerce website in 15 days.";

        BriefAnalysisResponse currentAnalysis = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed verbatim."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Client wrote modern without specifics.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Dates & Deadlines", "Start date and launch calendar deadline", RequirementClassification.MISSING, null, "Start date omitted."),
                        new Requirement("REQ-M2", "Responsibilities", "Hosting and operations ownership", RequirementClassification.MISSING, null, "Owner omitted."),
                        new Requirement("REQ-M3", "Acceptance Criteria", "Launch sign-off criteria", RequirementClassification.MISSING, null, "Sign-off omitted.")
                ),
                List.of(
                        new EvidenceItem("EV-1", "e-commerce website", true, 15, 33, List.of("REQ-1")),
                        new EvidenceItem("EV-2", "15 days", true, 37, 44, List.of("REQ-2")),
                        new EvidenceItem("EV-3", "modern", true, 8, 14, List.of("REQ-1-MOD"))
                ),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)
                ),
                List.of(),
                new DraftBrief(
                        "E-commerce Website",
                        "Draft brief.",
                        List.of("E-commerce website"),
                        List.of(),
                        "15-day duration (To be confirmed: Start date and launch calendar deadline)",
                        List.of("To be confirmed"),
                        List.of("To be confirmed: Launch sign-off criteria")
                ),
                List.of(),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.NEEDS_CLARIFICATION,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING
                )
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "What exact start date should the build begin on?", "Kickoff date needed.",
                                QuestionPriority.HIGH, "timeline", QuestionInputType.DATE, List.of(), List.of("REQ-M1"),
                                true, true, false, "YYYY-MM-DD", null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2", "Which payment methods should checkout support?", "Checkout gateway selection.",
                                QuestionPriority.HIGH, "deliverables", QuestionInputType.MULTIPLE_CHOICE,
                                List.of(new QuestionOption("OPT-CARDS", "Credit card checkout (Stripe)", "Card gateway")),
                                List.of("CTX-PAYMENT-METHODS"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-3", "Who owns hosting and operations?", "Ownership clarity.",
                                QuestionPriority.MEDIUM, "responsibilities", QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-CLIENT", "Your team manages hosting", "Client-managed infra")),
                                List.of("REQ-M2"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-4", "Which visual style fits \"modern\"?", "Style clarity.",
                                QuestionPriority.MEDIUM, "design", QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-MIN", "Minimal bright UI", null)),
                                List.of("REQ-1-MOD"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-5", "What launch approval checks apply?", "Acceptance criteria.",
                                QuestionPriority.HIGH, "acceptanceCriteria", QuestionInputType.TEXT, List.of(), List.of("REQ-M3"),
                                true, true, true, null, null
                        )
                )
        );

        QuestionnaireSubmission submission = new QuestionnaireSubmission(
                "QNR-1",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.DATE, AnswerStatus.ANSWERED,
                                List.of(), null, null, LocalDate.of(2027, 2, 1), null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        new QuestionnaireAnswer(
                                "Q-2", QuestionInputType.MULTIPLE_CHOICE, AnswerStatus.ANSWERED,
                                List.of("OPT-CARDS"), null, null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        new QuestionnaireAnswer(
                                "Q-3", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                List.of("OPT-CLIENT"), null, null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        new QuestionnaireAnswer(
                                "Q-4", QuestionInputType.SINGLE_CHOICE, AnswerStatus.SKIPPED,
                                List.of(), null, null, null, null, "Client will send moodboard later",
                                DecisionRespondentRole.CLIENT, false
                        ),
                        new QuestionnaireAnswer(
                                "Q-5", QuestionInputType.TEXT, AnswerStatus.ANSWERED,
                                List.of(), "Live staging walkthrough sign-off", null, null, null, "Developer proposal",
                                DecisionRespondentRole.DEVELOPER, false
                        )
                )
        );

        RefineBriefResponse result = refinementService.refine(new RefineBriefRequest(currentAnalysis, questionnaire, submission));
        BriefAnalysisResponse refined = result.refinedBriefAnalysis();

        // 1. Original request & original verified evidence preserved verbatim
        assertThat(refined.originalRequest()).isEqualTo(source);
        assertThat(refined.evidence())
                .filteredOn(EvidenceItem::verified)
                .extracting(EvidenceItem::quote)
                .containsExactlyInAnyOrder("e-commerce website", "15 days", "modern");

        // 2. Original confirmed requirements preserved + client-approved updates added to scope, timeline, deliverables, responsibilities
        assertThat(refined.confirmedRequirements())
                .extracting(Requirement::id)
                .contains("REQ-1", "REQ-2", "REQ-M1", "REQ-M2");

        assertThat(refined.deliverables())
                .filteredOn(Deliverable::confirmed)
                .extracting(Deliverable::description)
                .anyMatch(d -> d.equals("E-commerce website"))
                .anyMatch(d -> d.contains("Credit card checkout (Stripe)"));

        assertThat(refined.draftBrief().inScope())
                .anyMatch(s -> s.contains("E-commerce website"))
                .anyMatch(s -> s.contains("Credit card checkout (Stripe)"));

        assertThat(refined.draftBrief().timeline())
                .contains("15-day duration")
                .contains("2027-02-01")
                .doesNotContain("To be confirmed");

        assertThat(refined.draftBrief().responsibilities())
                .anyMatch(item -> item.contains("Your team manages hosting"));
        assertThat(refined.draftBrief().overview())
                .doesNotContain("Your team manages hosting");

        // 3. Skipped decision Q-4 stays unresolved in unclearRequirements & clarificationQuestions
        assertThat(result.keptUnresolvedQuestionIds()).contains("Q-4", "Q-5");
        assertThat(result.resolvedQuestionIds()).containsExactlyInAnyOrder("Q-1", "Q-2", "Q-3");
        assertThat(refined.unclearRequirements())
                .anySatisfy(u -> assertThat(u.id()).isEqualTo("REQ-1-MOD"));

        // 4. Developer-provided Q-5 is NEVER treated as client approval: stays pending sign-off
        assertThat(result.validationSummary().userProvidedDecisions())
                .singleElement()
                .satisfies(d -> assertThat(d.provenance()).isEqualTo(DecisionProvenance.USER_PROVIDED));
        assertThat(result.validationSummary().clientApprovedDecisions())
                .extracting(d -> d.questionId())
                .doesNotContain("Q-5");
        assertThat(refined.readinessAssessment().timeline()).isEqualTo(ReadinessStatus.READY);
        assertThat(refined.readinessAssessment().responsibilities()).isEqualTo(ReadinessStatus.READY);
        assertThat(refined.readinessAssessment().acceptanceCriteria()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);

        // 5. Transparent readiness score recalculation reflects resolved timeline & responsibilities
        assertThat(result.readinessScoreBefore().readyCount()).isEqualTo(2);
        assertThat(result.readinessScoreBefore().needsClarificationCount()).isEqualTo(1);
        assertThat(result.readinessScoreBefore().missingCount()).isEqualTo(3);
        assertThat(result.readinessScoreBefore().scorePercent()).isEqualTo(42);
        assertThat(result.readinessScoreAfter().readyCount()).isEqualTo(4);
        assertThat(result.readinessScoreAfter().needsClarificationCount()).isEqualTo(1);
        assertThat(result.readinessScoreAfter().missingCount()).isEqualTo(1);
        assertThat(result.readinessScoreAfter().scorePercent()).isEqualTo(75);
        assertThat(result.readinessScoreAfter().scoringFormula())
                .contains("readyCount")
                .contains("needsClarificationCount");
        assertThat(refined.clarificationQuestions())
                .noneMatch(q -> q.question().toLowerCase().contains("start date"))
                .noneMatch(q -> q.question().toLowerCase().contains("who will be responsible")
                        || q.question().toLowerCase().contains("hosting ownership"));
    }

    @Test
    void detectsConflictsIntroducedByNewAnswersAgainstOriginalConstraintsAndOwnership() {
        String source = "Build an e-commerce web app. Do not include mobile apps. Client team will manage hosting. Launch by June 15.";

        BriefAnalysisResponse current = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce web app", RequirementClassification.CONFIRMED, "e-commerce web app", "Confirmed."),
                        new Requirement("REQ-2", "Constraints", "Do not include mobile apps", RequirementClassification.CONFIRMED, "Do not include mobile apps", "Exclusion."),
                        new Requirement("REQ-3", "Responsibilities", "Client team will manage hosting", RequirementClassification.CONFIRMED, "Client team will manage hosting", "Ownership."),
                        new Requirement("REQ-4", "Dates & Deadlines", "Launch by June 15", RequirementClassification.CONFIRMED, "Launch by June 15", "Deadline.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-M1", "Features", "Channel expansion", RequirementClassification.MISSING, null, "Pending."),
                        new Requirement("REQ-M2", "Responsibilities", "Hosting confirmation", RequirementClassification.MISSING, null, "Pending."),
                        new Requirement("REQ-M3", "Dates & Deadlines", "Deadline confirmation", RequirementClassification.MISSING, null, "Pending.")
                ),
                List.of(),
                List.of(),
                List.of(),
                new DraftBrief("Store", "Overview", List.of("E-commerce web app"), List.of("Mobile apps"), "Launch by June 15", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-CONFLICT",
                "Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Which channels should we include?", "Clarify channel scope.", QuestionPriority.HIGH, "scope",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-M1"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2", "Who will own hosting?", "Clarify hosting.", QuestionPriority.MEDIUM, "responsibilities",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-VENDOR", "Build team handles hosting setup", null)),
                                List.of("REQ-M2"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-3", "Confirm launch deadline date.", "Clarify deadline.", QuestionPriority.HIGH, "timeline",
                                QuestionInputType.DATE, List.of(), List.of("REQ-M3"), true, true, false, "YYYY-MM-DD", null
                        )
                )
        );

        QuestionnaireSubmission conflictingAnswers = new QuestionnaireSubmission(
                "QNR-CONFLICT",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.TEXT, AnswerStatus.ANSWERED,
                                List.of(), "Include native iOS mobile app", null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        new QuestionnaireAnswer(
                                "Q-2", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                List.of("OPT-VENDOR"), null, null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        new QuestionnaireAnswer(
                                "Q-3", QuestionInputType.DATE, AnswerStatus.ANSWERED,
                                List.of(), null, null, LocalDate.of(2027, 10, 1), null, null,
                                DecisionRespondentRole.CLIENT, true
                        )
                )
        );

        RefineBriefResponse result = refinementService.refine(new RefineBriefRequest(current, questionnaire, conflictingAnswers));
        List<Contradiction> contradictions = result.refinedBriefAnalysis().contradictions();

        assertThat(contradictions).hasSizeGreaterThanOrEqualTo(3);
        assertThat(contradictions)
                .anyMatch(c -> c.description().toLowerCase().contains("mobile")
                        || c.conflictingStatements().stream().anyMatch(s -> s.toLowerCase().contains("mobile")))
                .anyMatch(c -> c.description().toLowerCase().contains("hosting")
                        || c.description().toLowerCase().contains("responsibility"))
                .anyMatch(c -> c.description().toLowerCase().contains("deadline"));

        // Conflicted items must surface HIGH clarification questions and MUST NOT be treated as genuinely resolved
        assertThat(result.resolvedQuestionIds()).isEmpty();
        assertThat(result.keptUnresolvedQuestionIds()).containsExactlyInAnyOrder("Q-1", "Q-2", "Q-3");
        assertThat(result.readinessAfter().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(result.readinessAfter().responsibilities()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(result.refinedBriefAnalysis().clarificationQuestions())
                .anyMatch(q -> q.priority() == QuestionPriority.HIGH && q.question().contains("June 15"));
    }

    @Test
    void resolvesExistingContradictionWhenClientApprovesSingleWinningOption() {
        String source = "Build a portal. Launch by June 15, though legal review pushes launch to October 1.";
        BriefAnalysisResponse current = new BriefAnalysisResponse(
                source,
                List.of(new Requirement("REQ-1", "Project Type", "Portal", RequirementClassification.CONFIRMED, "portal", "Confirmed.")),
                List.of(new Requirement("REQ-2", "Dates & Deadlines", "Conflicting launch dates", RequirementClassification.UNCLEAR, "June 15", "Conflict.")),
                List.of(),
                List.of(new EvidenceItem("EV-1", "portal", true, 8, 14, List.of("REQ-1"))),
                List.of(new Deliverable("DEL-1", "Portal", "portal", true, false)),
                List.of(),
                new DraftBrief("Portal", "Overview", List.of("Portal"), List.of(), "To be confirmed", List.of(), List.of()),
                List.of(new Contradiction("CON-1", "Conflicting launch dates.", List.of("Launch by June 15", "pushes launch to October 1"), "Blocks schedule.")),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-RES",
                "Resolve Conflict",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Which launch date should we follow?", "Resolve date conflict.",
                                QuestionPriority.HIGH, "timeline", QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-JUN", "June 15", null),
                                        new QuestionOption("OPT-OCT", "October 1 launch after legal review", null)
                                ),
                                List.of("CON-1", "REQ-2"), true, true, false, null, null
                        )
                )
        );

        QuestionnaireSubmission resolved = new QuestionnaireSubmission(
                "QNR-RES",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                List.of("OPT-OCT"), null, null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        )
                )
        );

        RefineBriefResponse result = refinementService.refine(new RefineBriefRequest(current, questionnaire, resolved));

        assertThat(result.refinedBriefAnalysis().contradictions()).isEmpty();
        assertThat(result.resolvedQuestionIds()).containsExactly("Q-1");
        assertThat(result.readinessAfter().timeline()).isEqualTo(ReadinessStatus.READY);
    }

    @Test
    void removesOnlyGenuinelyResolvedQuestionsWhilePreservingRemainingConflictsAndTransparentScores() {
        String source = "Build a portal. Launch by June 15, though launching by October 1 is required after legal review. "
                + "Client will handle hosting. Vendor will handle hosting.";

        BriefAnalysisResponse current = new BriefAnalysisResponse(
                source,
                List.of(new Requirement("REQ-1", "Project Type", "Portal", RequirementClassification.CONFIRMED, "portal", "Confirmed.")),
                List.of(
                        new Requirement("REQ-2", "Dates & Deadlines", "Conflicting launch dates", RequirementClassification.UNCLEAR, "Launch by June 15", "Conflict."),
                        new Requirement("REQ-3", "Responsibilities", "Conflicting hosting ownership", RequirementClassification.UNCLEAR, "Client will handle hosting", "Conflict.")
                ),
                List.of(),
                List.of(new EvidenceItem("EV-1", "portal", true, 8, 14, List.of("REQ-1"))),
                List.of(new Deliverable("DEL-1", "Portal", "portal", true, false)),
                List.of(),
                new DraftBrief("Portal", "Overview", List.of("Portal"), List.of(), "To be confirmed", List.of(), List.of()),
                List.of(
                        new Contradiction("CON-1", "Conflicting deadline statements detected in the client request.",
                                List.of("Launch by June 15", "though launching by October 1 is required after legal review"), "Schedule conflict."),
                        new Contradiction("CON-2", "Conflicting responsibility ownership statements detected.",
                                List.of("Client will handle hosting", "Vendor will handle hosting"), "Ownership conflict.")
                ),
                new ReadinessAssessment(
                        ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION,
                        ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING
                )
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-PARTIAL",
                "Partial Conflict Resolution",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Which launch date should we follow?", "Resolve date conflict.",
                                QuestionPriority.HIGH, "timeline", QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-JUN", "June 15", null),
                                        new QuestionOption("OPT-OCT", "October 1 launch after legal review", null)
                                ),
                                List.of("CON-1", "REQ-2"), true, true, false, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2", "Who will handle hosting?", "Resolve hosting conflict.",
                                QuestionPriority.HIGH, "responsibilities", QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-CLIENT", "Client team", null),
                                        new QuestionOption("OPT-VENDOR", "Vendor team", null)
                                ),
                                List.of("CON-2", "REQ-3"), true, true, true, null, null
                        )
                )
        );

        QuestionnaireSubmission partialSubmission = new QuestionnaireSubmission(
                "QNR-PARTIAL",
                List.of(
                        // Q-1 genuinely resolves the deadline conflict
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                List.of("OPT-OCT"), null, null, null, null, null,
                                DecisionRespondentRole.CLIENT, true
                        ),
                        // Q-2 is skipped -> CON-2 conflict must remain preserved
                        new QuestionnaireAnswer(
                                "Q-2", QuestionInputType.SINGLE_CHOICE, AnswerStatus.SKIPPED,
                                List.of(), null, null, null, null, "Need infra lead input",
                                DecisionRespondentRole.CLIENT, false
                        )
                )
        );

        RefineBriefResponse result = refinementService.refine(new RefineBriefRequest(current, questionnaire, partialSubmission));
        BriefAnalysisResponse refined = result.refinedBriefAnalysis();

        // Only Q-1 is genuinely resolved; Q-2 remains unresolved
        assertThat(result.resolvedQuestionIds()).containsExactly("Q-1");
        assertThat(result.keptUnresolvedQuestionIds()).containsExactly("Q-2");

        // CON-1 must NOT ghost back from originalRequest; CON-2 must remain preserved
        assertThat(refined.contradictions())
                .singleElement()
                .satisfies(con -> assertThat(con.conflictingStatements())
                        .containsExactly("Client will handle hosting", "Vendor will handle hosting"));

        // Clarification questions remove resolved deadline conflict and preserve remaining hosting conflict
        assertThat(refined.clarificationQuestions())
                .noneMatch(q -> q.question().contains("June 15"))
                .anyMatch(q -> q.question().toLowerCase().contains("hosting"));

        // Transparent readiness recalculation moves Timeline to READY (50% -> 58%), keeps Responsibilities NEEDS_CLARIFICATION
        assertThat(result.readinessBefore().timeline()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(result.readinessAfter().timeline()).isEqualTo(ReadinessStatus.READY);
        assertThat(result.readinessAfter().responsibilities()).isEqualTo(ReadinessStatus.NEEDS_CLARIFICATION);
        assertThat(result.readinessScoreBefore().scorePercent()).isEqualTo(50);
        assertThat(result.readinessScoreAfter().scorePercent()).isEqualTo(58);
        assertThat(result.readinessScoreAfter().readyCount()).isEqualTo(3);
        assertThat(result.readinessScoreAfter().needsClarificationCount()).isEqualTo(1);
        assertThat(result.readinessScoreAfter().missingCount()).isEqualTo(2);
    }
}
