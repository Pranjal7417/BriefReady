package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Viable alternative option paired with guidance explaining when it fits better than the primary choice.
 */
public record TechnologyAlternative(
        @NotBlank(message = "alternative name must not be blank")
        @Size(max = 120, message = "alternative name must not exceed 120 characters")
        String name,

        @NotBlank(message = "whenToChoose must not be blank")
        @Size(max = 300, message = "whenToChoose must not exceed 300 characters")
        String whenToChoose
) {
}
