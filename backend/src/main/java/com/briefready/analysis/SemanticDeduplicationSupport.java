package com.briefready.analysis;

import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Provides deterministic semantic-equivalence detection and merging across requirements,
 * deliverables, unresolved decisions, clarification topics, and prompt items while
 * preserving verified source evidence quotes and distinct project decisions.
 */
final class SemanticDeduplicationSupport {

    private static final Pattern WRAPPER_PREFIX_PATTERN = Pattern.compile(
            "^(?:to\\s+be\\s+confirmed\\s*:?|tbc\\s*:?|missing\\s+decision\\s*:?|unclear\\s+requirement\\s*:?"
                    + "|unresolved\\s*:?|please\\s+|clarify\\s+|confirm\\s+|define\\s+|specify\\s+|choose\\s+|select\\s+|decide\\s+|determine\\s+)+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> SCAFFOLDING_STOP_TOKENS = Set.of(
            "a", "an", "and", "the", "of", "for", "with", "to", "in", "on", "at", "from", "into",
            "is", "are", "should", "be", "which", "what", "who", "how",
            "integration", "integrate", "integrated", "integrating",
            "support", "supporting", "module", "feature", "system", "platform",
            "capability", "setup", "configuration", "config", "implementation", "implement",
            "workflow", "component", "functionality", "requirement", "service",
            "solution", "item", "detail", "handling", "mechanism", "tooling",
            "basic", "core", "custom", "standard", "build", "create", "provide", "include"
    );

    private static final Set<String> UNRESOLVED_EXTRA_STOP_TOKENS = Set.of(
            "decision", "selection", "choice", "option"
    );

    private SemanticDeduplicationSupport() {
    }

    /**
     * Canonical semantic key for requirements, deliverables, and scope items.
     * Merges equivalents like "Payment gateway" and "Payment gateway integration" while
     * keeping distinct topics like "Payment refund policy" or "Shipping methods" separate.
     */
    static String semanticKey(String text) {
        return buildKey(text, false);
    }

    /**
     * Canonical semantic key for unresolved gaps / clarification topics where trailing
     * "decision", "selection", or "choice" do not create a separate decision.
     */
    static String unresolvedSemanticKey(String text) {
        return buildKey(text, true);
    }

    static boolean areSemanticallyEquivalent(String first, String second) {
        String keyA = semanticKey(first);
        String keyB = semanticKey(second);
        if (keyA.isEmpty() || keyB.isEmpty()) {
            return false;
        }
        return keyA.equals(keyB);
    }

    static RequirementDeduplicationResult deduplicateRequirements(
            String originalRequest,
            List<Requirement> confirmedInput,
            List<Requirement> unclearInput,
            List<Requirement> missingInput
    ) {
        Map<String, String> mergedIdRemap = new LinkedHashMap<>();
        Map<String, Set<String>> preservedEvidenceQuotesById = new LinkedHashMap<>();

        List<Requirement> dedupedConfirmed = deduplicateTier(
                originalRequest,
                confirmedInput,
                false,
                mergedIdRemap,
                preservedEvidenceQuotesById
        );

        List<Requirement> dedupedUnclear = deduplicateTier(
                originalRequest,
                unclearInput,
                true,
                mergedIdRemap,
                preservedEvidenceQuotesById
        );

        List<Requirement> dedupedMissingRaw = deduplicateTier(
                originalRequest,
                missingInput,
                true,
                mergedIdRemap,
                preservedEvidenceQuotesById
        );

        // Index surviving confirmed & unclear items by semantic keys so cross-tier duplicates
        // (e.g. UNCLEAR "Payment gateway" + MISSING "Payment gateway integration") collapse cleanly.
        Map<String, Requirement> unclearByUnresolvedKey = new LinkedHashMap<>();
        for (int i = 0; i < dedupedUnclear.size(); i++) {
            Requirement req = dedupedUnclear.get(i);
            String key = unresolvedSemanticKey(req.description());
            if (!key.isEmpty()) {
                unclearByUnresolvedKey.putIfAbsent(key, req);
            }
        }

        Map<String, Requirement> confirmedBySemanticKey = new LinkedHashMap<>();
        for (Requirement req : dedupedConfirmed) {
            if (EvidenceMatcher.hasNegativePolarity(req.description())) {
                continue;
            }
            String key = semanticKey(req.description());
            if (!key.isEmpty()) {
                confirmedBySemanticKey.putIfAbsent(key, req);
            }
        }

        List<Requirement> finalMissing = new ArrayList<>();
        for (Requirement missing : dedupedMissingRaw) {
            String unresolvedKey = unresolvedSemanticKey(missing.description());
            String baseKey = semanticKey(missing.description());

            Requirement matchingUnclear = !unresolvedKey.isEmpty()
                    ? unclearByUnresolvedKey.get(unresolvedKey)
                    : null;
            if (matchingUnclear != null) {
                if (hasText(missing.id()) && hasText(matchingUnclear.id())) {
                    remapId(mergedIdRemap, missing.id(), matchingUnclear.id());
                }
                if (hasText(missing.evidence())) {
                    preservedEvidenceQuotesById
                            .computeIfAbsent(matchingUnclear.id(), k -> new LinkedHashSet<>())
                            .add(missing.evidence().trim());
                }
                replaceWithMergedExplanation(dedupedUnclear, matchingUnclear, missing);
                continue;
            }

            Requirement matchingConfirmed = !baseKey.isEmpty()
                    ? confirmedBySemanticKey.get(baseKey)
                    : null;
            if (matchingConfirmed != null) {
                if (hasText(missing.id()) && hasText(matchingConfirmed.id())) {
                    remapId(mergedIdRemap, missing.id(), matchingConfirmed.id());
                }
                continue;
            }

            finalMissing.add(missing);
        }

        Map<String, List<String>> immutableQuotes = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : preservedEvidenceQuotesById.entrySet()) {
            immutableQuotes.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        return new RequirementDeduplicationResult(
                List.copyOf(dedupedConfirmed),
                List.copyOf(dedupedUnclear),
                List.copyOf(finalMissing),
                Map.copyOf(mergedIdRemap),
                Map.copyOf(immutableQuotes)
        );
    }

    static List<Deliverable> deduplicateDeliverables(
            String originalRequest,
            List<Deliverable> deliverables
    ) {
        if (deliverables == null || deliverables.isEmpty()) {
            return List.of();
        }
        List<Deliverable> result = new ArrayList<>();
        Map<String, Integer> indexBySemanticKey = new LinkedHashMap<>();

        for (Deliverable candidate : deliverables) {
            if (candidate == null || !hasText(candidate.description())) {
                continue;
            }
            String key = semanticKey(candidate.description());
            if (key.isEmpty()) {
                key = EvidenceMatcher.normalizeText(candidate.description());
            }
            Integer existingIdx = indexBySemanticKey.get(key);
            if (existingIdx == null) {
                indexBySemanticKey.put(key, result.size());
                result.add(candidate);
                continue;
            }
            Deliverable existing = result.get(existingIdx);
            Deliverable merged = mergeDeliverables(originalRequest, existing, candidate);
            result.set(existingIdx, merged);
        }
        return List.copyOf(result);
    }

    static Set<String> distinctConfirmedDeliverableSemanticKeys(List<Deliverable> deliverables) {
        Set<String> keys = new LinkedHashSet<>();
        if (deliverables == null) {
            return keys;
        }
        for (Deliverable del : deliverables) {
            if (del != null && del.confirmed() && hasText(del.description())) {
                String key = semanticKey(del.description());
                keys.add(key.isEmpty() ? EvidenceMatcher.normalizeText(del.description()) : key);
            }
        }
        return keys;
    }

    private static List<Requirement> deduplicateTier(
            String originalRequest,
            List<Requirement> items,
            boolean unresolvedMode,
            Map<String, String> mergedIdRemap,
            Map<String, Set<String>> preservedEvidenceQuotesById
    ) {
        List<Requirement> result = new ArrayList<>();
        Map<String, Integer> indexByKey = new LinkedHashMap<>();
        Map<String, Integer> constituentPartOwnerIndex = new LinkedHashMap<>();

        if (items == null) {
            return result;
        }

        for (Requirement candidate : items) {
            if (candidate == null || !hasText(candidate.description())) {
                continue;
            }
            String rawKey = unresolvedMode
                    ? unresolvedSemanticKey(candidate.description())
                    : semanticKey(candidate.description());
            String polarityPrefix = EvidenceMatcher.hasNegativePolarity(candidate.description()) ? "NEG::" : "POS::";
            String fullKey = polarityPrefix + (rawKey.isEmpty()
                    ? EvidenceMatcher.normalizeText(candidate.description())
                    : rawKey);

            Integer existingIdx = indexByKey.get(fullKey);
            if (existingIdx == null && !unresolvedMode && "POS::".equals(polarityPrefix)) {
                existingIdx = constituentPartOwnerIndex.get(fullKey);
            }
            if (existingIdx == null) {
                int insertedIdx = result.size();
                indexByKey.put(fullKey, insertedIdx);
                if (!unresolvedMode && "POS::".equals(polarityPrefix)) {
                    for (String part : BriefScopeQualitySupport.splitCompoundFeatureDescriptions(candidate.description())) {
                        String partKey = semanticKey(part);
                        if (!partKey.isEmpty()) {
                            constituentPartOwnerIndex.putIfAbsent("POS::" + partKey, insertedIdx);
                        }
                    }
                }
                result.add(candidate);
                if (hasText(candidate.id()) && hasText(candidate.evidence())) {
                    preservedEvidenceQuotesById
                            .computeIfAbsent(candidate.id(), k -> new LinkedHashSet<>())
                            .add(candidate.evidence().trim());
                }
                continue;
            }

            Requirement existing = result.get(existingIdx);
            Requirement merged = mergeSameTierRequirements(originalRequest, existing, candidate);
            result.set(existingIdx, merged);

            String survivorId = merged.id();
            if (hasText(existing.id()) && !existing.id().equals(survivorId)) {
                remapId(mergedIdRemap, existing.id(), survivorId);
            }
            if (hasText(candidate.id()) && !candidate.id().equals(survivorId)) {
                remapId(mergedIdRemap, candidate.id(), survivorId);
            }
            Set<String> quotes = preservedEvidenceQuotesById.computeIfAbsent(survivorId, k -> new LinkedHashSet<>());
            if (hasText(existing.evidence())) {
                quotes.add(existing.evidence().trim());
            }
            if (hasText(candidate.evidence())) {
                quotes.add(candidate.evidence().trim());
            }
        }
        return result;
    }

    private static Requirement mergeSameTierRequirements(
            String originalRequest,
            Requirement existing,
            Requirement candidate
    ) {
        String survivorId = hasText(existing.id()) ? existing.id() : candidate.id();
        String category = ExtractionCategory.FEATURES.label().equals(existing.category())
                && !ExtractionCategory.FEATURES.label().equals(candidate.category())
                ? candidate.category()
                : existing.category();

        String bestDescription = choosePreferredDescription(existing.description(), candidate.description());
        String bestEvidence = chooseBestEvidence(originalRequest, existing.evidence(), candidate.evidence());
        String mergedExplanation = combineExplanations(
                existing.explanation(),
                candidate.explanation(),
                existing.evidence(),
                candidate.evidence(),
                bestEvidence
        );

        return new Requirement(
                survivorId,
                category,
                bestDescription,
                existing.classification(),
                bestEvidence,
                mergedExplanation
        );
    }

    private static void replaceWithMergedExplanation(
            List<Requirement> list,
            Requirement existing,
            Requirement duplicateMissing
    ) {
        int idx = list.indexOf(existing);
        if (idx < 0) {
            return;
        }
        String mergedExplanation = combineExplanations(
                existing.explanation(),
                duplicateMissing.explanation(),
                existing.evidence(),
                duplicateMissing.evidence(),
                existing.evidence()
        );
        list.set(idx, new Requirement(
                existing.id(),
                existing.category(),
                existing.description(),
                existing.classification(),
                existing.evidence(),
                mergedExplanation
        ));
    }

    private static Deliverable mergeDeliverables(
            String originalRequest,
            Deliverable existing,
            Deliverable candidate
    ) {
        boolean confirmed = existing.confirmed() || candidate.confirmed();
        boolean userAdded = existing.userAdded() || candidate.userAdded();
        String survivorId = existing.confirmed() || !candidate.confirmed() ? existing.id() : candidate.id();
        String bestSource = chooseBestEvidence(originalRequest, existing.source(), candidate.source());
        String bestDescription = choosePreferredDeliverableDescription(existing, candidate);

        return new Deliverable(
                survivorId,
                bestDescription,
                bestSource,
                confirmed,
                userAdded
        );
    }

    private static String choosePreferredDescription(String first, String second) {
        if (!hasText(first)) {
            return second == null ? "" : second.trim();
        }
        if (!hasText(second)) {
            return first.trim();
        }
        String cleanA = first.trim();
        String cleanB = second.trim();
        // If one requirement carries a compound multi-deliverable clause that contains the other's single concept,
        // keep the richer compound requirement intact while absorbing the duplicate sub-entry.
        int partsA = BriefScopeQualitySupport.splitCompoundFeatureDescriptions(cleanA).size();
        int partsB = BriefScopeQualitySupport.splitCompoundFeatureDescriptions(cleanB).size();
        if (partsA != partsB) {
            return partsA > partsB ? cleanA : cleanB;
        }
        String normA = EvidenceMatcher.normalizeText(cleanA);
        String normB = EvidenceMatcher.normalizeText(cleanB);
        if (normA.equals(normB)) {
            return cleanA.length() >= cleanB.length() ? cleanA : cleanB;
        }
        // Prefer concise core phrase over scaffold-padded duplicate (e.g. "Payment gateway" vs "Payment gateway integration")
        if (cleanB.toLowerCase(Locale.ROOT).startsWith(cleanA.toLowerCase(Locale.ROOT))) {
            return cleanA;
        }
        if (cleanA.toLowerCase(Locale.ROOT).startsWith(cleanB.toLowerCase(Locale.ROOT))) {
            return cleanB;
        }
        return cleanA.length() <= cleanB.length() ? cleanA : cleanB;
    }

    private static String choosePreferredDeliverableDescription(Deliverable first, Deliverable second) {
        if (first.confirmed() != second.confirmed()) {
            return first.confirmed() ? first.description().trim() : second.description().trim();
        }
        return choosePreferredDescription(first.description(), second.description());
    }

    private static String chooseBestEvidence(String originalRequest, String first, String second) {
        boolean firstValid = hasText(first) && (!hasText(originalRequest) || EvidenceMatcher.findSpan(originalRequest, first).isPresent());
        boolean secondValid = hasText(second) && (!hasText(originalRequest) || EvidenceMatcher.findSpan(originalRequest, second).isPresent());

        if (firstValid && secondValid) {
            return first.trim().length() >= second.trim().length() ? first.trim() : second.trim();
        }
        if (firstValid) {
            return first.trim();
        }
        if (secondValid) {
            return second.trim();
        }
        if (hasText(first)) {
            return first.trim();
        }
        return hasText(second) ? second.trim() : null;
    }

    private static String combineExplanations(
            String firstExplanation,
            String secondExplanation,
            String firstEvidence,
            String secondEvidence,
            String chosenEvidence
    ) {
        String base = hasText(firstExplanation) ? firstExplanation.trim() : "";
        String extra = hasText(secondExplanation) ? secondExplanation.trim() : "";
        StringBuilder sb = new StringBuilder(base);
        if (!extra.isEmpty() && !base.toLowerCase(Locale.ROOT).contains(extra.toLowerCase(Locale.ROOT))) {
            if (!sb.isEmpty() && !base.endsWith(".")) {
                sb.append('.');
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(extra);
        }
        appendAlternateEvidenceNote(sb, firstEvidence, chosenEvidence);
        appendAlternateEvidenceNote(sb, secondEvidence, chosenEvidence);
        return sb.toString().trim();
    }

    private static void appendAlternateEvidenceNote(StringBuilder sb, String candidateQuote, String chosenEvidence) {
        if (!hasText(candidateQuote)) {
            return;
        }
        String cleanCandidate = candidateQuote.trim();
        String normCandidate = EvidenceMatcher.normalizeText(cleanCandidate);
        String normChosen = chosenEvidence == null ? "" : EvidenceMatcher.normalizeText(chosenEvidence);
        if (normCandidate.isEmpty() || normCandidate.equals(normChosen)) {
            return;
        }
        if (!sb.toString().toLowerCase(Locale.ROOT).contains(cleanCandidate.toLowerCase(Locale.ROOT))) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append("Also referenced by quote: \"").append(cleanCandidate).append("\".");
        }
    }

    private static void remapId(Map<String, String> remap, String fromId, String toId) {
        if (!hasText(fromId) || !hasText(toId) || fromId.equals(toId)) {
            return;
        }
        String resolvedTarget = remap.getOrDefault(toId, toId);
        remap.put(fromId, resolvedTarget);
        for (Map.Entry<String, String> entry : remap.entrySet()) {
            if (fromId.equals(entry.getValue())) {
                entry.setValue(resolvedTarget);
            }
        }
    }

    private static String buildKey(String text, boolean unresolvedMode) {
        if (!hasText(text)) {
            return "";
        }
        String cleaned = text.trim();
        cleaned = WRAPPER_PREFIX_PATTERN.matcher(cleaned).replaceAll("").trim();
        String normalized = EvidenceMatcher.normalizeText(cleaned);
        if (normalized.isEmpty()) {
            return "";
        }

        // Unify common compound forms so punctuation/spacing differences match identically
        normalized = normalized
                .replace("e commerce", "ecommerce")
                .replace("sign off", "signoff")
                .replace("on line", "online");

        String[] rawTokens = normalized.split("[^a-z0-9]+");
        List<String> coreTokens = new ArrayList<>();
        List<String> fallbackTokens = new ArrayList<>();
        for (String raw : rawTokens) {
            if (raw.isEmpty()) {
                continue;
            }
            String token = stemToken(raw);
            if (!token.equals("a") && !token.equals("an") && !token.equals("the")) {
                fallbackTokens.add(token);
            }
            if (SCAFFOLDING_STOP_TOKENS.contains(token)) {
                continue;
            }
            if (unresolvedMode && UNRESOLVED_EXTRA_STOP_TOKENS.contains(token)) {
                continue;
            }
            coreTokens.add(token);
        }

        List<String> chosen = !coreTokens.isEmpty() ? coreTokens : fallbackTokens;
        if (chosen.isEmpty()) {
            return "";
        }
        return String.join(" ", chosen.stream().distinct().sorted().toList());
    }

    private static String stemToken(String token) {
        String stemmed = token;
        if (stemmed.length() > 3) {
            if (stemmed.endsWith("ies") && stemmed.length() > 4) {
                stemmed = stemmed.substring(0, stemmed.length() - 3) + "y";
            } else if (stemmed.endsWith("s")
                    && !stemmed.endsWith("ss")
                    && !stemmed.endsWith("is")
                    && !stemmed.endsWith("us")
                    && !stemmed.endsWith("as")) {
                stemmed = stemmed.substring(0, stemmed.length() - 1);
            }
        }
        return switch (stemmed) {
            case "authentication", "auth", "signin", "signon" -> "login";
            case "administration", "administrative" -> "admin";
            case "responsiveness" -> "responsive";
            case "alert" -> "notification";
            case "capability", "capabilities" -> "feature";
            default -> stemmed;
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    record RequirementDeduplicationResult(
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Requirement> missing,
            Map<String, String> mergedIdRemap,
            Map<String, List<String>> preservedEvidenceQuotesById
    ) {
    }
}
