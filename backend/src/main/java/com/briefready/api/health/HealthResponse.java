package com.briefready.api.health;

import java.time.Instant;

/**
 * Standard response payload for the service health endpoint.
 */
public record HealthResponse(
        String status,
        String service,
        String version,
        String environment,
        Instant timestamp,
        String aiMode
) {
    public HealthResponse(
            String status,
            String service,
            String version,
            String environment,
            Instant timestamp
    ) {
        this(status, service, version, environment, timestamp, "UNKNOWN");
    }
}
