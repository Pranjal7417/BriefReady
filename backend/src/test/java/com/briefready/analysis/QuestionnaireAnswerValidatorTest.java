package com.briefready.analysis;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.AnswerValidationError;
import com.briefready.api.brief.dto.DecisionProvenance;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.QuestionnaireValidationResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.ValidatedAnswerDecision;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionnaireAnswerValidatorTest {

    private static ValidatorFactory validatorFactory;
    private static Validator jakartaValidator;

    private final QuestionnaireAnswerValidator validatorService = new QuestionnaireAnswerValidator();

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        jakartaValidator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDownValidator() {
        validatorFactory.close();
    }

    @Test
    void distinguishesAllFiveProvenanceCategoriesWithoutTreatingDeveloperChoicesAsClientApproved() {
        Questionnaire questionnaire = buildSampleQuestionnaire();
        List<Requirement> originalConfirmed = List.of(
                new Requirement("REQ-ORIG-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed verbatim in request."),
                new Requirement("REQ-ORIG-NOISE", "Dates & Deadlines", "Start date", RequirementClassification.MISSING, null, "Not confirmed.")
        );

        QuestionnaireSubmission submission = new QuestionnaireSubmission(
                questionnaire.id(),
                List.of(
                        // 1. Developer selection -> USER_PROVIDED, requires client sign-off (NEVER client-approved)
                        new QuestionnaireAnswer(
                                "Q-1",
                                QuestionInputType.SINGLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of("OPT-STRIPE"),
                                null, null, null, null,
                                "Developer selected Stripe as proposed default",
                                DecisionRespondentRole.DEVELOPER,
                                false
                        ),
                        // 2. Client-approved choice + custom answer -> CLIENT_APPROVED
                        new QuestionnaireAnswer(
                                "Q-2",
                                QuestionInputType.MULTIPLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of("OPT-PDF"),
                                null, null, null,
                                "CSV order ledger",
                                "Confirmed on discovery call",
                                DecisionRespondentRole.CLIENT,
                                true
                        ),
                        // 3. AI recommendation -> AI_RECOMMENDED, requires client sign-off
                        new QuestionnaireAnswer(
                                "Q-3",
                                QuestionInputType.TEXT,
                                AnswerStatus.ANSWERED,
                                List.of(),
                                "Use clean light theme matching existing brand logo",
                                null, null, null,
                                "Suggested by AI from industry pattern",
                                DecisionRespondentRole.AI,
                                false
                        ),
                        // 4. Skipped by user -> UNRESOLVED
                        new QuestionnaireAnswer(
                                "Q-4",
                                QuestionInputType.NUMBER,
                                AnswerStatus.SKIPPED,
                                List.of(),
                                null, null, null, null,
                                "Capacity numbers unavailable yet",
                                DecisionRespondentRole.USER,
                                false
                        ),
                        // 5. Client marked Not sure -> UNRESOLVED
                        new QuestionnaireAnswer(
                                "Q-5",
                                QuestionInputType.DATE,
                                AnswerStatus.NOT_SURE,
                                List.of(),
                                null, null, null, null,
                                "Waiting on legal review date",
                                DecisionRespondentRole.CLIENT,
                                false
                        )
                        // Q-6 intentionally omitted -> unanswered also goes to UNRESOLVED
                )
        );

        QuestionnaireValidationResponse response = validatorService.validate(
                new QuestionnaireValidationRequest(questionnaire, submission, originalConfirmed)
        );

        assertThat(response.valid()).isTrue();
        assertThat(response.errors()).isEmpty();

        // 1. Original client-confirmed requirements preserved exclusively
        assertThat(response.originalClientConfirmed())
                .extracting(Requirement::id)
                .containsExactly("REQ-ORIG-1");

        // 2. Developer selection classified strictly as USER_PROVIDED, requiring client sign-off
        assertThat(response.userProvidedDecisions())
                .singleElement()
                .satisfies(d -> {
                    assertThat(d.questionId()).isEqualTo("Q-1");
                    assertThat(d.provenance()).isEqualTo(DecisionProvenance.USER_PROVIDED);
                    assertThat(d.requiresClientSignOff()).isTrue();
                    assertThat(d.resolvedSummary()).contains("Stripe");
                });

        // 3. Client-approved decision separated exclusively in clientApprovedDecisions
        assertThat(response.clientApprovedDecisions())
                .singleElement()
                .satisfies(d -> {
                    assertThat(d.questionId()).isEqualTo("Q-2");
                    assertThat(d.provenance()).isEqualTo(DecisionProvenance.CLIENT_APPROVED);
                    assertThat(d.requiresClientSignOff()).isFalse();
                    assertThat(d.resolvedSummary()).contains("PDF Export").contains("Custom: CSV order ledger");
                });

        // 4. AI recommendations separated in aiRecommendations
        assertThat(response.aiRecommendations())
                .singleElement()
                .satisfies(d -> {
                    assertThat(d.questionId()).isEqualTo("Q-3");
                    assertThat(d.provenance()).isEqualTo(DecisionProvenance.AI_RECOMMENDED);
                    assertThat(d.requiresClientSignOff()).isTrue();
                });

        // 5. Unresolved decisions capture SKIPPED, NOT_SURE, and unanswered Q-6
        assertThat(response.unresolvedDecisions())
                .extracting(ValidatedAnswerDecision::questionId, ValidatedAnswerDecision::provenance)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Q-4", DecisionProvenance.UNRESOLVED),
                        org.assertj.core.groups.Tuple.tuple("Q-5", DecisionProvenance.UNRESOLVED),
                        org.assertj.core.groups.Tuple.tuple("Q-6", DecisionProvenance.UNRESOLVED)
                );
    }

    @Test
    void rejectsDeveloperAndAiClaimsAttemptingClientApprovalBothInValidatorAndBeanValidation() {
        Questionnaire questionnaire = buildSampleQuestionnaire();

        QuestionnaireAnswer devTryingApproval = new QuestionnaireAnswer(
                "Q-1",
                QuestionInputType.SINGLE_CHOICE,
                AnswerStatus.ANSWERED,
                List.of("OPT-STRIPE"),
                null, null, null, null, null,
                DecisionRespondentRole.DEVELOPER,
                true
        );
        QuestionnaireAnswer aiTryingApproval = new QuestionnaireAnswer(
                "Q-3",
                QuestionInputType.TEXT,
                AnswerStatus.ANSWERED,
                List.of(),
                "AI draft copy",
                null, null, null, null,
                DecisionRespondentRole.AI,
                true
        );
        QuestionnaireAnswer skippedTryingApproval = new QuestionnaireAnswer(
                "Q-4",
                QuestionInputType.NUMBER,
                AnswerStatus.SKIPPED,
                List.of(),
                null, null, null, null, null,
                DecisionRespondentRole.CLIENT,
                true
        );

        assertThat(jakartaValidator.validate(devTryingApproval))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("approvalValidForRespondent");
        assertThat(jakartaValidator.validate(aiTryingApproval))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("approvalValidForRespondent");
        assertThat(jakartaValidator.validate(skippedTryingApproval))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("approvalValidForRespondent");

        QuestionnaireSubmission forgedSubmission = new QuestionnaireSubmission(
                questionnaire.id(),
                List.of(devTryingApproval, aiTryingApproval, skippedTryingApproval)
        );

        QuestionnaireValidationResponse response = validatorService.validate(
                new QuestionnaireValidationRequest(questionnaire, forgedSubmission, List.of())
        );

        assertThat(response.valid()).isFalse();
        assertThat(response.clientApprovedDecisions()).isEmpty();
        assertThat(response.errors())
                .extracting(AnswerValidationError::code)
                .contains(
                        "DEVELOPER_SELECTION_CANNOT_BE_CLIENT_APPROVED",
                        "AI_RECOMMENDATION_CANNOT_BE_CLIENT_APPROVED",
                        "UNRESOLVED_CANNOT_BE_CLIENT_APPROVED"
                );
        assertThat(response.unresolvedDecisions())
                .extracting(ValidatedAnswerDecision::questionId)
                .contains("Q-1", "Q-3", "Q-4");
    }

    @Test
    void enforcesOptionIdsCapabilitiesTypeMatchAndBoundsPerQuestion() {
        Questionnaire questionnaire = new Questionnaire(
                "QNR-STRICT",
                "Strict Validation Test",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-BLOCKER",
                                "Target launch date?",
                                "Cannot skip high-priority blocker date.",
                                QuestionPriority.HIGH,
                                "timeline",
                                QuestionInputType.DATE,
                                List.of(),
                                List.of("REQ-DATE"),
                                false,
                                false,
                                false,
                                "YYYY-MM-DD",
                                null
                        ),
                        new QuestionnaireQuestion(
                                "Q-CHOICE",
                                "Select hosting option.",
                                "Hosting preference.",
                                QuestionPriority.MEDIUM,
                                "constraints",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-CLOUD", "Managed cloud", null)),
                                List.of("REQ-HOST"),
                                false,
                                true,
                                true,
                                null,
                                null
                        ),
                        new QuestionnaireQuestion(
                                "Q-USERS",
                                "Expected concurrent users?",
                                "Capacity sizing.",
                                QuestionPriority.LOW,
                                "constraints",
                                QuestionInputType.NUMBER,
                                List.of(),
                                List.of("REQ-CAP"),
                                false,
                                true,
                                true,
                                null,
                                "users"
                        )
                )
        );

        QuestionnaireSubmission invalidSubmission = new QuestionnaireSubmission(
                "QNR-STRICT",
                List.of(
                        new QuestionnaireAnswer("Q-UNKNOWN", QuestionInputType.TEXT, AnswerStatus.ANSWERED, List.of(), "Some answer", null, null, null, null),
                        new QuestionnaireAnswer("Q-BLOCKER", QuestionInputType.DATE, AnswerStatus.SKIPPED, List.of(), null, null, null, null, null),
                        new QuestionnaireAnswer("Q-CHOICE", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED, List.of("OPT-MISSING"), null, null, null, null, null),
                        new QuestionnaireAnswer("Q-USERS", QuestionInputType.NUMBER, AnswerStatus.ANSWERED, List.of(), null, new BigDecimal("-5"), null, null, null)
                )
        );

        QuestionnaireValidationResponse response = validatorService.validate(
                new QuestionnaireValidationRequest(questionnaire, invalidSubmission, List.of())
        );

        assertThat(response.valid()).isFalse();
        assertThat(response.errors())
                .extracting(AnswerValidationError::questionId, AnswerValidationError::code)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Q-UNKNOWN", "UNKNOWN_QUESTION"),
                        org.assertj.core.groups.Tuple.tuple("Q-BLOCKER", "SKIP_NOT_ALLOWED"),
                        org.assertj.core.groups.Tuple.tuple("Q-CHOICE", "INVALID_OPTION_ID"),
                        org.assertj.core.groups.Tuple.tuple("Q-USERS", "INVALID_NUMBER_VALUE")
                );

        // Also test disallowing custom answer when allowCustomAnswer=false and NOT_SURE when allowNotSure=false
        QuestionnaireSubmission capabilityViolations = new QuestionnaireSubmission(
                "QNR-STRICT",
                List.of(
                        new QuestionnaireAnswer("Q-BLOCKER", QuestionInputType.DATE, AnswerStatus.NOT_SURE, List.of(), null, null, null, null, null),
                        new QuestionnaireAnswer("Q-CHOICE", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED, List.of(), null, null, null, "On-prem VM", null),
                        new QuestionnaireAnswer("Q-USERS", QuestionInputType.TEXT, AnswerStatus.ANSWERED, List.of(), "Many", null, null, null, null)
                )
        );

        QuestionnaireValidationResponse capResponse = validatorService.validate(
                new QuestionnaireValidationRequest(questionnaire, capabilityViolations, List.of())
        );

        assertThat(capResponse.valid()).isFalse();
        assertThat(capResponse.errors())
                .extracting(AnswerValidationError::code)
                .containsExactlyInAnyOrder(
                        "NOT_SURE_NOT_ALLOWED",
                        "CUSTOM_ANSWER_NOT_ALLOWED",
                        "INPUT_TYPE_MISMATCH"
                );
    }

    private Questionnaire buildSampleQuestionnaire() {
        return new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Payment gateway?", "Checkout scope.", QuestionPriority.HIGH, "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-STRIPE", "Stripe", null),
                                        new QuestionOption("OPT-PAYPAL", "PayPal", null)
                                ),
                                List.of("CTX-PAYMENT-METHODS"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2", "Report exports?", "Deliverable formats.", QuestionPriority.HIGH, "deliverables",
                                QuestionInputType.MULTIPLE_CHOICE,
                                List.of(new QuestionOption("OPT-PDF", "PDF Export", null)),
                                List.of("REQ-DEL"), true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-3", "Design guidelines?", "Visual expectation.", QuestionPriority.MEDIUM, "design",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-1-MOD"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-4", "Monthly users?", "Scale sizing.", QuestionPriority.LOW, "constraints",
                                QuestionInputType.NUMBER, List.of(), List.of("REQ-SCALE"),
                                true, true, true, null, "users"
                        ),
                        new QuestionnaireQuestion(
                                "Q-5", "Launch date?", "Schedule baseline.", QuestionPriority.HIGH, "timeline",
                                QuestionInputType.DATE, List.of(), List.of("REQ-DATE"),
                                true, true, false, "YYYY-MM-DD", null
                        ),
                        new QuestionnaireQuestion(
                                "Q-6", "Hosting owner?", "Operations.", QuestionPriority.MEDIUM, "responsibilities",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-HOST"),
                                true, true, true, null, null
                        )
                )
        );
    }
}
