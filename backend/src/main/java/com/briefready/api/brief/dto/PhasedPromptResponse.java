package com.briefready.api.brief.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Dependency-ordered sequence of compact development prompts pairing a once-stated
 * shared context digest with small, focused phase prompts.
 */
public record PhasedPromptResponse(
        @NotBlank(message = "title must not be blank")
        String title,

        @NotNull(message = "targetAiTool must not be null")
        AiCodingTool targetAiTool,

        @NotBlank(message = "sharedContextDigest must not be blank")
        String sharedContextDigest,

        @NotEmpty(message = "prompts must contain at least one phase prompt")
        List<@Valid SequentialDevelopmentPrompt> prompts,

        @NotNull(message = "excludedUnapprovedItems must not be null")
        List<@NotBlank String> excludedUnapprovedItems,

        @NotNull(message = "unresolvedDecisionsToConfirmBeforeBuild must not be null")
        List<@NotBlank String> unresolvedDecisionsToConfirmBeforeBuild,

        @NotNull(message = "promptReadinessStatus must not be null")
        PromptReadinessStatus promptReadinessStatus,

        boolean draftPreview,

        @NotNull(message = "criticalBlockers must not be null")
        List<@NotBlank String> criticalBlockers,

        @NotNull(message = "pendingStackApprovals must not be null")
        List<@NotBlank String> pendingStackApprovals,

        String readinessSummary
) {
    public PhasedPromptResponse {
        prompts = prompts == null ? List.of() : List.copyOf(prompts);
        excludedUnapprovedItems = excludedUnapprovedItems == null ? List.of() : List.copyOf(excludedUnapprovedItems);
        unresolvedDecisionsToConfirmBeforeBuild = unresolvedDecisionsToConfirmBeforeBuild == null
                ? List.of()
                : List.copyOf(unresolvedDecisionsToConfirmBeforeBuild);
        boolean anyBlockedPhase = prompts.stream().anyMatch(SequentialDevelopmentPrompt::blocked);
        promptReadinessStatus = promptReadinessStatus == null
                ? ((anyBlockedPhase || !unresolvedDecisionsToConfirmBeforeBuild.isEmpty())
                        ? PromptReadinessStatus.DRAFT_PREVIEW
                        : PromptReadinessStatus.DEVELOPMENT_READY)
                : promptReadinessStatus;
        criticalBlockers = criticalBlockers == null ? List.of() : List.copyOf(criticalBlockers);
        pendingStackApprovals = pendingStackApprovals == null ? List.of() : List.copyOf(pendingStackApprovals);
    }

    public PhasedPromptResponse(
            String title,
            AiCodingTool targetAiTool,
            String sharedContextDigest,
            List<SequentialDevelopmentPrompt> prompts,
            List<String> excludedUnapprovedItems,
            List<String> unresolvedDecisionsToConfirmBeforeBuild
    ) {
        this(
                title,
                targetAiTool,
                sharedContextDigest,
                prompts,
                excludedUnapprovedItems,
                unresolvedDecisionsToConfirmBeforeBuild,
                (prompts != null && prompts.stream().anyMatch(SequentialDevelopmentPrompt::blocked))
                        || (unresolvedDecisionsToConfirmBeforeBuild != null && !unresolvedDecisionsToConfirmBeforeBuild.isEmpty())
                        ? PromptReadinessStatus.DRAFT_PREVIEW
                        : PromptReadinessStatus.DEVELOPMENT_READY,
                (prompts != null && prompts.stream().anyMatch(SequentialDevelopmentPrompt::blocked))
                        || (unresolvedDecisionsToConfirmBeforeBuild != null && !unresolvedDecisionsToConfirmBeforeBuild.isEmpty()),
                List.of(),
                List.of(),
                null
        );
    }
}
