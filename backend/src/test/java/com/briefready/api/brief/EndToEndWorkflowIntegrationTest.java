package com.briefready.api.brief;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.QuestionnaireValidationResponse;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullWorkflowAndSequentialProjectIsolationAcrossAllStatelessEndpoints() throws Exception {
        String projectARequest = "Build an e-commerce website with online checkout and payment support in 15 days. Visual styling is open and mobile apps are out of scope.";
        String analyzeAJson = mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AnalyzeRequest(projectARequest))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        BriefAnalysisResponse analysisA = objectMapper.readValue(analyzeAJson, BriefAnalysisResponse.class);
        assertThat(analysisA.originalRequest()).isEqualTo(projectARequest);
        assertThat(analysisA.confirmedRequirements()).isNotEmpty();

        String questionnaireAJson = mockMvc.perform(post("/api/v1/briefs/questionnaire")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionnaireGenerationRequest(
                                analysisA.originalRequest(),
                                analysisA.confirmedRequirements(),
                                analysisA.unclearRequirements(),
                                analysisA.missingDecisions(),
                                analysisA.evidence(),
                                analysisA.contradictions(),
                                "E-commerce",
                                List.of()
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        QuestionnaireGenerationResponse qnrAResp = objectMapper.readValue(questionnaireAJson, QuestionnaireGenerationResponse.class);
        Questionnaire qnrA = qnrAResp.questionnaire();
        assertThat(qnrA.questions()).isNotEmpty();

        List<QuestionnaireAnswer> answersA = buildAnswers(qnrA);
        QuestionnaireSubmission submissionA = new QuestionnaireSubmission(qnrA.id(), answersA);

        String valAJson = mockMvc.perform(post("/api/v1/briefs/questionnaire/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionnaireValidationRequest(
                                qnrA,
                                submissionA,
                                analysisA.confirmedRequirements()
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        QuestionnaireValidationResponse validationA = objectMapper.readValue(valAJson, QuestionnaireValidationResponse.class);
        assertThat(validationA.valid()).isTrue();
        assertThat(validationA.clientApprovedDecisions()).isNotEmpty();

        String refineAJson = mockMvc.perform(post("/api/v1/briefs/refine")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefineBriefRequest(
                                analysisA,
                                qnrA,
                                submissionA
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        RefineBriefResponse refinedA = objectMapper.readValue(refineAJson, RefineBriefResponse.class);
        assertThat(refinedA.resolvedQuestionIds()).isNotEmpty();
        BriefAnalysisResponse refinedAnalysisA = refinedA.refinedBriefAnalysis();

        DeveloperPreferences prefsA = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day launch", true),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );

        String guidanceAJson = mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(refinedAnalysisA, prefsA))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        TechGuidanceResponse guidanceA = objectMapper.readValue(guidanceAJson, TechGuidanceResponse.class);
        assertThat(guidanceA.recommendations()).hasSize(6);
        assertThat(guidanceA.paymentGuidance()).isNotNull();
        assertThat(guidanceA.paymentGuidance().applicable()).isTrue();
        assertThat(guidanceA.paymentGuidance().options()).isNotEmpty();

        List<SelectedCategoryTech> selectedTechA = new ArrayList<>();
        for (CategoryRecommendation rec : guidanceA.recommendations()) {
            selectedTechA.add(new SelectedCategoryTech(
                    rec.category(),
                    TechSelectionSource.RECOMMENDED,
                    rec.recommendedChoice(),
                    true,
                    null
            ));
        }

        String stackValAJson = mockMvc.perform(post("/api/v1/briefs/guidance/validate-stack")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechStackSelectionRequest(
                                refinedAnalysisA,
                                prefsA,
                                guidanceA,
                                selectedTechA,
                                "Razorpay"
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        TechStackValidationResponse stackValA = objectMapper.readValue(stackValAJson, TechStackValidationResponse.class);
        assertThat(stackValA.compatible()).isTrue();
        assertThat(stackValA.userApprovedTechnicalDecisions()).hasSize(6);

        String blueprintAJson = mockMvc.perform(post("/api/v1/briefs/blueprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DevelopmentBlueprintRequest(
                                refinedAnalysisA,
                                prefsA,
                                selectedTechA,
                                "Razorpay"
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        DevelopmentBlueprintResponse blueprintA = objectMapper.readValue(blueprintAJson, DevelopmentBlueprintResponse.class);
        assertThat(blueprintA.architecture().outOfScopeGuardrails()).isNotEmpty();

        String masterAJson = mockMvc.perform(post("/api/v1/briefs/prompts/customized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CustomizedPromptRequest(
                                refinedAnalysisA,
                                prefsA,
                                blueprintA,
                                PromptDeliveryMode.MASTER,
                                PromptTargetMode.MASTER,
                                null,
                                null
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        CustomizedPromptResponse masterA = objectMapper.readValue(masterAJson, CustomizedPromptResponse.class);
        assertThat(masterA.masterPrompt()).isNotNull();
        assertThat(masterA.masterPrompt().promptMarkdown()).contains("Razorpay");

        String phasedAJson = mockMvc.perform(post("/api/v1/briefs/prompts/customized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CustomizedPromptRequest(
                                refinedAnalysisA,
                                prefsA,
                                blueprintA,
                                PromptDeliveryMode.PHASE_WISE,
                                PromptTargetMode.PHASE_WISE,
                                1600,
                                null
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        CustomizedPromptResponse phasedA = objectMapper.readValue(phasedAJson, CustomizedPromptResponse.class);
        assertThat(phasedA.phaseWisePrompts()).isNotNull();
        assertThat(phasedA.phaseWisePrompts().prompts()).isNotEmpty();

        // Execute completely unrelated Project B immediately afterwards to prove zero server-side state leakage
        String projectBRequest = "Create an internal clinic appointment scheduling dashboard with patient check-in and nurse calendar views.";
        String analyzeBJson = mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AnalyzeRequest(projectBRequest))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        BriefAnalysisResponse analysisB = objectMapper.readValue(analyzeBJson, BriefAnalysisResponse.class);
        assertThat(analysisB.originalRequest()).isEqualTo(projectBRequest);

        String guidanceBJson = mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(analysisB, prefsA))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        TechGuidanceResponse guidanceB = objectMapper.readValue(guidanceBJson, TechGuidanceResponse.class);
        assertThat(guidanceB.paymentGuidance() == null || !guidanceB.paymentGuidance().applicable()).isTrue();

        List<SelectedCategoryTech> selectedTechB = new ArrayList<>();
        for (CategoryRecommendation rec : guidanceB.recommendations()) {
            selectedTechB.add(new SelectedCategoryTech(
                    rec.category(),
                    TechSelectionSource.RECOMMENDED,
                    rec.recommendedChoice(),
                    false,
                    null
            ));
        }

        String blueprintBJson = mockMvc.perform(post("/api/v1/briefs/blueprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DevelopmentBlueprintRequest(
                                analysisB,
                                prefsA,
                                selectedTechB,
                                null
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        DevelopmentBlueprintResponse blueprintB = objectMapper.readValue(blueprintBJson, DevelopmentBlueprintResponse.class);
        assertThat(blueprintB.blueprintSummary()).doesNotContain("E-commerce");
        assertThat(blueprintB.architecture().layerTechnologies().values().stream().noneMatch(v -> v.contains("Razorpay"))).isTrue();
    }

    private static List<QuestionnaireAnswer> buildAnswers(Questionnaire questionnaire) {
        List<QuestionnaireAnswer> answers = new ArrayList<>();
        for (int i = 0; i < questionnaire.questions().size(); i++) {
            QuestionnaireQuestion q = questionnaire.questions().get(i);
            if (i == 0) {
                answers.add(buildClientApprovedAnswer(q));
            } else {
                answers.add(new QuestionnaireAnswer(
                        q.id(),
                        q.inputType(),
                        q.allowSkip() ? AnswerStatus.SKIPPED : AnswerStatus.NOT_SURE,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        DecisionRespondentRole.DEVELOPER,
                        false
                ));
            }
        }
        return answers;
    }

    private static QuestionnaireAnswer buildClientApprovedAnswer(QuestionnaireQuestion q) {
        QuestionInputType type = q.inputType();
        return switch (type) {
            case SINGLE_CHOICE -> new QuestionnaireAnswer(
                    q.id(),
                    type,
                    AnswerStatus.ANSWERED,
                    List.of(q.options().get(0).id()),
                    null,
                    null,
                    null,
                    null,
                    null,
                    DecisionRespondentRole.CLIENT,
                    true
            );
            case MULTIPLE_CHOICE -> new QuestionnaireAnswer(
                    q.id(),
                    type,
                    AnswerStatus.ANSWERED,
                    List.of(q.options().get(0).id()),
                    null,
                    null,
                    null,
                    null,
                    null,
                    DecisionRespondentRole.CLIENT,
                    true
            );
            case TEXT -> new QuestionnaireAnswer(
                    q.id(),
                    type,
                    AnswerStatus.ANSWERED,
                    List.of(),
                    "Clean minimalist layout with clear product photography",
                    null,
                    null,
                    null,
                    null,
                    DecisionRespondentRole.CLIENT,
                    true
            );
            case NUMBER -> new QuestionnaireAnswer(
                    q.id(),
                    type,
                    AnswerStatus.ANSWERED,
                    List.of(),
                    null,
                    new BigDecimal("500"),
                    null,
                    null,
                    null,
                    DecisionRespondentRole.CLIENT,
                    true
            );
            case DATE -> new QuestionnaireAnswer(
                    q.id(),
                    type,
                    AnswerStatus.ANSWERED,
                    List.of(),
                    null,
                    null,
                    LocalDate.of(2026, 8, 1),
                    null,
                    null,
                    DecisionRespondentRole.CLIENT,
                    true
            );
        };
    }
}
