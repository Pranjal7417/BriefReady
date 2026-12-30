package com.briefready.api.brief.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BriefContractDtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;
    private static ObjectMapper objectMapper;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
        objectMapper = new ObjectMapper();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void analyzeRequestAcceptsValidInput() {
        AnalyzeRequest request = new AnalyzeRequest("Build a client portal with role-based login.");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void analyzeRequestRejectsBlankInput() {
        AnalyzeRequest request = new AnalyzeRequest("   ");
        Set<ConstraintViolation<AnalyzeRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("originalRequest");
    }

    @Test
    void analyzeRequestRejectsTooShortAndTooLongInputs() {
        AnalyzeRequest tooShort = new AnalyzeRequest("Too short");
        assertThat(validator.validate(tooShort))
                .extracting(ConstraintViolation::getMessage)
                .contains("originalRequest must be between 10 and 20000 characters");

        AnalyzeRequest tooLong = new AnalyzeRequest("a".repeat(20001));
        assertThat(validator.validate(tooLong))
                .extracting(ConstraintViolation::getMessage)
                .contains("originalRequest must be between 10 and 20000 characters");
    }

    @Test
    void briefAnalysisResponseEnforcesNestedValidationConstraints() {
        BriefAnalysisResponse invalid = new BriefAnalysisResponse(
                "Client request text",
                List.of(new Requirement("REQ-1", "Scope", "Login", null, "quote", "explanation")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "", null, true, false)),
                List.of(new ClarificationQuestion("Q-1", "Question?", null, "Reason")),
                new DraftBrief("Title", "Overview", List.of(), List.of(), null, List.of(), List.of()),
                List.of(new Contradiction("CON-1", "Conflict", List.of(), "High")),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.NEEDS_CLARIFICATION,
                        null
                )
        );

        Set<ConstraintViolation<BriefAnalysisResponse>> violations = validator.validate(invalid);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains(
                        "confirmedRequirements[0].classification",
                        "deliverables[0].description",
                        "clarificationQuestions[0].priority",
                        "contradictions[0].conflictingStatements",
                        "readinessAssessment.acceptanceCriteria"
                );
    }

    @Test
    void exampleContractJsonFilesDeserializeAndPassValidation() throws Exception {
        Path docsExamples = Path.of("..", "docs", "examples").normalize();

        AnalyzeRequest exampleRequest = objectMapper.readValue(
                docsExamples.resolve("analyze-request.example.json").toFile(),
                AnalyzeRequest.class
        );
        assertThat(validator.validate(exampleRequest)).isEmpty();

        BriefAnalysisResponse exampleResponse = objectMapper.readValue(
                docsExamples.resolve("analyze-response.example.json").toFile(),
                BriefAnalysisResponse.class
        );
        assertThat(validator.validate(exampleResponse)).isEmpty();
        assertThat(exampleResponse.confirmedRequirements()).hasSize(3);
        assertThat(exampleResponse.unclearRequirements()).hasSize(2);
        assertThat(exampleResponse.missingDecisions()).hasSize(2);
        assertThat(exampleResponse.deliverables()).hasSize(2);
        assertThat(exampleResponse.clarificationQuestions()).hasSize(3);
        assertThat(exampleResponse.contradictions()).hasSize(1);
    }
}
