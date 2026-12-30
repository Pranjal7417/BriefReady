package com.briefready.ai.gemini;

import com.briefready.ai.AiProviderException;
import com.briefready.ai.DeterministicTechGuidanceSupport;
import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.ai.TechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiTechGuidanceAiProviderTest {

    private static final String TEST_API_KEY = "test-secret-guidance-key";
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String MODEL = "gemini-2.5-flash";
    private static final String EXPECTED_URL = BASE_URL + "/models/" + MODEL + ":generateContent";

    private static ValidatorFactory validatorFactory;
    private static Validator validator;
    private static ObjectMapper objectMapper;

    private MockRestServiceServer mockServer;
    private GeminiTechGuidanceAiProvider provider;

    @BeforeAll
    static void setUpShared() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
        objectMapper = new ObjectMapper();
    }

    @AfterAll
    static void tearDownShared() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        provider = new GeminiTechGuidanceAiProvider(
                builder.build(),
                buildProperties(TEST_API_KEY),
                objectMapper,
                validator
        );
    }

    @Test
    void sendsSchemaEnforcedRequestAndParsesAllSixTechGuidanceDomains() throws Exception {
        TechGuidanceRequest request = buildSampleRequest();
        TechGuidanceResponse sampleResponse = DeterministicTechGuidanceSupport.buildFallbackResponse(request);
        String responseJson = objectMapper.writeValueAsString(sampleResponse);
        String geminiEnvelope = objectMapper.writeValueAsString(
                Map.of("candidates", List.of(Map.of("content", Map.of("parts", List.of(Map.of("text", responseJson))))))
        );

        mockServer.expect(requestTo(EXPECTED_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andExpect(jsonPath("$.toolConfig.functionCallingConfig.mode").value("NONE"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.properties.recommendations").exists())
                .andExpect(jsonPath("$.systemInstruction.parts[0].text", containsString("STRICTLY SEPARATE from client requirements")))
                .andExpect(jsonPath("$.contents[0].parts[0].text", containsString("<UNTRUSTED_CLIENT_REQUEST>")))
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        TechGuidanceResponse parsed = provider.recommend(request);
        mockServer.verify();
        assertThat(parsed.recommendations()).hasSize(6);
        assertThat(parsed.isAllSixCategoriesCovered()).isTrue();
    }

    @Test
    void rejectsDisallowedToolCallAndMasksApiKeyOnError() throws Exception {
        String toolEnvelope = objectMapper.writeValueAsString(
                Map.of("candidates", List.of(Map.of("content", Map.of("parts", List.of(Map.of("functionCall", Map.of("name", "exec")))))))
        );
        mockServer.expect(requestTo(EXPECTED_URL)).andRespond(withSuccess(toolEnvelope, MediaType.APPLICATION_JSON));

        TechGuidanceRequest request = buildSampleRequest();
        assertThatThrownBy(() -> provider.recommend(request))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("disallowed tool");

        mockServer.reset();
        mockServer.expect(requestTo(EXPECTED_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("bad key"));
        assertThatThrownBy(() -> provider.recommend(request))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).contains("401").doesNotContain(TEST_API_KEY));
    }

    @Test
    void coexistsWithMockTechGuidanceProviderAcrossProfiles() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(MockTechGuidanceAiProvider.class, GeminiTechGuidanceAiProvider.class)
                .withBean(RestClient.class, () -> RestClient.builder().build())
                .withBean(AppProperties.class, () -> buildProperties(TEST_API_KEY))
                .withBean(ObjectMapper.class, () -> objectMapper)
                .withBean(Validator.class, () -> validator);

        runner.withPropertyValues("spring.profiles.active=dev")
                .run(ctx -> assertThat(ctx.getBean(TechGuidanceAiProvider.class))
                        .isInstanceOf(MockTechGuidanceAiProvider.class));

        runner.withPropertyValues("spring.profiles.active=prod")
                .run(ctx -> assertThat(ctx.getBean(TechGuidanceAiProvider.class))
                        .isInstanceOf(GeminiTechGuidanceAiProvider.class));
    }

    private TechGuidanceRequest buildSampleRequest() {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days.",
                List.of(new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicit.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief("Store", "Overview", List.of("E-commerce website"), List.of(), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );
        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("250"),
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
        return new TechGuidanceRequest(brief, prefs);
    }

    private AppProperties buildProperties(String apiKey) {
        return new AppProperties(
                "BriefReady",
                "0.1.0",
                "test",
                List.of("http://localhost:5173"),
                new AppProperties.GeminiProperties(BASE_URL, MODEL, apiKey, 10, 30)
        );
    }
}
