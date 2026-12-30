package com.briefready.api.health;

import com.briefready.ai.AiProvider;
import com.briefready.ai.MockAiProvider;
import com.briefready.config.AppProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Exposes service liveness status for runtime and readiness checks.
 */
@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Service health and availability endpoints")
public class HealthController {

    private final AppProperties appProperties;
    private final ObjectProvider<AiProvider> aiProvider;

    public HealthController(AppProperties appProperties, ObjectProvider<AiProvider> aiProvider) {
        this.appProperties = appProperties;
        this.aiProvider = aiProvider;
    }

    @GetMapping
    @Operation(summary = "Check backend health", description = "Returns current service status and active AI mode")
    public ResponseEntity<HealthResponse> getHealth() {
        HealthResponse response = new HealthResponse(
                "UP",
                appProperties.name(),
                appProperties.version(),
                appProperties.environment(),
                Instant.now(),
                resolveAiMode()
        );
        return ResponseEntity.ok(response);
    }

    private String resolveAiMode() {
        AiProvider provider = aiProvider.getIfAvailable();
        if (provider == null) {
            return "UNKNOWN";
        }
        if (provider instanceof MockAiProvider) {
            return "DEMO";
        }
        String apiKey = appProperties.gemini() != null ? appProperties.gemini().apiKey() : null;
        return (apiKey != null && !apiKey.isBlank()) ? "LIVE" : "LIVE_UNCONFIGURED";
    }
}
