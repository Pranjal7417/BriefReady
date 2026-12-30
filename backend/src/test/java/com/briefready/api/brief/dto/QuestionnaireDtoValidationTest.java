package com.briefready.api.brief.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionnaireDtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;
    private static ObjectMapper objectMapper;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
        objectMapper = JsonMapper.builder().findAndAddModules().build();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void acceptsAllSupportedQuestionTypesCapabilitiesAndAnswerStates() {
        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1",
                                "Which login method should launch first?",
                                "Resolves auth scope.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-SSO", "Enterprise SSO", "SAML/OIDC login"),
                                        new QuestionOption("OPT-PWD", "Email & password", null)
                                ),
                                List.of("REQ-1", "REQ-2"),
                                true,
                                true,
                                false,
                                "Or describe another auth flow",
                                null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2",
                                "Which export formats are required?",
                                "Specifies deliverables.",
                                QuestionPriority.HIGH,
                                "deliverables",
                                QuestionInputType.MULTIPLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-PDF", "PDF", null),
                                        new QuestionOption("OPT-CSV", "CSV", null)
                                ),
                                List.of("DEL-1"),
                                true,
                                true,
                                true,
                                null,
                                null
                        ),
                        new QuestionnaireQuestion(
                                "Q-3",
                                "Describe brand visual preferences.",
                                "Clarifies 'modern' styling.",
                                QuestionPriority.MEDIUM,
                                "design",
                                QuestionInputType.TEXT,
                                List.of(),
                                List.of("REQ-1-MOD"),
                                false,
                                true,
                                true,
                                "Brand palette or Figma URL",
                                null
                        ),
                        new QuestionnaireQuestion(
                                "Q-4",
                                "How many concurrent users are expected?",
                                "Sizes infrastructure constraints.",
                                QuestionPriority.LOW,
                                "constraints",
                                QuestionInputType.NUMBER,
                                List.of(),
                                List.of("REQ-4"),
                                true,
                                true,
                                true,
                                "Enter user count",
                                "users"
                        ),
                        new QuestionnaireQuestion(
                                "Q-5",
                                "What target launch date should we aim for?",
                                "Resolves kickoff calendar date.",
                                QuestionPriority.HIGH,
                                "timeline",
                                QuestionInputType.DATE,
                                List.of(),
                                List.of("REQ-3"),
                                true,
                                true,
                                false,
                                "YYYY-MM-DD",
                                null
                        )
                )
        );

        assertThat(validator.validate(questionnaire)).isEmpty();

        QuestionnaireSubmission submission = new QuestionnaireSubmission(
                "QNR-1",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1",
                                QuestionInputType.SINGLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of(),
                                null,
                                null,
                                null,
                                "Passkeys plus email magic links",
                                "Custom auth preference provided by client"
                        ),
                        new QuestionnaireAnswer(
                                "Q-2",
                                QuestionInputType.MULTIPLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of("OPT-PDF", "OPT-CSV"),
                                null,
                                null,
                                null,
                                "Audit JSON export",
                                null
                        ),
                        new QuestionnaireAnswer(
                                "Q-3",
                                QuestionInputType.TEXT,
                                AnswerStatus.ANSWERED,
                                List.of(),
                                "Dark navy SaaS dashboard with high-contrast charts",
                                null,
                                null,
                                null,
                                null
                        ),
                        new QuestionnaireAnswer(
                                "Q-4",
                                QuestionInputType.NUMBER,
                                AnswerStatus.ANSWERED,
                                List.of(),
                                null,
                                new BigDecimal("250"),
                                null,
                                null,
                                null
                        ),
                        new QuestionnaireAnswer(
                                "Q-5",
                                QuestionInputType.DATE,
                                AnswerStatus.NOT_SURE,
                                List.of(),
                                null,
                                null,
                                null,
                                null,
                                "Stakeholder confirming launch week"
                        )
                )
        );

        assertThat(validator.validate(submission)).isEmpty();

        QuestionnaireAnswer skipped = new QuestionnaireAnswer(
                "Q-3",
                QuestionInputType.TEXT,
                AnswerStatus.SKIPPED,
                List.of(),
                null,
                null,
                null,
                null,
                "Deferred for now"
        );
        assertThat(validator.validate(skipped)).isEmpty();

        QuestionnaireAnswer dateAnswered = new QuestionnaireAnswer(
                "Q-5",
                QuestionInputType.DATE,
                AnswerStatus.ANSWERED,
                List.of(),
                null,
                null,
                LocalDate.of(2027, 2, 1),
                null,
                null
        );
        assertThat(validator.validate(dateAnswered)).isEmpty();
    }

    @Test
    void enforcesChoiceOptionConstraintsAndPriorityAndRequirementReferences() {
        QuestionnaireQuestion emptyChoiceOptions = new QuestionnaireQuestion(
                "Q-1",
                "Pick one deployment target?",
                "Missing hosting choice.",
                null,
                "",
                QuestionInputType.SINGLE_CHOICE,
                List.of(),
                List.of(" "),
                false,
                true,
                true,
                null,
                null
        );

        Set<ConstraintViolation<QuestionnaireQuestion>> violations = validator.validate(emptyChoiceOptions);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("priority", "dimension", "relatedRequirementIds[0].<list element>", "optionsValidForInputType");

        QuestionnaireQuestion scalarWithOptions = new QuestionnaireQuestion(
                "Q-2",
                "Target launch date?",
                "Needs calendar date.",
                QuestionPriority.HIGH,
                "timeline",
                QuestionInputType.DATE,
                List.of(new QuestionOption("OPT-1", "Jan 15", null)),
                List.of("REQ-3"),
                false,
                true,
                false,
                null,
                null
        );

        assertThat(validator.validate(scalarWithOptions))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("optionsValidForInputType");
    }

    @Test
    void rejectsInvalidAnswerTypeCombinationsAndDuplicateIds() {
        QuestionnaireAnswer multiSelectOnSingleChoice = new QuestionnaireAnswer(
                "Q-1",
                QuestionInputType.SINGLE_CHOICE,
                AnswerStatus.ANSWERED,
                List.of("OPT-1", "OPT-2"),
                null,
                null,
                null,
                null,
                null
        );
        assertThat(validator.validate(multiSelectOnSingleChoice))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("answerPayloadValid");

        QuestionnaireAnswer missingScalarValue = new QuestionnaireAnswer(
                "Q-4",
                QuestionInputType.NUMBER,
                AnswerStatus.ANSWERED,
                List.of(),
                "two hundred",
                null,
                null,
                null,
                null
        );
        assertThat(validator.validate(missingScalarValue))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("answerPayloadValid");

        QuestionnaireAnswer conflictingSkipWithDate = new QuestionnaireAnswer(
                "Q-5",
                QuestionInputType.DATE,
                AnswerStatus.SKIPPED,
                List.of(),
                null,
                null,
                LocalDate.of(2027, 2, 1),
                null,
                null
        );
        assertThat(validator.validate(conflictingSkipWithDate))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("answerPayloadValid");

        Questionnaire duplicateQuestionIds = new Questionnaire(
                "QNR-DUP",
                "Duplicate Test",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "First?", "Reason 1", QuestionPriority.HIGH, "scope",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-1"),
                                false, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-1", "Second?", "Reason 2", QuestionPriority.LOW, "scope",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-2"),
                                false, true, true, null, null
                        )
                )
        );
        assertThat(validator.validate(duplicateQuestionIds))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("questionIdsUnique");

        QuestionnaireSubmission duplicateAnswers = new QuestionnaireSubmission(
                "QNR-1",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.TEXT, AnswerStatus.NOT_SURE,
                                List.of(), null, null, null, null, null
                        ),
                        new QuestionnaireAnswer(
                                "Q-1", QuestionInputType.TEXT, AnswerStatus.SKIPPED,
                                List.of(), null, null, null, null, null
                        )
                )
        );
        assertThat(validator.validate(duplicateAnswers))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("answerQuestionIdsUnique");
    }

    @Test
    void questionnaireExampleJsonFilesDeserializeAndPassValidation() throws Exception {
        Path docsExamples = Path.of("..", "docs", "examples").normalize();

        Questionnaire questionnaire = objectMapper.readValue(
                docsExamples.resolve("questionnaire.example.json").toFile(),
                Questionnaire.class
        );
        assertThat(validator.validate(questionnaire)).isEmpty();
        assertThat(questionnaire.questions())
                .extracting(QuestionnaireQuestion::inputType)
                .containsExactly(
                        QuestionInputType.SINGLE_CHOICE,
                        QuestionInputType.MULTIPLE_CHOICE,
                        QuestionInputType.TEXT,
                        QuestionInputType.NUMBER,
                        QuestionInputType.DATE
                );

        QuestionnaireSubmission submission = objectMapper.readValue(
                docsExamples.resolve("questionnaire-submission.example.json").toFile(),
                QuestionnaireSubmission.class
        );
        assertThat(validator.validate(submission)).isEmpty();
        assertThat(submission.answers())
                .extracting(QuestionnaireAnswer::status)
                .contains(AnswerStatus.ANSWERED, AnswerStatus.NOT_SURE, AnswerStatus.SKIPPED);
        assertThat(submission.answers().get(4).dateValue()).isEqualTo(LocalDate.of(2027, 1, 20));
    }
}
