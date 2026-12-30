package com.briefready.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Objects;

/**
 * Environment-driven application configuration bound under the {@code app} prefix.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotBlank String name,
        @NotBlank String version,
        @NotBlank String environment,
        List<String> corsAllowedOrigins,
        @Valid GeminiProperties gemini,
        @Valid RateLimitProperties rateLimit
) {
    @ConstructorBinding
    public AppProperties {
        corsAllowedOrigins = corsAllowedOrigins == null
                ? List.of()
                : corsAllowedOrigins.stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .map(origin -> origin.replaceAll("/+$", ""))
                        .filter(origin -> !origin.isBlank())
                        .toList();
        rateLimit = rateLimit == null ? RateLimitProperties.defaults() : rateLimit;
    }

    public AppProperties(
            String name,
            String version,
            String environment,
            List<String> corsAllowedOrigins,
            GeminiProperties gemini
    ) {
        this(name, version, environment, corsAllowedOrigins, gemini, RateLimitProperties.defaults());
    }

    /**
     * Externalized Gemini API settings; API key is supplied via environment variables only
     * and masked in {@link #toString()}.
     */
    public record GeminiProperties(
            @NotBlank String baseUrl,
            @NotBlank String model,
            String apiKey,
            @Positive @Max(60) int connectTimeoutSeconds,
            @Positive @Max(120) int readTimeoutSeconds
    ) {
        @Override
        public String toString() {
            String maskedKey = (apiKey == null || apiKey.isBlank()) ? "<unset>" : "[REDACTED]";
            return "GeminiProperties[baseUrl=" + baseUrl
                    + ", model=" + model
                    + ", apiKey=" + maskedKey
                    + ", connectTimeoutSeconds=" + connectTimeoutSeconds
                    + ", readTimeoutSeconds=" + readTimeoutSeconds + "]";
        }
    }

    /**
     * Per-client per-minute quota controls protecting AI-backed endpoints and general API endpoints.
     */
    public record RateLimitProperties(
            boolean enabled,
            @Positive @Max(6000) int aiRequestsPerMinute,
            @Positive @Max(20000) int apiRequestsPerMinute
    ) {
        public static RateLimitProperties defaults() {
            return new RateLimitProperties(true, 60, 240);
        }
    }
}
