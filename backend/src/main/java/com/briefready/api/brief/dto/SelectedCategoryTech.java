package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Single category technology choice submitted by a developer, supporting recommended,
 * alternative, or custom technologies plus explicit user approval status.
 */
public record SelectedCategoryTech(
        @NotNull(message = "category must not be null")
        TechGuidanceCategory category,

        @NotNull(message = "selectionSource must not be null")
        TechSelectionSource selectionSource,

        @NotBlank(message = "technologyName must not be blank")
        @Size(max = 160, message = "technologyName must not exceed 160 characters")
        String technologyName,

        boolean userApproved,

        @Size(max = 500, message = "rationaleNote must not exceed 500 characters")
        String rationaleNote
) {
}
