package com.briefready.api.brief;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QuestionnaireControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void questionnaireEndpointGeneratesGroundedQuestionsAndPreservesSourceEvidence() throws Exception {
        String source = "Build a modern e-commerce website in 15 days.";
        QuestionnaireGenerationRequest request = new QuestionnaireGenerationRequest(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual direction for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Style specifics omitted.")
                ),
                List.of(
                        new Requirement("REQ-3", "Dates & Deadlines", "Start date and final launch deadline", RequirementClassification.MISSING, null, "No calendar dates provided.")
                ),
                List.of(
                        new EvidenceItem("EV-1", "e-commerce website", true, null, null, List.of("REQ-1")),
                        new EvidenceItem("EV-2", "modern", true, null, null, List.of("REQ-1-MOD"))
                ),
                List.of()
        );

        mockMvc.perform(post("/api/v1/briefs/questionnaire")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalRequest").value(source))
                .andExpect(jsonPath("$.questionnaire.questions.length()").value(2))
                .andExpect(jsonPath("$.questionnaire.questions[0].inputType").value("DATE"))
                .andExpect(jsonPath("$.questionnaire.questions[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.questionnaire.questions[1].inputType").value("SINGLE_CHOICE"))
                .andExpect(jsonPath("$.questionnaire.questions[1].options.length()").value(3))
                .andExpect(jsonPath("$.questionnaire.questions[*].relatedRequirementIds[*]", not(hasItem("REQ-1"))))
                .andExpect(jsonPath("$.preservedEvidence[0].verified").value(true))
                .andExpect(jsonPath("$.preservedEvidence[0].startOffset").isNumber());
    }

    @Test
    void questionnaireEndpointRejectsInvalidPayloadAndIsDocumentedInOpenApi() throws Exception {
        QuestionnaireGenerationRequest invalid = new QuestionnaireGenerationRequest(
                "Too short",
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );

        mockMvc.perform(post("/api/v1/briefs/questionnaire")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.originalRequest").exists());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/questionnaire'].post").exists());
    }

    @Test
    void questionnaireEndpointSupportsProjectTypeAndPreviousAnswersWithCustomAndSkippedDecisions() throws Exception {
        String source = "Build a modern e-commerce website in 15 days.";
        QuestionnaireGenerationRequest request = new QuestionnaireGenerationRequest(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Unclear visual direction.")
                ),
                List.of(),
                List.of(),
                List.of(),
                "E-commerce",
                List.of(
                        new com.briefready.api.brief.dto.QuestionnaireAnswer(
                                "REQ-1-MOD",
                                com.briefready.api.brief.dto.QuestionInputType.SINGLE_CHOICE,
                                com.briefready.api.brief.dto.AnswerStatus.SKIPPED,
                                List.of(),
                                null,
                                null,
                                null,
                                null,
                                "Branding deferred"
                        ),
                        new com.briefready.api.brief.dto.QuestionnaireAnswer(
                                "CTX-PAYMENT-METHODS",
                                com.briefready.api.brief.dto.QuestionInputType.MULTIPLE_CHOICE,
                                com.briefready.api.brief.dto.AnswerStatus.ANSWERED,
                                List.of(),
                                null,
                                null,
                                null,
                                "Stripe + Salesforce CRM webhook sync",
                                null
                        )
                )
        );

        mockMvc.perform(post("/api/v1/briefs/questionnaire")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionnaire.questions[*].dimension", not(hasItem("design"))))
                .andExpect(jsonPath("$.questionnaire.questions[?(@.relatedRequirementIds[0] == 'CTX-INTEGRATION-SYNC')]").isNotEmpty());
    }

    @Test
    void validateEndpointSeparatesDecisionProvenanceAndBlocksDeveloperClientApproval() throws Exception {
        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Payment gateway?", "Checkout clarity.", QuestionPriority.HIGH, "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-STRIPE", "Stripe", null)),
                                List.of("CTX-PAYMENT-METHODS"), true, true, false, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-2", "Acceptance criteria?", "Sign-off checks.", QuestionPriority.HIGH, "acceptanceCriteria",
                                QuestionInputType.TEXT, List.of(), List.of("REQ-ACC"),
                                true, true, false, null, null
                        )
                )
        );

        List<Requirement> originalConfirmed = List.of(
                new Requirement("REQ-ORIG", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed.")
        );

        QuestionnaireValidationRequest validRequest = new QuestionnaireValidationRequest(
                questionnaire,
                new QuestionnaireSubmission(
                        "QNR-1",
                        List.of(
                                new QuestionnaireAnswer(
                                        "Q-1", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                        List.of("OPT-STRIPE"), null, null, null, null, null,
                                        DecisionRespondentRole.DEVELOPER, false
                                ),
                                new QuestionnaireAnswer(
                                        "Q-2", QuestionInputType.TEXT, AnswerStatus.ANSWERED,
                                        List.of(), "Live staging sign-off", null, null, null, null,
                                        DecisionRespondentRole.CLIENT, true
                                )
                        )
                ),
                originalConfirmed
        );

        mockMvc.perform(post("/api/v1/briefs/questionnaire/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.originalClientConfirmed[0].id").value("REQ-ORIG"))
                .andExpect(jsonPath("$.userProvidedDecisions[0].questionId").value("Q-1"))
                .andExpect(jsonPath("$.userProvidedDecisions[0].provenance").value("USER_PROVIDED"))
                .andExpect(jsonPath("$.userProvidedDecisions[0].requiresClientSignOff").value(true))
                .andExpect(jsonPath("$.clientApprovedDecisions[0].questionId").value("Q-2"))
                .andExpect(jsonPath("$.clientApprovedDecisions[0].provenance").value("CLIENT_APPROVED"))
                .andExpect(jsonPath("$.clientApprovedDecisions[0].requiresClientSignOff").value(false));

        // Developer selection attempting clientApproved=true must be rejected cleanly with 400
        QuestionnaireValidationRequest forgedApproval = new QuestionnaireValidationRequest(
                questionnaire,
                new QuestionnaireSubmission(
                        "QNR-1",
                        List.of(
                                new QuestionnaireAnswer(
                                        "Q-1", QuestionInputType.SINGLE_CHOICE, AnswerStatus.ANSWERED,
                                        List.of("OPT-STRIPE"), null, null, null, null, null,
                                        DecisionRespondentRole.DEVELOPER, true
                                )
                        )
                ),
                originalConfirmed
        );

        mockMvc.perform(post("/api/v1/briefs/questionnaire/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgedApproval)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/questionnaire/validate'].post").exists());
    }

    @Test
    void refineEndpointUpdatesBriefFromVerifiedClientAnswersAndDocumentsOpenApiPath() throws Exception {
        String source = "Build an e-commerce website in 15 days.";
        BriefAnalysisResponse currentBrief = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Confirmed.")
                ),
                List.of(),
                List.of(new Requirement("REQ-M1", "Dates & Deadlines", "Start date", RequirementClassification.MISSING, null, "Start date missing.")),
                List.of(new EvidenceItem("EV-1", "e-commerce website", true, 9, 27, List.of("REQ-1"))),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief("Store", "Overview", List.of("E-commerce website"), List.of(), "15-day duration (To be confirmed: Start date)", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1", "Start date?", "Kickoff date needed.", QuestionPriority.HIGH, "timeline",
                                QuestionInputType.DATE, List.of(), List.of("REQ-M1"), true, true, false, "YYYY-MM-DD", null
                        )
                )
        );

        RefineBriefRequest refineRequest = new RefineBriefRequest(
                currentBrief,
                questionnaire,
                new QuestionnaireSubmission(
                        "QNR-1",
                        List.of(
                                new QuestionnaireAnswer(
                                        "Q-1", QuestionInputType.DATE, AnswerStatus.ANSWERED,
                                        List.of(), null, null, java.time.LocalDate.of(2027, 2, 1), null, null,
                                        DecisionRespondentRole.CLIENT, true
                                )
                        )
                )
        );

        mockMvc.perform(post("/api/v1/briefs/refine")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refineRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refinedBriefAnalysis.originalRequest").value(source))
                .andExpect(jsonPath("$.refinedBriefAnalysis.readinessAssessment.timeline").value("READY"))
                .andExpect(jsonPath("$.resolvedQuestionIds[0]").value("Q-1"))
                .andExpect(jsonPath("$.readinessBefore.timeline").value("NEEDS_CLARIFICATION"))
                .andExpect(jsonPath("$.readinessAfter.timeline").value("READY"))
                .andExpect(jsonPath("$.readinessScoreBefore.scorePercent").value(42))
                .andExpect(jsonPath("$.readinessScoreAfter.scorePercent").value(50))
                .andExpect(jsonPath("$.readinessScoreAfter.scoringFormula").isNotEmpty());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/refine'].post").exists());
    }
}
