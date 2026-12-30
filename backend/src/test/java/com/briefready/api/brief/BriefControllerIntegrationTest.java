package com.briefready.api.brief;

import com.briefready.ai.AiProvider;
import com.briefready.ai.MockAiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BriefControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AiProvider aiProvider;

    @Test
    void usesMockAiProviderInTestProfile() throws Exception {
        assertThat(aiProvider).isInstanceOf(MockAiProvider.class);
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiMode").value("DEMO"));
    }

    @Test
    void analyzeEndpointReturnsStructuredBriefForValidRequest() throws Exception {
        String originalRequest = "We need a client onboarding portal built in 4 weeks with PDF invoice uploads and automated alerts.";
        String body = objectMapper.writeValueAsString(new AnalyzeRequest(originalRequest));

        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalRequest").value(originalRequest))
                .andExpect(jsonPath("$.confirmedRequirements[0].classification").value("CONFIRMED"))
                .andExpect(jsonPath("$.unclearRequirements[0].classification").value("UNCLEAR"))
                .andExpect(jsonPath("$.missingDecisions[0].classification").value("MISSING"))
                .andExpect(jsonPath("$.evidence[0].verified").value(true))
                .andExpect(jsonPath("$.evidence[0].startOffset").value(0))
                .andExpect(jsonPath("$.deliverables[0].confirmed").value(true))
                .andExpect(jsonPath("$.clarificationQuestions[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.draftBrief.title").value("Mock Project Brief (Development Sample)"))
                .andExpect(jsonPath("$.readinessAssessment.scope").value("READY"))
                .andExpect(jsonPath("$.readinessAssessment.deliverables").value("READY"))
                .andExpect(jsonPath("$.readinessAssessment.reasons.scope").isNotEmpty())
                .andExpect(jsonPath("$.readinessAssessment.reasons.acceptanceCriteria").isNotEmpty());
    }

    @Test
    void analyzeEndpointRejectsBlankRequestWithStandardValidationError() throws Exception {
        String body = objectMapper.writeValueAsString(new AnalyzeRequest("   "));

        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.path").value("/api/v1/briefs/analyze"))
                .andExpect(jsonPath("$.validationErrors.originalRequest").exists());
    }

    @Test
    void analyzeEndpointRejectsTooShortRequestWithStandardValidationError() throws Exception {
        String body = objectMapper.writeValueAsString(new AnalyzeRequest("Too short"));

        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.originalRequest")
                        .value("originalRequest must be between 10 and 20000 characters"));
    }

    @Test
    void analyzeEndpointRejectsMalformedJsonBody() throws Exception {
        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Malformed or incomplete request"))
                .andExpect(jsonPath("$.path").value("/api/v1/briefs/analyze"));
    }

    @Test
    void openApiSpecDocumentsAnalyzeEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/briefs/analyze'].post").exists());
    }
}
