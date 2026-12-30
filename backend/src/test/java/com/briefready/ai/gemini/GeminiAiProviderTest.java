package com.briefready.ai.gemini;

import com.briefready.ai.AiProvider;
import com.briefready.ai.AiProviderException;
import com.briefready.ai.MockAiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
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
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiAiProviderTest {

    private static final String TEST_API_KEY = "test-secret-key-value";
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String MODEL = "gemini-2.5-flash";
    private static final String EXPECTED_URL = BASE_URL + "/models/" + MODEL + ":generateContent";

    private static ValidatorFactory validatorFactory;
    private static Validator validator;
    private static ObjectMapper objectMapper;

    private MockRestServiceServer mockServer;
    private GeminiAiProvider provider;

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
        provider = new GeminiAiProvider(
                builder.build(),
                buildProperties(TEST_API_KEY),
                objectMapper,
                validator
        );
    }

    @Test
    void sendsStructuredRequestAndParsesValidBriefResponse() throws Exception {
        String exampleResponseJson = objectMapper.writeValueAsString(
                objectMapper.readTree(
                        Path.of("..", "docs", "examples", "analyze-response.example.json").toFile()
                )
        );
        String geminiEnvelope = objectMapper.writeValueAsString(
                java.util.Map.of(
                        "candidates", List.of(
                                java.util.Map.of(
                                        "content", java.util.Map.of(
                                                "parts", List.of(java.util.Map.of("text", exampleResponseJson))
                                        )
                                )
                        )
                )
        );

        mockServer.expect(requestTo(EXPECTED_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.type").value("OBJECT"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").exists())
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        AnalyzeRequest request = new AnalyzeRequest(
                "Build a client portal MVP in 4 weeks with role-based login."
        );

        BriefAnalysisResponse result = provider.analyze(request);

        mockServer.verify();
        assertThat(result.originalRequest()).isEqualTo(request.originalRequest());
        assertThat(result.confirmedRequirements()).hasSize(3);
        assertThat(result.clarificationQuestions()).hasSize(3);
        assertThat(result.readinessAssessment().deliverables()).isNotNull();
    }

    @Test
    void failsFastWhenApiKeyIsMissing() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiAiProvider unconfigured = new GeminiAiProvider(
                builder.build(),
                buildProperties(""),
                objectMapper,
                validator
        );

        assertThatThrownBy(() -> unconfigured.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .hasMessage("Gemini API key is not configured")
                .extracting(ex -> ((AiProviderException) ex).isRetryable())
                .isEqualTo(false);

        server.verify();
    }

    @Test
    void mapsRateLimitToRetryableExceptionWithoutExposingApiKey() {
        mockServer.expect(requestTo(EXPECTED_URL))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"quota exceeded\"}"));

        assertThatThrownBy(() -> provider.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> {
                    AiProviderException providerEx = (AiProviderException) ex;
                    assertThat(providerEx.isRetryable()).isTrue();
                    assertThat(providerEx.getMessage()).contains("429").doesNotContain(TEST_API_KEY);
                });

        mockServer.verify();
    }

    @Test
    void mapsClientErrorToNonRetryableExceptionWithoutExposingApiKey() {
        mockServer.expect(requestTo(EXPECTED_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid api key\"}"));

        assertThatThrownBy(() -> provider.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> {
                    AiProviderException providerEx = (AiProviderException) ex;
                    assertThat(providerEx.isRetryable()).isFalse();
                    assertThat(providerEx.getMessage()).contains("401").doesNotContain(TEST_API_KEY);
                });

        mockServer.verify();
    }

    @Test
    void mapsTimeoutToRetryableException() {
        mockServer.expect(requestTo(EXPECTED_URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
                });

        assertThatThrownBy(() -> provider.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> {
                    AiProviderException providerEx = (AiProviderException) ex;
                    assertThat(providerEx.isRetryable()).isTrue();
                    assertThat(providerEx.getCause()).isInstanceOf(ResourceAccessException.class);
                });

        mockServer.verify();
    }

    @Test
    void rejectsMalformedJsonCandidateFromGemini() {
        String invalidEnvelope = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "{not-valid-json" }
                        ]
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(requestTo(EXPECTED_URL))
                .andRespond(withSuccess(invalidEnvelope, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("malformed JSON")
                .extracting(ex -> ((AiProviderException) ex).isRetryable())
                .isEqualTo(false);

        mockServer.verify();
    }

    @Test
    void coexistsWithMockAiProviderAcrossSpringProfiles() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(MockAiProvider.class, GeminiAiProvider.class)
                .withBean(RestClient.class, () -> RestClient.builder().build())
                .withBean(AppProperties.class, () -> buildProperties(TEST_API_KEY))
                .withBean(ObjectMapper.class, () -> objectMapper)
                .withBean(Validator.class, () -> validator);

        runner.withPropertyValues("spring.profiles.active=dev")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(AiProvider.class);
                    assertThat(ctx.getBean(AiProvider.class)).isInstanceOf(MockAiProvider.class);
                });

        runner.withPropertyValues("spring.profiles.active=test")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(AiProvider.class);
                    assertThat(ctx.getBean(AiProvider.class)).isInstanceOf(MockAiProvider.class);
                });

        runner.withPropertyValues("spring.profiles.active=prod")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(AiProvider.class);
                    assertThat(ctx.getBean(AiProvider.class)).isInstanceOf(GeminiAiProvider.class);
                });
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
