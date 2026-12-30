package com.briefready.api.brief.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Single bounded, dependency-aware implementation prompt targeting one small build phase
 * with explicit verification checks and a mandatory stop rule.
 */
public record SequentialDevelopmentPrompt(
        @Min(1)
        int sequenceNumber,

        @NotBlank(message = "phaseId must not be blank")
        String phaseId,

        @NotBlank(message = "phaseTitle must not be blank")
        String phaseTitle,

        @NotNull(message = "dependsOnPhaseIds must not be null")
        List<@NotBlank String> dependsOnPhaseIds,

        @NotBlank(message = "phaseObjective must not be blank")
        String phaseObjective,

        @NotEmpty(message = "implementationScope must not be empty")
        List<@NotBlank String> implementationScope,

        @NotEmpty(message = "requiredTechnologies must not be empty")
        List<@NotBlank String> requiredTechnologies,

        @NotEmpty(message = "verificationSteps must not be empty")
        List<@NotBlank String> verificationSteps,

        @NotBlank(message = "stopInstruction must not be blank")
        String stopInstruction,

        @NotBlank(message = "promptText must not be blank")
        String promptText,

        boolean blocked,

        @NotNull(message = "blockingReasons must not be null")
        List<@NotBlank String> blockingReasons
) {
    public SequentialDevelopmentPrompt {
        dependsOnPhaseIds = dependsOnPhaseIds == null ? List.of() : List.copyOf(dependsOnPhaseIds);
        implementationScope = implementationScope == null ? List.of() : List.copyOf(implementationScope);
        requiredTechnologies = requiredTechnologies == null ? List.of() : List.copyOf(requiredTechnologies);
        verificationSteps = verificationSteps == null ? List.of() : List.copyOf(verificationSteps);
        blockingReasons = blockingReasons == null ? List.of() : List.copyOf(blockingReasons);
    }

    public SequentialDevelopmentPrompt(
            int sequenceNumber,
            String phaseId,
            String phaseTitle,
            List<String> dependsOnPhaseIds,
            String phaseObjective,
            List<String> implementationScope,
            List<String> requiredTechnologies,
            List<String> verificationSteps,
            String stopInstruction,
            String promptText
    ) {
        this(
                sequenceNumber,
                phaseId,
                phaseTitle,
                dependsOnPhaseIds,
                phaseObjective,
                implementationScope,
                requiredTechnologies,
                verificationSteps,
                stopInstruction,
                promptText,
                false,
                List.of()
        );
    }
}
