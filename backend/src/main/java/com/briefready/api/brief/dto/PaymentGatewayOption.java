package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Context-aware advisory summary for an individual payment gateway option, comparing use cases,
 * integration complexity, geographic fit, and official documentation links without fabricating
 * pricing figures or guaranteed regional availability.
 */
public record PaymentGatewayOption(
        @NotBlank(message = "payment option id must not be blank")
        String id,

        @NotBlank(message = "payment option name must not be blank")
        @Size(max = 120, message = "payment option name must not exceed 120 characters")
        String name,

        @NotBlank(message = "payment option overview must not be blank")
        @Size(max = 400, message = "overview must not exceed 400 characters")
        String overview,

        @NotEmpty(message = "idealUseCases must contain at least one use case")
        List<@NotBlank(message = "use case must not be blank") String> idealUseCases,

        @NotNull(message = "integrationComplexity must not be null")
        IntegrationComplexity integrationComplexity,

        @NotBlank(message = "integrationSummary must not be blank")
        @Size(max = 500, message = "integrationSummary must not exceed 500 characters")
        String integrationSummary,

        @NotBlank(message = "geographicConsiderations must not be blank")
        @Size(max = 500, message = "geographicConsiderations must not exceed 500 characters")
        String geographicConsiderations,

        @NotBlank(message = "pricingAndAvailabilityNote must not be blank")
        String pricingAndAvailabilityNote,

        @NotBlank(message = "officialDocsUrl must not be blank")
        @Size(max = 500, message = "officialDocsUrl must not exceed 500 characters")
        String officialDocsUrl
) {
    public PaymentGatewayOption {
        idealUseCases = idealUseCases == null ? null : List.copyOf(idealUseCases);
    }

    @JsonIgnore
    @AssertTrue(message = "officialDocsUrl must use https://")
    public boolean isOfficialDocsUrlSafe() {
        if (officialDocsUrl == null || officialDocsUrl.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(officialDocsUrl.trim());
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
