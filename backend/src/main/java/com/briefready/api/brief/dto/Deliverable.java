package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Actionable deliverable item included in the brief checklist.
 */
public record Deliverable(
        @NotBlank(message = "deliverable id must not be blank")
        String id,

        @NotBlank(message = "deliverable description must not be blank")
        String description,

        String source,

        boolean confirmed,

        boolean userAdded
) {
}
