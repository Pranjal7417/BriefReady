package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for analyzing pasted client request text into a structured brief.
 */
public record AnalyzeRequest(
        @NotBlank(message = "originalRequest must not be blank")
        @Size(
                min = 10,
                max = 20000,
                message = "originalRequest must be between 10 and 20000 characters"
        )
        String originalRequest
) {
}
