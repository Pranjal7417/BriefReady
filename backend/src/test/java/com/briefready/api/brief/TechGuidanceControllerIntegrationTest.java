package com.briefready.api.brief;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechExplanationRequest;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechnologyAlternative;
import com.briefready.api.brief.dto.CategoryRecommendation;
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
class TechGuidanceControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void guidanceEndpointReturnsAllSixDomainsWithAlternativesAndDocumentsOpenApiPath() throws Exception {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days. Do not include mobile apps.",
                List.of(new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed.")),
                List.of(),
                List.of(),
                List.of(new EvidenceItem("EV-1", "e-commerce website", true, 15, 33, List.of("REQ-1"))),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief("E-commerce MVP", "Overview", List.of("E-commerce website"), List.of("Native mobile apps"), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript"),
                BudgetTier.LOW,
                new BigDecimal("0"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day MVP", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(brief, prefs))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.advisoryDisclaimer", containsString("separate from client-confirmed requirements")))
                .andExpect(jsonPath("$.recommendations.length()").value(6))
                .andExpect(jsonPath("$.recommendations[0].category").value("FRONTEND"))
                .andExpect(jsonPath("$.recommendations[1].category").value("BACKEND"))
                .andExpect(jsonPath("$.recommendations[2].category").value("DATABASE"))
                .andExpect(jsonPath("$.recommendations[3].category").value("SECURITY"))
                .andExpect(jsonPath("$.recommendations[4].category").value("TESTING"))
                .andExpect(jsonPath("$.recommendations[5].category").value("DEPLOYMENT"))
                .andExpect(jsonPath("$.recommendations[0].alternatives").isNotEmpty())
                .andExpect(jsonPath("$.technologyExplanations").isNotEmpty())
                .andExpect(jsonPath("$.technologyExplanations[0].whatItIs").isNotEmpty())
                .andExpect(jsonPath("$.technologyExplanations[0].beginnerExplanation").isNotEmpty())
                .andExpect(jsonPath("$.paymentGuidance.applicable").value(true))
                .andExpect(jsonPath("$.paymentGuidance.options[?(@.name == 'Razorpay')].officialDocsUrl").isNotEmpty())
                .andExpect(jsonPath("$.paymentGuidance.options[?(@.name == 'Cashfree Payments')].officialDocsUrl").isNotEmpty())
                .andExpect(jsonPath("$.paymentGuidance.options[?(@.name == 'Stripe')].officialDocsUrl").isNotEmpty())
                .andExpect(jsonPath("$.paymentGuidance.options[?(@.name == 'PayPal')].officialDocsUrl").isNotEmpty())
                .andExpect(jsonPath("$.unnecessaryTechnologiesAvoided").isNotEmpty());

        mockMvc.perform(post("/api/v1/briefs/guidance/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(brief, prefs))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicable").value(true))
                .andExpect(jsonPath("$.options.length()").value(6));

        BriefAnalysisResponse nonPaymentBrief = new BriefAnalysisResponse(
                "Build an internal HR onboarding checklist web portal, no payments.",
                List.of(new Requirement("REQ-1", "Project Type", "Internal HR onboarding portal", RequirementClassification.CONFIRMED, "internal HR onboarding checklist", "Confirmed.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Onboarding checklist view", "onboarding checklist", true, false)),
                List.of(),
                new DraftBrief("HR Portal", "Internal HR portal", List.of("Onboarding checklist"), List.of("No payments"), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(nonPaymentBrief, prefs))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentGuidance").doesNotExist());

        String guidanceJson = mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(brief, prefs))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        TechGuidanceResponse generatedGuidance = objectMapper.readValue(guidanceJson, TechGuidanceResponse.class);

        TechStackSelectionRequest incompatibleRequest = new TechStackSelectionRequest(
                brief,
                prefs,
                generatedGuidance,
                List.of(
                        new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.CUSTOM, "Java 21 + Spring Boot", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.CUSTOM, "SQLite", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.CUSTOM, "Pytest", true, null),
                        new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.CUSTOM, "Kubernetes cluster", true, null)
                ),
                null
        );

        mockMvc.perform(post("/api/v1/briefs/guidance/validate-stack")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incompatibleRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatible").value(false))
                .andExpect(jsonPath("$.compatibilityIssues.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.aiRecommendations.length()").value(6))
                .andExpect(jsonPath("$.userApprovedTechnicalDecisions.length()").value(4))
                .andExpect(jsonPath("$.boundaryNotice", containsString("strictly separated")));

        TechExplanationRequest explainRequest = new TechExplanationRequest(
                brief,
                prefs,
                List.of(
                        new CategoryRecommendation(
                                TechGuidanceCategory.FRONTEND,
                                "React + Tailwind CSS",
                                "Clean storefront screens.",
                                List.of(new TechnologyAlternative("Vue 3", "Template alternative")),
                                List.of("Micro-frontends"),
                                List.of("REQ-1: E-commerce website")
                        )
                )
        );

        mockMvc.perform(post("/api/v1/briefs/guidance/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(explainRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.explanations.length()").value(2))
                .andExpect(jsonPath("$.explanations[0].name").value("React"))
                .andExpect(jsonPath("$.explanations[0].category").value("FRONTEND"))
                .andExpect(jsonPath("$.explanations[0].advantages").isNotEmpty())
                .andExpect(jsonPath("$.explanations[0].limitations").isNotEmpty())
                .andExpect(jsonPath("$.explanations[1].name").value("Tailwind CSS"));

        DeveloperPreferences invalidPrefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of(),
                BudgetTier.LOW,
                null,
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15 days", true),
                AiCodingTool.OTHER,
                "",
                null
        );

        mockMvc.perform(post("/api/v1/briefs/guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TechGuidanceRequest(brief, invalidPrefs))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors['developerPreferences.preferredLanguages']").exists())
                .andExpect(jsonPath("$.validationErrors['developerPreferences.customAiToolValid']").exists());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/guidance'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/guidance/explain'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/guidance/payments'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/guidance/validate-stack'].post").exists());
    }
}
