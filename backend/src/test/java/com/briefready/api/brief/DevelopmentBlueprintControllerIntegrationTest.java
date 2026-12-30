package com.briefready.api.brief;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DevelopmentBlueprintControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void blueprintEndpointGeneratesStructuredBlueprintAndDocumentsOpenApiPath() throws Exception {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days. Do not include mobile apps.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Unclear.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Launch sign-off rules", RequirementClassification.MISSING, null, "Missing.")
                ),
                List.of(),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief("E-commerce MVP", "Overview", List.of("E-commerce website"), List.of("Native mobile apps"), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("250"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        DevelopmentBlueprintRequest request = new DevelopmentBlueprintRequest(
                brief,
                prefs,
                List.of(
                        new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Input Validation", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
                ),
                "Stripe"
        );

        mockMvc.perform(post("/api/v1/briefs/blueprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectTitle").value("E-commerce MVP"))
                .andExpect(jsonPath("$.architecture.style").isNotEmpty())
                .andExpect(jsonPath("$.architecture.outOfScopeGuardrails[0]").value("Native mobile apps"))
                .andExpect(jsonPath("$.modules").isNotEmpty())
                .andExpect(jsonPath("$.workflows").isNotEmpty())
                .andExpect(jsonPath("$.dataRequirements.storageMode").value("Managed PostgreSQL"))
                .andExpect(jsonPath("$.security.baselineControls").isNotEmpty())
                .andExpect(jsonPath("$.testing.testPlans").isNotEmpty())
                .andExpect(jsonPath("$.unresolvedDecisions[?(@.sourceId == 'REQ-1-MOD')]").isNotEmpty())
                .andExpect(jsonPath("$.unresolvedDecisions[?(@.sourceId == 'REQ-M1')]").isNotEmpty())
                .andExpect(jsonPath("$.provenanceBoundaryNote", containsString("MUST NOT be invented")));

        DevelopmentBlueprintRequest invalid = new DevelopmentBlueprintRequest(brief, prefs, List.of(), null);
        mockMvc.perform(post("/api/v1/briefs/blueprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.selectedTechnologies").exists());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/blueprint'].post").exists());
    }

    @Test
    void promptEndpointGeneratesCopyablePromptFromBlueprintAndDocumentsOpenApiPath() throws Exception {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days. Do not include mobile apps.",
                List.of(new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed.")),
                List.of(new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Unclear.")),
                List.of(new Requirement("REQ-M1", "Acceptance Criteria", "Launch sign-off rules", RequirementClassification.MISSING, null, "Missing.")),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-UNCONF", "Unconfirmed loyalty widget", null, false, false)
                ),
                List.of(),
                new DraftBrief("E-commerce MVP", "Overview", List.of("E-commerce website"), List.of("Native mobile apps"), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("250"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        DevelopmentBlueprintRequest blueprintReq = new DevelopmentBlueprintRequest(
                brief,
                prefs,
                List.of(
                        new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Input Validation", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
                ),
                null
        );

        String blueprintJson = mockMvc.perform(post("/api/v1/briefs/blueprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blueprintReq)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        DevelopmentBlueprintResponse blueprint = objectMapper.readValue(blueprintJson, DevelopmentBlueprintResponse.class);

        CodingPromptRequest promptRequest = new CodingPromptRequest(
                brief,
                prefs,
                blueprint,
                PromptTargetMode.FULL_MVP,
                null
        );

        mockMvc.perform(post("/api/v1/briefs/prompt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(promptRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetAiTool").value("CURSOR"))
                .andExpect(jsonPath("$.promptMarkdown", containsString("## Verified Client Requirements")))
                .andExpect(jsonPath("$.promptMarkdown", containsString("## Unresolved Decisions")))
                .andExpect(jsonPath("$.excludedUnapprovedItems[?(@ =~ /.*loyalty widget.*/)]").isNotEmpty())
                .andExpect(jsonPath("$.labeledUnresolvedDecisions").isNotEmpty())
                .andExpect(jsonPath("$.readinessWarning").isNotEmpty());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/prompt'].post").exists());

        com.briefready.api.brief.dto.PhasedPromptRequest phasedReq = new com.briefready.api.brief.dto.PhasedPromptRequest(
                brief,
                prefs,
                blueprint,
                1600
        );

        mockMvc.perform(post("/api/v1/briefs/prompts/phased")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(phasedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prompts.length()").value(5))
                .andExpect(jsonPath("$.prompts[0].phaseId").value("PHASE-1"))
                .andExpect(jsonPath("$.prompts[0].stopInstruction", containsString("STOP")))
                .andExpect(jsonPath("$.prompts[3].dependsOnPhaseIds[1]").value("PHASE-3"))
                .andExpect(jsonPath("$.sharedContextDigest").isNotEmpty());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/prompts/phased'].post").exists());

        CustomizedPromptRequest customizedMaster = new CustomizedPromptRequest(
                brief,
                prefs,
                blueprint,
                PromptDeliveryMode.MASTER,
                PromptTargetMode.MASTER,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/briefs/prompts/customized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customizedMaster)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryMode").value("MASTER"))
                .andExpect(jsonPath("$.toolProfile.tool").value("CURSOR"))
                .andExpect(jsonPath("$.toolProfile.doNotAssumeCapabilities").isNotEmpty())
                .andExpect(jsonPath("$.masterPrompt.promptMarkdown", containsString("Capability Boundary:")))
                .andExpect(jsonPath("$.phaseWisePrompts").doesNotExist());

        CustomizedPromptRequest customizedPhased = new CustomizedPromptRequest(
                brief,
                prefs,
                blueprint,
                PromptDeliveryMode.PHASE_WISE,
                null,
                1500,
                null
        );

        mockMvc.perform(post("/api/v1/briefs/prompts/customized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customizedPhased)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryMode").value("PHASE_WISE"))
                .andExpect(jsonPath("$.phaseWisePrompts.prompts.length()").value(5))
                .andExpect(jsonPath("$.masterPrompt").doesNotExist());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/prompts/customized'].post").exists());
    }
}
