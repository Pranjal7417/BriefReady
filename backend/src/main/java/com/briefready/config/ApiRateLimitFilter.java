package com.briefready.config;

import com.briefready.api.error.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-client per-minute rate limiter protecting AI-backed endpoints and Gemini API quota
 * alongside general {@code /api/v1/briefs/**} routes.
 */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_BUCKETS = 4096;
    private static final Set<String> AI_QUOTA_PATHS = Set.of(
            "/api/v1/briefs/analyze",
            "/api/v1/briefs/questionnaire",
            "/api/v1/briefs/guidance",
            "/api/v1/briefs/guidance/explain"
    );

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public ApiRateLimitFilter(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        AppProperties.RateLimitProperties policy = appProperties.rateLimit();
        if (policy == null || !policy.enabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/v1/briefs")) {
            filterChain.doFilter(request, response);
            return;
        }

        boolean aiEndpoint = AI_QUOTA_PATHS.contains(path);
        int limit = aiEndpoint ? policy.aiRequestsPerMinute() : policy.apiRequestsPerMinute();
        String clientKey = resolveClientKey(request) + ":" + (aiEndpoint ? "ai" : "api");

        long now = System.currentTimeMillis();
        if (counters.size() > MAX_TRACKED_BUCKETS) {
            pruneExpired(now);
        }

        WindowCounter counter = counters.compute(clientKey, (k, existing) -> {
            if (existing == null || now - existing.windowStartMs >= WINDOW_MILLIS) {
                return new WindowCounter(now, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });

        int currentCount = counter.count.get();
        int remaining = Math.max(0, limit - currentCount);
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (currentCount > limit) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", "60");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ApiErrorResponse errorBody = ApiErrorResponse.of(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    aiEndpoint
                            ? "AI request quota limit exceeded for this client. Please retry in 60 seconds."
                            : "API rate limit exceeded for this client. Please retry in 60 seconds.",
                    path
            );
            objectMapper.writeValue(response.getWriter(), errorBody);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int commaIdx = forwarded.indexOf(',');
            String first = (commaIdx >= 0 ? forwarded.substring(0, commaIdx) : forwarded).trim();
            if (!first.isEmpty() && first.length() <= 64) {
                return first;
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr != null && !remoteAddr.isBlank() ? remoteAddr : "unknown";
    }

    private void pruneExpired(long now) {
        Iterator<Map.Entry<String, WindowCounter>> it = counters.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().windowStartMs >= WINDOW_MILLIS) {
                it.remove();
            }
        }
    }

    private record WindowCounter(long windowStartMs, AtomicInteger count) {
    }
}
