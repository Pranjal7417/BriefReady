package com.briefready.api.brief;

import com.briefready.ai.AiProviderException;
import com.briefready.analysis.BriefAnalysisService;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.error.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BriefController.class)
@Import({GlobalExceptionHandler.class, BriefControllerErrorHandlingTest.StubConfig.class})
class BriefControllerErrorHandlingTest {

    private static final String FAKE_SECRET = "AIza-fake-secret-do-not-leak";
    private static final AtomicReference<RuntimeException> NEXT_ERROR = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @TestConfiguration
    static class StubConfig {
        @Bean
        BriefAnalysisService briefAnalysisService() {
            return new BriefAnalysisService(request -> {
                RuntimeException error = NEXT_ERROR.get();
                if (error != null) {
                    throw error;
                }
                throw new IllegalStateException("Unexpected test invocation");
            });
        }
    }

    @Test
    void mapsRetryableAiProviderExceptionTo503WithoutLeakingInternalDetails() throws Exception {
        NEXT_ERROR.set(new AiProviderException("Upstream timeout with key=" + FAKE_SECRET, true));
        String body = objectMapper.writeValueAsString(new AnalyzeRequest("Valid client project request payload."));

        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message")
                        .value("AI analysis service is temporarily unavailable. Please try again shortly."))
                .andExpect(jsonPath("$.path").value("/api/v1/briefs/analyze"))
                .andExpect(content().string(not(containsString(FAKE_SECRET))));
    }

    @Test
    void mapsNonRetryableAiProviderExceptionTo502WithoutLeakingInternalDetails() throws Exception {
        NEXT_ERROR.set(new AiProviderException("Invalid upstream response with key=" + FAKE_SECRET, false));
        String body = objectMapper.writeValueAsString(new AnalyzeRequest("Valid client project request payload."));

        mockMvc.perform(post("/api/v1/briefs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("Bad Gateway"))
                .andExpect(jsonPath("$.message")
                        .value("Unable to complete AI analysis for this request."))
                .andExpect(jsonPath("$.path").value("/api/v1/briefs/analyze"))
                .andExpect(content().string(not(containsString(FAKE_SECRET))));
    }
}
