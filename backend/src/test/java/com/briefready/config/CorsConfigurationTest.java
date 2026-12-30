package com.briefready.config;

import com.briefready.api.error.GlobalExceptionHandler;
import com.briefready.api.health.HealthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import({GlobalExceptionHandler.class, WebConfig.class})
@EnableConfigurationProperties(AppProperties.class)
@TestPropertySource(properties = {
        "app.cors-allowed-origins=https://briefready.example.com/, https://*.vercel.app",
        "server.forward-headers-strategy=framework"
})
class CorsConfigurationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void allowsConfiguredHttpsOriginAndNormalizesTrailingSlash() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .header("Origin", "https://briefready.example.com"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://briefready.example.com"));
    }

    @Test
    void allowsPreflightForPatternOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/briefs/analyze")
                        .header("Origin", "https://preview-123.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://preview-123.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("POST")));
    }

    @Test
    void rejectsUnlistedOriginWithForbiddenStatus() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .header("Origin", "https://evil.example.net"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
