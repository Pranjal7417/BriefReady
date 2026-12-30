package com.briefready.api.brief.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Copyable Markdown development prompt synthesized strictly from confirmed blueprint modules,
 * approved technical selections, and explicit unresolved-decision / out-of-scope guardrails.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CodingPromptResponse(
        @NotBlank(message = "prompt title must not be blank")
        String title,

        @NotNull(message = "targetAiTool must not be null")
        AiCodingTool targetAiTool,

        @NotNull(message = "targetMode must not be null")
        PromptTargetMode targetMode,

        @NotBlank(message = "promptMarkdown must not be blank")
        String promptMarkdown,

        @NotNull(message = "includedConfirmedFeatures must not be null")
        List<@NotBlank String> includedConfirmedFeatures,

        @NotNull(message = "excludedUnapprovedItems must not be null")
        List<@NotBlank String> excludedUnapprovedItems,

        @NotNull(message = "labeledUnresolvedDecisions must not be null")
        List<@NotBlank String> labeledUnresolvedDecisions,

        @NotNull(message = "activeGuardrails must not be null")
        List<@NotBlank String> activeGuardrails,

        String readinessWarning,

        @NotNull(message = "promptReadinessStatus must not be null")
        PromptReadinessStatus promptReadinessStatus,

        boolean draftPreview,

        @NotNull(message = "criticalBlockers must not be null")
        List<@NotBlank String> criticalBlockers,

        @NotNull(message = "pendingStackApprovals must not be null")
        List<@NotBlank String> pendingStackApprovals
) {
    public CodingPromptResponse {
        includedConfirmedFeatures = includedConfirmedFeatures == null ? List.of() : List.copyOf(includedConfirmedFeatures);
        excludedUnapprovedItems = excludedUnapprovedItems == null ? List.of() : List.copyOf(excludedUnapprovedItems);
        labeledUnresolvedDecisions = labeledUnresolvedDecisions == null ? List.of() : List.copyOf(labeledUnresolvedDecisions);
        activeGuardrails = activeGuardrails == null ? List.of() : List.copyOf(activeGuardrails);
        promptReadinessStatus = promptReadinessStatus == null
                ? (readinessWarning != null ? PromptReadinessStatus.DRAFT_PREVIEW : PromptReadinessStatus.DEVELOPMENT_READY)
                : promptReadinessStatus;
        criticalBlockers = criticalBlockers == null ? List.of() : List.copyOf(criticalBlockers);
        pendingStackApprovals = pendingStackApprovals == null ? List.of() : List.copyOf(pendingStackApprovals);
    }

    public CodingPromptResponse(
            String title,
            AiCodingTool targetAiTool,
            PromptTargetMode targetMode,
            String promptMarkdown,
            List<String> includedConfirmedFeatures,
            List<String> excludedUnapprovedItems,
            List<String> labeledUnresolvedDecisions,
            List<String> activeGuardrails,
            String readinessWarning
    ) {
        this(
                title,
                targetAiTool,
                targetMode,
                promptMarkdown,
                includedConfirmedFeatures,
                excludedUnapprovedItems,
                labeledUnresolvedDecisions,
                activeGuardrails,
                readinessWarning,
                readinessWarning != null ? PromptReadinessStatus.DRAFT_PREVIEW : PromptReadinessStatus.DEVELOPMENT_READY,
                readinessWarning != null,
                List.of(),
                List.of()
        );
    }
}
