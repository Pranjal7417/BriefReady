package com.briefready.api.brief.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Target development timeline constraint supplied by the developer or engineering team.
 */
public record DevelopmentTimeline(
        @NotNull(message = "durationDays must not be null")
        @Min(value = 1, message = "durationDays must be at least 1 day")
        @Max(value = 1825, message = "durationDays must not exceed 1825 days")
        Integer durationDays,

        @NotBlank(message = "timeline summary must not be blank")
        @Size(max = 120, message = "timeline summary must not exceed 120 characters")
        String summary,

        boolean fixedDeadline
) {
}
