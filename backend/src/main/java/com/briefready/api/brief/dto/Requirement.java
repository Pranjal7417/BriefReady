package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Represents a requirement or decision gap identified from the client request.
 */
public record Requirement(
        @NotBlank(message = "requirement id must not be blank")
        String id,

        @NotBlank(message = "requirement category must not be blank")
        String category,

        @NotBlank(message = "requirement description must not be blank")
        String description,

        @NotNull(message = "requirement classification must not be null")
        RequirementClassification classification,

        String evidence,

        @NotBlank(message = "requirement explanation must not be blank")
        String explanation
) {
}
