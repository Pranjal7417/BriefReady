package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Context-aware advisory payment gateway comparison surfaced strictly for payment-related projects.
 */
public record PaymentGuidance(
        boolean applicable,

        @NotBlank(message = "applicabilityReason must not be blank")
        String applicabilityReason,

        @NotBlank(message = "advisoryNote must not be blank")
        String advisoryNote,

        @NotNull(message = "options must not be null")
        List<@Valid PaymentGatewayOption> options,

        @NotNull(message = "comparisonSummary must not be null")
        List<@NotBlank(message = "comparison bullet must not be blank") String> comparisonSummary
) {
    public PaymentGuidance {
        options = options == null ? List.of() : List.copyOf(options);
        comparisonSummary = comparisonSummary == null ? List.of() : List.copyOf(comparisonSummary);
    }

    @JsonIgnore
    @AssertTrue(message = "payment options must be populated when applicable and empty when non-applicable")
    public boolean isApplicabilityConsistent() {
        return applicable ? !options.isEmpty() : options.isEmpty();
    }
}
