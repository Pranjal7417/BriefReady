package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Testing strategy and acceptance readiness checks derived strictly from confirmed brief criteria.
 */
public record BlueprintTestingSpec(
        @NotBlank(message = "selectedTestingApproach must not be blank")
        String selectedTestingApproach,

        @NotEmpty(message = "testPlans must not be empty")
        List<@Valid BlueprintTestPlanItem> testPlans,

        @NotNull(message = "acceptanceChecks must not be null")
        List<@NotBlank String> acceptanceChecks
) {
    public BlueprintTestingSpec {
        testPlans = testPlans == null ? List.of() : List.copyOf(testPlans);
        acceptanceChecks = acceptanceChecks == null ? List.of() : List.copyOf(acceptanceChecks);
    }
}
