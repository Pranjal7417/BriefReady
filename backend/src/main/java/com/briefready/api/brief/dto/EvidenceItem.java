package com.briefready.api.brief.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Traceable source quote extracted from {@code originalRequest}.
 */
public record EvidenceItem(
        @NotBlank(message = "evidence id must not be blank")
        String id,

        @NotBlank(message = "evidence quote must not be blank")
        String quote,

        boolean verified,

        Integer startOffset,

        Integer endOffset,

        @NotNull(message = "relatedRequirementIds must not be null")
        List<@NotBlank(message = "related requirement id must not be blank") String> relatedRequirementIds
) {
    public EvidenceItem {
        relatedRequirementIds = relatedRequirementIds == null ? null : List.copyOf(relatedRequirementIds);
    }
}
