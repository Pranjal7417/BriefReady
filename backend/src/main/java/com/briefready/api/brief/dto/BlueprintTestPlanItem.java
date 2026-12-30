package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Testing plan group targeting verified functional flows using the selected testing stack.
 */
public record BlueprintTestPlanItem(
        @NotBlank(message = "suiteName must not be blank")
        String suiteName,

        @NotBlank(message = "targetLayer must not be blank")
        String targetLayer,

        @NotEmpty(message = "focusAreas must not be empty")
        List<@NotBlank String> focusAreas
) {
    public BlueprintTestPlanItem {
        focusAreas = focusAreas == null ? List.of() : List.copyOf(focusAreas);
    }
}
