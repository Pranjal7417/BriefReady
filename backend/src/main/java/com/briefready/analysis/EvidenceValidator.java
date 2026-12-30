package com.briefready.analysis;

import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Validates evidence quotes for {@code CONFIRMED} and {@code UNCLEAR} requirements,
 * records verified character offsets for source highlighting, rejects/downgrades unsupported claims,
 * and preserves requirement-to-evidence traceability.
 */
final class EvidenceValidator {

    private EvidenceValidator() {
    }

    static List<EvidenceItem> validateAndLinkEvidence(
            String originalRequest,
            List<EvidenceItem> rawEvidence,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements
    ) {
        return validateAndLinkEvidence(
                originalRequest,
                rawEvidence,
                confirmedRequirements,
                unclearRequirements,
                Map.of(),
                Map.of()
        );
    }

    static List<EvidenceItem> validateAndLinkEvidence(
            String originalRequest,
            List<EvidenceItem> rawEvidence,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            Map<String, String> mergedIdRemap,
            Map<String, List<String>> preservedEvidenceQuotesById
    ) {
        Set<String> validRequirementIds = collectIds(confirmedRequirements, unclearRequirements);
        Map<String, String> remap = mergedIdRemap == null ? Map.of() : mergedIdRemap;
        Map<String, List<String>> extraQuotesMap = preservedEvidenceQuotesById == null
                ? Map.of()
                : preservedEvidenceQuotesById;
        List<EvidenceItem> validated = new ArrayList<>();
        Set<String> usedIds = new LinkedHashSet<>();

        for (EvidenceItem item : safeList(rawEvidence)) {
            if (item == null) {
                continue;
            }
            if (item.id() != null && !item.id().isBlank()) {
                usedIds.add(item.id());
            }
            validated.add(verifyItem(originalRequest, item, validRequirementIds, remap));
        }

        int syntheticIndex = validated.size() + 1;
        List<EvidenceItem> synthesized = new ArrayList<>();
        List<Requirement> traceableRequirements = new ArrayList<>();
        traceableRequirements.addAll(safeList(confirmedRequirements));
        traceableRequirements.addAll(safeList(unclearRequirements));

        for (Requirement req : traceableRequirements) {
            if (req.classification() == RequirementClassification.MISSING) {
                continue;
            }
            Set<String> quotesForReq = new LinkedHashSet<>();
            if (req.evidence() != null && !req.evidence().isBlank()) {
                quotesForReq.add(req.evidence().trim());
            }
            for (String preservedQuote : extraQuotesMap.getOrDefault(req.id(), List.of())) {
                if (preservedQuote != null && !preservedQuote.isBlank()) {
                    quotesForReq.add(preservedQuote.trim());
                }
            }

            for (String quote : quotesForReq) {
                Optional<EvidenceMatcher.TextSpan> spanOpt = EvidenceMatcher.findSpan(originalRequest, quote);
                if (spanOpt.isEmpty()) {
                    continue;
                }

                EvidenceMatcher.TextSpan span = spanOpt.get();
                if (!EvidenceMatcher.isPolarityCompatible(originalRequest, span, req.description())) {
                    continue;
                }

                int matchingIndex = findMatchingVerifiedIndex(validated, span);
                if (matchingIndex >= 0) {
                    EvidenceItem existing = validated.get(matchingIndex);
                    if (!existing.relatedRequirementIds().contains(req.id())) {
                        List<String> mergedIds = new ArrayList<>(existing.relatedRequirementIds());
                        mergedIds.add(req.id());
                        validated.set(matchingIndex, new EvidenceItem(
                                existing.id(),
                                existing.quote(),
                                true,
                                existing.startOffset(),
                                existing.endOffset(),
                                List.copyOf(mergedIds)
                        ));
                    }
                } else {
                    int synthMatchIdx = findMatchingVerifiedIndex(synthesized, span);
                    if (synthMatchIdx >= 0) {
                        EvidenceItem existing = synthesized.get(synthMatchIdx);
                        if (!existing.relatedRequirementIds().contains(req.id())) {
                            List<String> mergedIds = new ArrayList<>(existing.relatedRequirementIds());
                            mergedIds.add(req.id());
                            synthesized.set(synthMatchIdx, new EvidenceItem(
                                    existing.id(),
                                    existing.quote(),
                                    true,
                                    existing.startOffset(),
                                    existing.endOffset(),
                                    List.copyOf(mergedIds)
                            ));
                        }
                    } else {
                        String id = nextEvidenceId(usedIds, syntheticIndex);
                        while (usedIds.contains(id)) {
                            syntheticIndex++;
                            id = nextEvidenceId(usedIds, syntheticIndex);
                        }
                        usedIds.add(id);
                        syntheticIndex++;
                        synthesized.add(new EvidenceItem(
                                id,
                                span.matchedSlice(),
                                true,
                                span.startOffset(),
                                span.endOffset(),
                                List.of(req.id())
                        ));
                    }
                }
            }
        }

        synthesized.sort(Comparator.comparingInt(e -> e.startOffset() != null ? e.startOffset() : Integer.MAX_VALUE));
        validated.addAll(synthesized);

        return List.copyOf(validated);
    }

    private static EvidenceItem verifyItem(
            String originalRequest,
            EvidenceItem item,
            Set<String> validRequirementIds,
            Map<String, String> mergedIdRemap
    ) {
        String rawQuote = item.quote() == null ? "" : item.quote().trim();
        List<String> preservedLinks = filterValidLinks(item.relatedRequirementIds(), validRequirementIds, mergedIdRemap);

        if (rawQuote.isEmpty()) {
            return new EvidenceItem(
                    item.id(),
                    item.quote(),
                    false,
                    null,
                    null,
                    preservedLinks
            );
        }

        Optional<EvidenceMatcher.TextSpan> spanOpt = EvidenceMatcher.findSpan(originalRequest, rawQuote);
        if (spanOpt.isEmpty()) {
            return new EvidenceItem(
                    item.id(),
                    rawQuote,
                    false,
                    null,
                    null,
                    preservedLinks
            );
        }

        EvidenceMatcher.TextSpan span = spanOpt.get();
        return new EvidenceItem(
                item.id(),
                span.matchedSlice(),
                true,
                span.startOffset(),
                span.endOffset(),
                preservedLinks
        );
    }

    private static int findMatchingVerifiedIndex(List<EvidenceItem> items, EvidenceMatcher.TextSpan span) {
        for (int i = 0; i < items.size(); i++) {
            EvidenceItem item = items.get(i);
            if (item.verified()
                    && Integer.valueOf(span.startOffset()).equals(item.startOffset())
                    && Integer.valueOf(span.endOffset()).equals(item.endOffset())) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> filterValidLinks(
            List<String> links,
            Set<String> validRequirementIds,
            Map<String, String> mergedIdRemap
    ) {
        if (links == null || links.isEmpty() || validRequirementIds.isEmpty()) {
            return List.of();
        }
        Set<String> filtered = new LinkedHashSet<>();
        for (String link : links) {
            if (link == null || link.isBlank()) {
                continue;
            }
            String trimmed = link.trim();
            String mapped = mergedIdRemap.getOrDefault(trimmed, trimmed);
            if (validRequirementIds.contains(mapped)) {
                filtered.add(mapped);
            }
        }
        return List.copyOf(filtered);
    }

    private static Set<String> collectIds(List<Requirement> confirmed, List<Requirement> unclear) {
        Set<String> ids = new LinkedHashSet<>();
        for (Requirement req : safeList(confirmed)) {
            if (req.id() != null && !req.id().isBlank()) {
                ids.add(req.id());
            }
        }
        for (Requirement req : safeList(unclear)) {
            if (req.id() != null && !req.id().isBlank()) {
                ids.add(req.id());
            }
        }
        return ids;
    }

    private static String nextEvidenceId(Set<String> usedIds, int index) {
        return "EV-" + index;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
