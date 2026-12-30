package com.briefready.ai.gemini;

import com.briefready.ai.AiProviderException;
import com.briefready.config.AppProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared Gemini {@code generateContent} HTTP transport, security hardening, and schema validation helper
 * reused across Gemini AI providers so untrusted data delimiting, disabled tools, timeouts, and secret
 * redaction remain uniform.
 */
final class GeminiGateway {

    private static final Logger log = LoggerFactory.getLogger(GeminiGateway.class);
    private static final String API_KEY_HEADER = "x-goog-api-key";
    private static final int MAX_INPUT_CHARS = 80_000;
    private static final int MAX_RESPONSE_CHARS = 100_000;
    static final String REQUEST_OPEN_TAG = "<UNTRUSTED_CLIENT_REQUEST>";
    static final String REQUEST_CLOSE_TAG = "</UNTRUSTED_CLIENT_REQUEST>";

    private final RestClient restClient;
    private final AppProperties.GeminiProperties geminiProperties;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    GeminiGateway(
            RestClient restClient,
            AppProperties.GeminiProperties geminiProperties,
            ObjectMapper objectMapper,
            Validator validator
    ) {
        this.restClient = restClient;
        this.geminiProperties = geminiProperties;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    <T> T generateStructured(
            String systemPrompt,
            String rawUntrustedContent,
            Map<String, Object> responseSchema,
            Class<T> responseType,
            String payloadLabel
    ) {
        String apiKey = geminiProperties.apiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiProviderException("Gemini API key is not configured", false);
        }
        if (rawUntrustedContent != null && rawUntrustedContent.length() > MAX_INPUT_CHARS) {
            throw new AiProviderException(
                    "Serialized " + payloadLabel + " context exceeded maximum allowed input size",
                    false
            );
        }

        String endpointUrl = buildGenerateContentUrl();
        Map<String, Object> payload = buildRequestPayload(systemPrompt, rawUntrustedContent, responseSchema);
        JsonNode rawResponse = executeRequest(endpointUrl, apiKey, payload);
        String jsonText = extractCandidateText(rawResponse);
        return parseAndValidateResponse(jsonText, responseType, payloadLabel);
    }

    String wrapUntrustedContent(String rawContent) {
        String safe = rawContent == null ? "" : rawContent;
        String neutralized = safe
                .replace(REQUEST_OPEN_TAG, "[UNTRUSTED_CLIENT_REQUEST]")
                .replace(REQUEST_CLOSE_TAG, "[/UNTRUSTED_CLIENT_REQUEST]");
        return REQUEST_OPEN_TAG + "\n" + neutralized + "\n" + REQUEST_CLOSE_TAG;
    }

    private String buildGenerateContentUrl() {
        String baseUrl = geminiProperties.baseUrl().replaceAll("/+$", "");
        return baseUrl + "/models/" + geminiProperties.model() + ":generateContent";
    }

    private Map<String, Object> buildRequestPayload(
            String systemPrompt,
            String rawUntrustedContent,
            Map<String, Object> responseSchema
    ) {
        String delimitedUserContent = wrapUntrustedContent(rawUntrustedContent);
        return Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", delimitedUserContent))
                        )
                ),
                "toolConfig", Map.of(
                        "functionCallingConfig", Map.of("mode", "NONE")
                ),
                "generationConfig", Map.of(
                        "temperature", 0.1,
                        "responseMimeType", MediaType.APPLICATION_JSON_VALUE,
                        "responseSchema", responseSchema
                )
        );
    }

    private JsonNode executeRequest(String endpointUrl, String apiKey, Map<String, Object> payload) {
        try {
            JsonNode response = restClient.post()
                    .uri(endpointUrl)
                    .header(API_KEY_HEADER, apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null) {
                throw new AiProviderException("Gemini API returned an empty response body", true);
            }
            return response;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            boolean retryable = status == 429 || status >= 500;
            log.warn("Gemini API returned HTTP status {} for model {}", status, geminiProperties.model());
            throw new AiProviderException(
                    "Gemini API request failed with HTTP status " + status,
                    retryable
            );
        } catch (ResourceAccessException ex) {
            log.warn("Gemini API connection/timeout failure for model {}: {}",
                    geminiProperties.model(), sanitizeLogMessage(ex.getMessage(), apiKey));
            throw new AiProviderException("Gemini API request timed out or failed to connect", true, ex);
        } catch (RestClientException ex) {
            log.warn("Gemini API client error for model {}: {}",
                    geminiProperties.model(), sanitizeLogMessage(ex.getMessage(), apiKey));
            throw new AiProviderException("Gemini API client error", false, ex);
        }
    }

    private String extractCandidateText(JsonNode root) {
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new AiProviderException("Gemini API response contained no candidates", false);
        }

        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new AiProviderException("Gemini API candidate contained no content parts", false);
        }

        for (JsonNode part : parts) {
            if (part.hasNonNull("functionCall") || part.hasNonNull("executableCode")) {
                throw new AiProviderException("Gemini API attempted disallowed tool or code execution output", false);
            }
        }

        String text = parts.get(0).path("text").asText(null);
        if (text == null || text.isBlank()) {
            throw new AiProviderException("Gemini API candidate returned empty text", false);
        }

        String cleaned = stripMarkdownCodeFence(text.trim());
        if (cleaned.length() > MAX_RESPONSE_CHARS) {
            throw new AiProviderException("Gemini API response exceeded maximum allowed payload size", false);
        }
        return cleaned;
    }

    private String stripMarkdownCodeFence(String text) {
        if (!text.startsWith("```")) {
            return text;
        }
        int firstNewline = text.indexOf('\n');
        int lastFence = text.lastIndexOf("```");
        if (firstNewline > 0 && lastFence > firstNewline) {
            return text.substring(firstNewline + 1, lastFence).trim();
        }
        return text;
    }

    private <T> T parseAndValidateResponse(String jsonText, Class<T> responseType, String payloadLabel) {
        T response;
        try {
            response = objectMapper.readValue(jsonText, responseType);
        } catch (JsonProcessingException ex) {
            throw new AiProviderException("Gemini returned malformed JSON " + payloadLabel + " payload", false, ex);
        }

        Set<ConstraintViolation<T>> violations = validator.validate(response);
        if (!violations.isEmpty()) {
            throw new AiProviderException(
                    "Gemini returned incomplete " + payloadLabel + " payload failing schema validation",
                    false
            );
        }
        return response;
    }

    private String sanitizeLogMessage(String message, String apiKey) {
        if (message == null) {
            return "unknown error";
        }
        String sanitized = apiKey != null && !apiKey.isBlank() ? message.replace(apiKey, "[REDACTED]") : message;
        return sanitized
                .replaceAll("AIza[0-9A-Za-z_-]{10,}", "[REDACTED]")
                .replaceAll("(?i)(x-goog-api-key|authorization|bearer|api[-_]?key|token)\\s*[=:]?\\s*[^\\s,;]+", "$1=[REDACTED]");
    }
}
