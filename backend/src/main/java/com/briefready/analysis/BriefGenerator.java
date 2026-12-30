package com.briefready.analysis;

import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.OpenBriefDecision;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deterministically builds the confirmed deliverables checklist and {@link DraftBrief}
 * strictly from validated {@code CONFIRMED}, {@code UNCLEAR}, and {@code MISSING} data.
 */
final class BriefGenerator {

    static final String TO_BE_CONFIRMED = "To be confirmed";

    private static final Set<String> DELIVERABLE_BACKING_CATEGORIES = Set.of(
            ExtractionCategory.DELIVERABLES.label(),
            ExtractionCategory.FEATURES.label(),
            ExtractionCategory.PROJECT_TYPE.label(),
            ExtractionCategory.CONTENT_REQUIREMENTS.label()
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "into", "over", "under",
            "module", "feature", "system", "application", "service", "component", "tool",
            "platform", "support", "capability", "build", "deliver", "create"
    );

    private static final Pattern ECOMMERCE_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:e[-\\s]?commerce|online\\s+store|web\\s+store|online\\s+shop|marketplace|storefront|sell\\s+products|merchandise)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ECOMMERCE_EXCLUDE_PATTERN = Pattern.compile(
            "\\b(?:no|without|exclude|excluding|skip|do\\s+not\\s+include|don't\\s+include|not\\s+an?)\\s+(?:online\\s+store|e[-\\s]?commerce)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_EXCLUDE_PATTERN = Pattern.compile(
            "\\b(?:no\\s+payments?|without\\s+payments?|do\\s+not\\s+include\\s+(?:e[-\\s]?commerce\\s+or\\s+)?payments?|exclude\\s+(?:online\\s+)?payments?|no\\s+checkout|free\\s+only|offline\\s+only)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_PROVIDER_CONFIRMED_PATTERN = Pattern.compile(
            "\\b(?:stripe|paypal|razorpay|cashfree|paddle|square|adyen|braintree|payu|mollie|worldpay|klarna)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DIGITAL_OR_NO_SHIPPING_PATTERN = Pattern.compile(
            "\\b(?:digital\\s+only|downloads?\\s+only|virtual\\s+only|saas\\s+only|no\\s+shipping|no\\s+physical)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SHIPPING_MENTIONED_PATTERN = Pattern.compile(
            "\\b(?:shipping|fulfillment|courier|fedex|ups|dhl|shiprocket|delhivery|flat[-\\s]?rate|local\\s+pickup|delivery\\s+zones?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private BriefGenerator() {
    }

    static List<Deliverable> buildDeliverablesChecklist(
            String originalRequest,
            List<Deliverable> rawDeliverables,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        return buildDeliverablesChecklist(
                originalRequest,
                rawDeliverables,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                Map.of()
        );
    }

    static List<Deliverable> buildDeliverablesChecklist(
            String originalRequest,
            List<Deliverable> rawDeliverables,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            Map<String, String> mergedIdRemap
    ) {
        List<Requirement> positiveConfirmed = positiveConfirmedRequirements(originalRequest, confirmedRequirements);
        List<Deliverable> preparedRaw = resolveMissingSourcesFromConfirmed(
                originalRequest,
                rawDeliverables,
                positiveConfirmed,
                unclearRequirements,
                missingDecisions,
                mergedIdRemap
        );

        List<Deliverable> filtered = RequirementClassifier.filterDeliverables(
                originalRequest,
                preparedRaw,
                missingDecisions,
                unclearRequirements
        );

        List<Requirement> unclearList = safeList(unclearRequirements);
        List<Requirement> confirmedList = safeList(confirmedRequirements);

        List<Deliverable> checklist = new ArrayList<>();
        Set<String> seenDescriptions = new LinkedHashSet<>();
        Set<String> usedIds = new LinkedHashSet<>();

        for (Deliverable item : filtered) {
            if (item.userAdded()) {
                if (item.id() != null && !item.id().isBlank()) {
                    usedIds.add(item.id());
                }
                checklist.add(item);
                seenDescriptions.add(EvidenceMatcher.normalizeText(item.description()));
                continue;
            }

            if (BriefScopeQualitySupport.isClientResponsibility(null, item.description())) {
                continue;
            }

            Optional<EvidenceMatcher.TextSpan> itemSpan = EvidenceMatcher.findSpan(originalRequest, item.source());
            boolean hasVerifiedSource = itemSpan.isPresent();

            boolean matchesPositiveConfirmed = hasVerifiedSource
                    && matchesAnyRequirement(originalRequest, item, itemSpan.get(), positiveConfirmed);
            boolean matchesUnclear = hasVerifiedSource
                    && matchesAnyRequirement(originalRequest, item, itemSpan.get(), unclearList);
            boolean matchesUnclearOnly = matchesUnclear && !matchesPositiveConfirmed;

            if (!matchesPositiveConfirmed && hasVerifiedSource) {
                boolean exactUnclearOnlyQuote = isExactUnclearOnlyQuote(item.source(), confirmedList, unclearList);
                if (exactUnclearOnlyQuote) {
                    matchesUnclearOnly = true;
                }
            }

            boolean legacyConfirmedBacking = item.confirmed()
                    && !confirmedList.isEmpty()
                    && hasVerifiedSource
                    && !matchesUnclearOnly;

            boolean confirmed = !matchesUnclearOnly && (matchesPositiveConfirmed || legacyConfirmedBacking);
            Deliverable validatedDeliverable = new Deliverable(
                    item.id(),
                    item.description(),
                    item.source(),
                    confirmed,
                    false
            );
            for (Deliverable actionable : BriefScopeQualitySupport.splitCompoundDeliverable(originalRequest, validatedDeliverable)) {
                String uniqueId = ensureUniqueDeliverableId(actionable.id(), usedIds);
                usedIds.add(uniqueId);
                checklist.add(new Deliverable(
                        uniqueId,
                        actionable.description(),
                        actionable.source(),
                        actionable.confirmed(),
                        false
                ));
                seenDescriptions.add(EvidenceMatcher.normalizeText(actionable.description()));
            }
        }

        int syntheticIndex = 1;
        for (Requirement req : confirmedList) {
            if (!ExtractionCategory.DELIVERABLES.label().equals(req.category())) {
                continue;
            }
            if (EvidenceMatcher.hasNegativePolarity(req.description())
                    || BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description())) {
                continue;
            }
            List<String> actionableParts = BriefScopeQualitySupport.splitCompoundFeatureDescriptions(req.description());
            for (String part : actionableParts) {
                if (EvidenceMatcher.hasNegativePolarity(part)
                        || BriefScopeQualitySupport.isClientResponsibility(req.category(), part)) {
                    continue;
                }
                String normalizedDesc = EvidenceMatcher.normalizeText(part);
                if (normalizedDesc.isEmpty() || isAlreadyCoveredInChecklist(normalizedDesc, req, part, checklist, seenDescriptions)) {
                    continue;
                }
                String id = ensureUniqueDeliverableId("DEL-C" + syntheticIndex++, usedIds);
                usedIds.add(id);
                seenDescriptions.add(normalizedDesc);
                String partSource = EvidenceMatcher.findSpan(originalRequest, part)
                        .filter(span -> EvidenceMatcher.isPolarityCompatible(originalRequest, span, part))
                        .map(EvidenceMatcher.TextSpan::matchedSlice)
                        .orElse(req.evidence());
                checklist.add(new Deliverable(
                        id,
                        part,
                        partSource,
                        true,
                        false
                ));
            }
        }

        return SemanticDeduplicationSupport.deduplicateDeliverables(originalRequest, checklist);
    }

    private static List<Requirement> positiveConfirmedRequirements(
            String originalRequest,
            List<Requirement> confirmedRequirements
    ) {
        List<Requirement> result = new ArrayList<>();
        for (Requirement req : safeList(confirmedRequirements)) {
            if (req.classification() != RequirementClassification.CONFIRMED
                    || req.evidence() == null
                    || req.evidence().isBlank()
                    || EvidenceMatcher.hasNegativePolarity(req.description())) {
                continue;
            }
            Optional<EvidenceMatcher.TextSpan> span = EvidenceMatcher.findSpan(originalRequest, req.evidence());
            if (span.isPresent() && EvidenceMatcher.isPolarityCompatible(originalRequest, span.get(), req.description())) {
                result.add(req);
            }
        }
        return result;
    }

    private static List<Deliverable> resolveMissingSourcesFromConfirmed(
            String originalRequest,
            List<Deliverable> rawDeliverables,
            List<Requirement> positiveConfirmed,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            Map<String, String> mergedIdRemap
    ) {
        if (rawDeliverables == null || rawDeliverables.isEmpty() || positiveConfirmed.isEmpty()) {
            return safeList(rawDeliverables);
        }
        Map<String, String> remap = mergedIdRemap == null ? Map.of() : mergedIdRemap;
        Set<String> blockedIds = new LinkedHashSet<>();
        Set<String> blockedDescriptions = new LinkedHashSet<>();
        for (Requirement missing : safeList(missingDecisions)) {
            if (missing.id() != null && !missing.id().isBlank()) {
                blockedIds.add(missing.id().trim().toLowerCase(Locale.ROOT));
            }
            blockedDescriptions.add(EvidenceMatcher.normalizeText(missing.description()));
        }
        for (Requirement unclear : safeList(unclearRequirements)) {
            if (unclear.evidence() == null || unclear.evidence().isBlank()) {
                if (unclear.id() != null && !unclear.id().isBlank()) {
                    blockedIds.add(unclear.id().trim().toLowerCase(Locale.ROOT));
                }
                blockedDescriptions.add(EvidenceMatcher.normalizeText(unclear.description()));
            }
        }

        List<Deliverable> prepared = new ArrayList<>(rawDeliverables.size());
        for (Deliverable item : rawDeliverables) {
            if (item == null || item.userAdded()) {
                if (item != null) {
                    prepared.add(item);
                }
                continue;
            }

            String rawSource = item.source() == null ? "" : item.source().trim();
            String resolvedSourceId = rawSource.isEmpty() ? "" : remap.getOrDefault(rawSource, rawSource);
            boolean isBlankSource = rawSource.isEmpty();
            boolean isRequirementIdSource = !resolvedSourceId.isEmpty()
                    && positiveConfirmed.stream().anyMatch(req -> req.id() != null && req.id().equalsIgnoreCase(resolvedSourceId));
            boolean isBlocked = (!resolvedSourceId.isEmpty() && blockedIds.contains(resolvedSourceId.toLowerCase(Locale.ROOT)))
                    || blockedDescriptions.contains(EvidenceMatcher.normalizeText(item.description()));

            if (!isBlocked && (isBlankSource || isRequirementIdSource)) {
                Optional<Requirement> matched = findBestMatchingRequirement(item, resolvedSourceId, positiveConfirmed);
                if (matched.isPresent()) {
                    prepared.add(new Deliverable(
                            item.id(),
                            item.description(),
                            matched.get().evidence(),
                            item.confirmed(),
                            false
                    ));
                    continue;
                }
            }
            prepared.add(item);
        }
        return prepared;
    }

    private static Optional<Requirement> findBestMatchingRequirement(
            Deliverable item,
            String resolvedSourceId,
            List<Requirement> candidates
    ) {
        String rawSource = resolvedSourceId == null ? "" : resolvedSourceId.trim();
        for (Requirement req : candidates) {
            if (!rawSource.isEmpty() && req.id() != null && req.id().equalsIgnoreCase(rawSource)) {
                return Optional.of(req);
            }
        }
        Requirement best = null;
        int bestScore = 0;
        for (Requirement req : candidates) {
            if (!DELIVERABLE_BACKING_CATEGORIES.contains(req.category())) {
                continue;
            }
            int score = descriptionMatchScore(item.description(), req.description());
            if (score > bestScore) {
                bestScore = score;
                best = req;
            }
        }
        return bestScore >= 2 ? Optional.ofNullable(best) : Optional.empty();
    }

    private static boolean matchesAnyRequirement(
            String originalRequest,
            Deliverable item,
            EvidenceMatcher.TextSpan itemSpan,
            List<Requirement> requirements
    ) {
        String itemDesc = EvidenceMatcher.normalizeText(item.description());
        for (Requirement req : requirements) {
            if (req.evidence() == null || req.evidence().isBlank()) {
                continue;
            }
            Optional<EvidenceMatcher.TextSpan> reqSpanOpt = EvidenceMatcher.findSpan(originalRequest, req.evidence());
            if (reqSpanOpt.isEmpty()) {
                continue;
            }
            EvidenceMatcher.TextSpan reqSpan = reqSpanOpt.get();
            boolean exactOrSubsetQuote = spansMatchOrNest(itemSpan, reqSpan);
            boolean descriptionMatch = descriptionMatchScore(itemDesc, req.description()) >= 2;
            if (exactOrSubsetQuote && descriptionMatch) {
                return true;
            }
            if (exactOrSubsetQuote
                    && matchesBackingRequirementOnSameSpan(item, req, requirements)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesBackingRequirementOnSameSpan(
            Deliverable item,
            Requirement req,
            List<Requirement> requirements
    ) {
        if (DELIVERABLE_BACKING_CATEGORIES.contains(req.category())) {
            // When multiple requirements share an evidence quote, ensure description matches this requirement
            // or none of the requirements on this span have a stronger description conflict.
            String normItem = EvidenceMatcher.normalizeText(item.description());
            String normReq = EvidenceMatcher.normalizeText(req.description());
            if (normItem.contains(normReq) || normReq.contains(normItem)) {
                return true;
            }
            boolean anotherRequirementBetterMatches = requirements.stream()
                    .anyMatch(other -> other != req && descriptionMatchScore(item.description(), other.description()) >= 2);
            return !anotherRequirementBetterMatches;
        }
        return false;
    }

    private static boolean isExactUnclearOnlyQuote(
            String source,
            List<Requirement> confirmedList,
            List<Requirement> unclearList
    ) {
        String normSource = EvidenceMatcher.normalizeText(source);
        if (normSource.isEmpty()) {
            return false;
        }
        boolean inConfirmed = confirmedList.stream()
                .map(Requirement::evidence)
                .filter(ev -> ev != null && !ev.isBlank())
                .map(EvidenceMatcher::normalizeText)
                .anyMatch(ev -> ev.equals(normSource));
        if (inConfirmed) {
            return false;
        }
        return unclearList.stream()
                .map(Requirement::evidence)
                .filter(ev -> ev != null && !ev.isBlank())
                .map(EvidenceMatcher::normalizeText)
                .anyMatch(ev -> ev.equals(normSource));
    }

    private static boolean spansMatchOrNest(EvidenceMatcher.TextSpan first, EvidenceMatcher.TextSpan second) {
        return (first.startOffset() >= second.startOffset() && first.endOffset() <= second.endOffset())
                || (second.startOffset() >= first.startOffset() && second.endOffset() <= first.endOffset());
    }

    private static String ensureUniqueDeliverableId(String preferredId, Set<String> usedIds) {
        String candidate = (preferredId == null || preferredId.isBlank()) ? "DEL-S1" : preferredId.trim();
        if (!usedIds.contains(candidate)) {
            return candidate;
        }
        int suffix = 2;
        while (usedIds.contains(candidate + "-" + suffix)) {
            suffix++;
        }
        return candidate + "-" + suffix;
    }

    private static boolean isAlreadyCoveredInChecklist(
            String normalizedDesc,
            Requirement req,
            String candidateText,
            List<Deliverable> checklist,
            Set<String> seenDescriptions
    ) {
        if (seenDescriptions.contains(normalizedDesc)) {
            return true;
        }
        String candidateSemanticKey = SemanticDeduplicationSupport.semanticKey(candidateText);
        for (Deliverable existing : checklist) {
            if (!candidateSemanticKey.isEmpty()
                    && candidateSemanticKey.equals(SemanticDeduplicationSupport.semanticKey(existing.description()))) {
                return true;
            }
            if (existing.confirmed() && descriptionMatchScore(existing.description(), candidateText) >= 2) {
                return true;
            }
        }
        return false;
    }

    private static int descriptionMatchScore(String first, String second) {
        String a = EvidenceMatcher.normalizeText(first);
        String b = EvidenceMatcher.normalizeText(second);
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b) || a.contains(b) || b.contains(a)) {
            return 10;
        }
        Set<String> tokensA = meaningfulTokens(a);
        Set<String> tokensB = meaningfulTokens(b);
        int shared = 0;
        for (String token : tokensA) {
            if (tokensB.contains(token)) {
                shared++;
            }
        }
        return shared;
    }

    private static Set<String> meaningfulTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String raw : text.split("[^a-z0-9]+")) {
            if (raw.length() >= 3 && !STOP_WORDS.contains(raw)) {
                tokens.add(raw);
            }
        }
        return tokens;
    }

    static DraftBrief generateDraftBrief(
            DraftBrief rawDraftBrief,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Deliverable> deliverablesChecklist
    ) {
        return generateDraftBrief(
                "",
                rawDraftBrief,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                deliverablesChecklist,
                List.of(),
                List.of()
        );
    }

    static DraftBrief generateDraftBrief(
            String originalRequest,
            DraftBrief rawDraftBrief,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Deliverable> deliverablesChecklist,
            List<Contradiction> contradictions,
            List<ClarificationQuestion> clarificationQuestions
    ) {
        String title = resolveTitle(rawDraftBrief, confirmedRequirements);
        String overview = buildOverview(confirmedRequirements, unclearRequirements, missingDecisions);
        List<String> outOfScope = buildOutOfScope(rawDraftBrief, confirmedRequirements);
        List<String> inScope = buildInScope(confirmedRequirements, deliverablesChecklist, outOfScope);
        String timeline = buildTimeline(confirmedRequirements, unclearRequirements, missingDecisions);
        List<String> constraints = buildConstraints(confirmedRequirements, unclearRequirements, missingDecisions, outOfScope);
        List<String> acceptanceCriteria = buildAcceptanceCriteria(
                confirmedRequirements,
                unclearRequirements,
                missingDecisions
        );
        List<String> responsibilities = buildResponsibilities(
                confirmedRequirements,
                unclearRequirements,
                missingDecisions
        );
        List<String> designAndPerformance = buildDesignAndPerformance(
                confirmedRequirements,
                unclearRequirements,
                missingDecisions
        );
        List<OpenBriefDecision> openDecisions = buildOpenDecisions(
                originalRequest,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                contradictions,
                clarificationQuestions
        );

        return new DraftBrief(
                title,
                overview,
                inScope,
                outOfScope,
                timeline,
                constraints,
                acceptanceCriteria,
                responsibilities,
                designAndPerformance,
                openDecisions
        );
    }

    private static String resolveTitle(DraftBrief rawDraftBrief, List<Requirement> confirmedRequirements) {
        if (rawDraftBrief != null && rawDraftBrief.title() != null && !rawDraftBrief.title().isBlank()) {
            return rawDraftBrief.title().trim();
        }
        for (Requirement req : safeList(confirmedRequirements)) {
            if (ExtractionCategory.PROJECT_TYPE.label().equals(req.category())
                    && req.description() != null
                    && !req.description().isBlank()) {
                return req.description().trim();
            }
        }
        return "Project Brief";
    }

    private static String buildOverview(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        if (confirmedRequirements.isEmpty() && unclearRequirements.isEmpty() && missingDecisions.isEmpty()) {
            return TO_BE_CONFIRMED + ": no validated requirements extracted from the client request.";
        }

        StringBuilder sb = new StringBuilder();
        List<String> projectTypes = descriptionsForCategory(confirmedRequirements, ExtractionCategory.PROJECT_TYPE);
        if (!projectTypes.isEmpty()) {
            sb.append(String.join("; ", projectTypes)).append(". ");
        }

        sb.append("Validated ")
                .append(confirmedRequirements.size())
                .append(" confirmed requirement(s)");

        if (!unclearRequirements.isEmpty() || !missingDecisions.isEmpty()) {
            sb.append("; ")
                    .append(unclearRequirements.size())
                    .append(" unclear item(s) and ")
                    .append(missingDecisions.size())
                    .append(" missing decision(s) remain ")
                    .append(TO_BE_CONFIRMED.toLowerCase(Locale.ROOT));
        }
        sb.append('.');
        return sb.toString().trim();
    }

    private static List<String> buildInScope(
            List<Requirement> confirmedRequirements,
            List<Deliverable> deliverablesChecklist,
            List<String> outOfScope
    ) {
        List<String> items = new ArrayList<>();
        Set<String> seenSemanticKeys = new LinkedHashSet<>();

        for (Requirement req : safeList(confirmedRequirements)) {
            String cat = ExtractionCategory.normalize(req.category());
            if ((ExtractionCategory.PROJECT_TYPE.label().equals(cat)
                    || ExtractionCategory.FEATURES.label().equals(cat)
                    || ExtractionCategory.DELIVERABLES.label().equals(cat)
                    || ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(cat))
                    && !BriefScopeQualitySupport.isClientResponsibility(cat, req.description())) {
                if (req.description() != null && !req.description().isBlank()) {
                    for (String part : BriefScopeQualitySupport.splitCompoundFeatureDescriptions(req.description())) {
                        if (!EvidenceMatcher.hasNegativePolarity(part)
                                && !BriefScopeQualitySupport.isClientResponsibility(cat, part)
                                && !matchesAnyOutOfScope(part, outOfScope)) {
                            addUniqueBySemanticKey(items, seenSemanticKeys, part.trim());
                        }
                    }
                }
            }
        }

        for (Deliverable del : safeList(deliverablesChecklist)) {
            if (del.confirmed()
                    && del.description() != null && !del.description().isBlank()
                    && !BriefScopeQualitySupport.isClientResponsibility(null, del.description())) {
                String candidate = del.description().trim();
                if (!EvidenceMatcher.hasNegativePolarity(candidate)
                        && !matchesAnyOutOfScope(candidate, outOfScope)) {
                    addUniqueBySemanticKey(items, seenSemanticKeys, candidate);
                }
            }
        }

        if (items.isEmpty()) {
            items.add(TO_BE_CONFIRMED);
        }
        return List.copyOf(items);
    }

    private static List<String> buildOutOfScope(
            DraftBrief rawDraftBrief,
            List<Requirement> confirmedRequirements
    ) {
        Set<String> items = new LinkedHashSet<>();
        if (rawDraftBrief != null && rawDraftBrief.outOfScope() != null) {
            for (String item : rawDraftBrief.outOfScope()) {
                if (item != null && !item.isBlank()) {
                    items.add(item.trim());
                }
            }
        }
        for (Requirement req : safeList(confirmedRequirements)) {
            if (isExclusionConstraint(req) && req.description() != null && !req.description().isBlank()) {
                String desc = req.description().trim();
                boolean alreadyCovered = items.stream()
                        .anyMatch(existing -> descriptionMatchScore(existing, desc) >= 2
                                || EvidenceMatcher.normalizeText(existing).equals(EvidenceMatcher.normalizeText(desc)));
                if (!alreadyCovered) {
                    items.add(desc);
                }
            }
        }
        return List.copyOf(items);
    }

    private static boolean isExclusionConstraint(Requirement req) {
        if (req == null || req.description() == null || req.description().isBlank()) {
            return false;
        }
        return ExtractionCategory.CONSTRAINTS.label().equals(req.category())
                && EvidenceMatcher.hasNegativePolarity(req.description());
    }

    private static boolean matchesAnyOutOfScope(String candidate, List<String> outOfScope) {
        if (outOfScope == null || outOfScope.isEmpty()) {
            return false;
        }
        for (String excluded : outOfScope) {
            if (descriptionMatchScore(candidate, excluded) >= 2) {
                return true;
            }
        }
        return false;
    }

    private static String buildTimeline(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        List<String> confirmedDates = descriptionsForCategory(
                confirmedRequirements,
                ExtractionCategory.DATES_DEADLINES
        );
        List<String> unclearDates = descriptionsForCategory(
                unclearRequirements,
                ExtractionCategory.DATES_DEADLINES
        );
        List<String> missingDates = descriptionsForCategory(
                missingDecisions,
                ExtractionCategory.DATES_DEADLINES
        );
        if (!confirmedDates.isEmpty()) {
            List<String> unresolved = new ArrayList<>();
            unresolved.addAll(unclearDates);
            unresolved.addAll(missingDates);
            if (unresolved.isEmpty()) {
                return String.join("; ", confirmedDates);
            }
            return String.join("; ", confirmedDates)
                    + " (" + TO_BE_CONFIRMED + ": " + String.join("; ", unresolved) + ")";
        }

        if (!unclearDates.isEmpty()) {
            return TO_BE_CONFIRMED + ": " + String.join("; ", unclearDates);
        }

        if (!missingDates.isEmpty()) {
            return TO_BE_CONFIRMED + ": " + String.join("; ", missingDates);
        }

        return TO_BE_CONFIRMED;
    }

    private static List<String> buildConstraints(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<String> outOfScope
    ) {
        List<String> items = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (Requirement req : safeList(confirmedRequirements)) {
            String normCategory = ExtractionCategory.normalize(req.category());
            if (ExtractionCategory.CONSTRAINTS.label().equals(normCategory)
                    && !BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    && !BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req)
                    && !BriefScopeQualitySupport.isClientResponsibility(normCategory, req.description())
                    && req.description() != null
                    && !req.description().isBlank()) {
                String desc = req.description().trim();
                if (!isExclusionConstraint(req) && !matchesAnyOutOfScope(desc, outOfScope)) {
                    addUniqueBySemanticKey(items, seenKeys, desc);
                }
            }
        }
        for (Requirement req : safeList(unclearRequirements)) {
            String category = ExtractionCategory.normalize(req.category());
            if (ExtractionCategory.CONSTRAINTS.label().equals(category)
                    && !BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    && !BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req)
                    && req.description() != null && !req.description().isBlank()) {
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + req.description().trim());
            }
        }
        for (Requirement req : safeList(missingDecisions)) {
            String category = ExtractionCategory.normalize(req.category());
            if (ExtractionCategory.CONSTRAINTS.label().equals(category)
                    && !BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    && !BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req)
                    && req.description() != null && !req.description().isBlank()) {
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + req.description().trim());
            }
        }

        if (items.isEmpty()) {
            items.add(TO_BE_CONFIRMED);
        }
        return List.copyOf(items);
    }

    private static List<String> buildResponsibilities(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        List<String> items = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        for (Requirement req : safeList(confirmedRequirements)) {
            if (BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description())
                    && req.description() != null && !req.description().isBlank()) {
                addUniqueBySemanticKey(items, seenKeys, req.description().trim());
            }
        }
        for (Requirement req : safeList(unclearRequirements)) {
            if (BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description())
                    && req.description() != null && !req.description().isBlank()) {
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + req.description().trim());
            }
        }
        for (Requirement req : safeList(missingDecisions)) {
            if (BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description())
                    && req.description() != null && !req.description().isBlank()) {
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + req.description().trim());
            }
        }

        if (items.isEmpty()) {
            items.add(TO_BE_CONFIRMED);
        }
        return List.copyOf(items);
    }

    private static List<String> buildDesignAndPerformance(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        List<String> items = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        for (Requirement req : safeList(confirmedRequirements)) {
            if ((BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    || BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req))
                    && req.description() != null && !req.description().isBlank()) {
                String prefix = BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req) ? "Performance: " : "Design: ";
                addUniqueBySemanticKey(items, seenKeys, prefix + req.description().trim());
            }
        }
        for (Requirement req : safeList(unclearRequirements)) {
            if ((BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    || BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req))
                    && req.description() != null && !req.description().isBlank()) {
                String prefix = BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req) ? "Performance: " : "Design: ";
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + " (" + prefix.trim() + ") " + req.description().trim());
            }
        }
        for (Requirement req : safeList(missingDecisions)) {
            if ((BriefScopeQualitySupport.isUnresolvedDesignDecision(req)
                    || BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req))
                    && req.description() != null && !req.description().isBlank()) {
                String prefix = BriefScopeQualitySupport.isUnresolvedPerformanceDecision(req) ? "Performance: " : "Design: ";
                addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + " (" + prefix.trim() + ") " + req.description().trim());
            }
        }

        if (items.isEmpty()) {
            items.add(TO_BE_CONFIRMED);
        }
        return List.copyOf(items);
    }

    private static List<OpenBriefDecision> buildOpenDecisions(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Contradiction> contradictions,
            List<ClarificationQuestion> clarificationQuestions
    ) {
        List<OpenBriefDecision> decisions = new ArrayList<>();
        Set<String> seenUnresolvedKeys = new LinkedHashSet<>();

        for (Contradiction conflict : safeList(contradictions)) {
            if (conflict == null || conflict.description() == null || conflict.description().isBlank()) {
                continue;
            }
            String key = SemanticDeduplicationSupport.unresolvedSemanticKey(conflict.description());
            if (!key.isEmpty() && !seenUnresolvedKeys.add(key)) {
                continue;
            }
            ClarificationQuestion linked = findBestMatchingQuestion(
                    conflict.description() + " " + String.join(" ", conflict.conflictingStatements()),
                    "Conflict",
                    clarificationQuestions
            );
            decisions.add(new OpenBriefDecision(
                    conflict.id() != null && !conflict.id().isBlank() ? conflict.id() : "OPEN-" + (decisions.size() + 1),
                    conflict.description().trim(),
                    "Conflict",
                    RequirementClassification.UNCLEAR,
                    QuestionPriority.HIGH,
                    linked != null ? linked.id() : null,
                    linked != null ? linked.question() : null,
                    inferTopicKey(conflict.description(), "Conflict")
            ));
        }

        for (Requirement unclear : safeList(unclearRequirements)) {
            addRequirementOpenDecision(unclear, RequirementClassification.UNCLEAR, seenUnresolvedKeys, clarificationQuestions, decisions);
        }

        for (Requirement missing : safeList(missingDecisions)) {
            addRequirementOpenDecision(missing, RequirementClassification.MISSING, seenUnresolvedKeys, clarificationQuestions, decisions);
        }

        appendEcommerceDiscoveryOpenDecisions(
                originalRequest,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                seenUnresolvedKeys,
                clarificationQuestions,
                decisions
        );

        return List.copyOf(decisions);
    }

    private static void addRequirementOpenDecision(
            Requirement req,
            RequirementClassification classification,
            Set<String> seenUnresolvedKeys,
            List<ClarificationQuestion> clarificationQuestions,
            List<OpenBriefDecision> decisions
    ) {
        if (req == null || req.description() == null || req.description().isBlank()) {
            return;
        }
        String key = SemanticDeduplicationSupport.unresolvedSemanticKey(req.description());
        if (!key.isEmpty() && !seenUnresolvedKeys.add(key)) {
            return;
        }
        String category = ExtractionCategory.normalize(req.category());
        ClarificationQuestion linked = findBestMatchingQuestion(
                req.description() + " " + (req.evidence() == null ? "" : req.evidence()),
                category,
                clarificationQuestions
        );
        QuestionPriority priority = linked != null && linked.priority() != null
                ? linked.priority()
                : ("Design Details".equalsIgnoreCase(category)
                || "Performance".equalsIgnoreCase(category)
                || ExtractionCategory.RESPONSIBILITIES.label().equals(category)
                ? QuestionPriority.MEDIUM
                : QuestionPriority.HIGH);
        decisions.add(new OpenBriefDecision(
                req.id() != null && !req.id().isBlank() ? req.id() : "OPEN-" + (decisions.size() + 1),
                req.description().trim(),
                category,
                classification,
                priority,
                linked != null ? linked.id() : null,
                linked != null ? linked.question() : null,
                inferTopicKey(req.description(), category)
        ));
    }

    private static void appendEcommerceDiscoveryOpenDecisions(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            Set<String> seenUnresolvedKeys,
            List<ClarificationQuestion> clarificationQuestions,
            List<OpenBriefDecision> decisions
    ) {
        StringBuilder confirmedBuilder = new StringBuilder();
        for (Requirement req : safeList(confirmedRequirements)) {
            if (req != null && req.description() != null) {
                confirmedBuilder.append(' ').append(req.description());
            }
        }
        String combinedConfirmed = ((originalRequest == null ? "" : originalRequest) + " " + confirmedBuilder).trim();
        if (combinedConfirmed.isEmpty()
                || ECOMMERCE_EXCLUDE_PATTERN.matcher(combinedConfirmed).find()
                || !ECOMMERCE_SIGNAL_PATTERN.matcher(combinedConfirmed).find()) {
            return;
        }

        StringBuilder allText = new StringBuilder(combinedConfirmed);
        for (Requirement req : safeList(unclearRequirements)) {
            if (req != null && req.description() != null) {
                allText.append(' ').append(req.description());
            }
        }
        for (Requirement req : safeList(missingDecisions)) {
            if (req != null && req.description() != null) {
                allText.append(' ').append(req.description());
            }
        }
        String fullCorpus = allText.toString();

        boolean paymentExcluded = PAYMENT_EXCLUDE_PATTERN.matcher(combinedConfirmed).find();
        boolean paymentAlreadyNamed = PAYMENT_PROVIDER_CONFIRMED_PATTERN.matcher(confirmedBuilder.toString()).find()
                || PAYMENT_PROVIDER_CONFIRMED_PATTERN.matcher(originalRequest == null ? "" : originalRequest).find();
        boolean paymentAlreadyInOpenDecisions = decisions.stream()
                .anyMatch(d -> d.description().toLowerCase(Locale.ROOT).contains("payment"));

        if (!paymentExcluded && !paymentAlreadyNamed && !paymentAlreadyInOpenDecisions
                && seenUnresolvedKeys.add("payment provider selection")) {
            ClarificationQuestion linked = findBestMatchingQuestion("payment gateway checkout provider", "Payments", clarificationQuestions);
            decisions.add(new OpenBriefDecision(
                    "DEC-PAY-PROVIDER",
                    "Payment gateway / checkout provider selection (e.g., Stripe, Razorpay, Cashfree, PayPal)",
                    "Payments",
                    RequirementClassification.MISSING,
                    QuestionPriority.HIGH,
                    linked != null ? linked.id() : null,
                    linked != null ? linked.question() : "Which payment gateway or checkout provider should we support?",
                    "payment_methods"
            ));
        }

        boolean digitalOnly = DIGITAL_OR_NO_SHIPPING_PATTERN.matcher(combinedConfirmed).find();
        boolean shippingAlreadyCovered = SHIPPING_MENTIONED_PATTERN.matcher(fullCorpus).find()
                || decisions.stream().anyMatch(d -> d.description().toLowerCase(Locale.ROOT).contains("shipping")
                || d.description().toLowerCase(Locale.ROOT).contains("fulfillment"));

        if (!digitalOnly && !shippingAlreadyCovered && seenUnresolvedKeys.add("shipping fulfillment")) {
            ClarificationQuestion linked = findBestMatchingQuestion("shipping fulfillment physical delivery carrier rates", "Shipping & Fulfillment", clarificationQuestions);
            decisions.add(new OpenBriefDecision(
                    "DEC-SHIPPING",
                    "Shipping, fulfillment method, and delivery rate calculation rules",
                    "Shipping & Fulfillment",
                    RequirementClassification.MISSING,
                    QuestionPriority.MEDIUM,
                    linked != null ? linked.id() : null,
                    linked != null ? linked.question() : "How should shipping and fulfillment work (physical rates, local delivery, or digital downloads)?",
                    "fulfillment"
            ));
        }
    }

    private static ClarificationQuestion findBestMatchingQuestion(
            String text,
            String category,
            List<ClarificationQuestion> questions
    ) {
        if (questions == null || questions.isEmpty()) {
            return null;
        }
        String normText = EvidenceMatcher.normalizeText(text);
        String expectedTopic = inferTopicKey(text, category);

        ClarificationQuestion best = null;
        int bestScore = 0;
        for (ClarificationQuestion q : questions) {
            if (q == null || q.question() == null) {
                continue;
            }
            int score = descriptionMatchScore(normText, q.question() + " " + (q.reason() == null ? "" : q.reason()));
            String qTopic = inferTopicKey(q.question(), category);
            if (!expectedTopic.isEmpty() && expectedTopic.equals(qTopic)) {
                score += 5;
            }
            if (score > bestScore) {
                bestScore = score;
                best = q;
            }
        }
        return bestScore >= 2 ? best : null;
    }

    private static String inferTopicKey(String text, String category) {
        String lower = (text == null ? "" : text).toLowerCase(Locale.ROOT);
        if (lower.contains("payment") || lower.contains("gateway") || lower.contains("checkout provider")) {
            return "payment_methods";
        }
        if (lower.contains("shipping") || lower.contains("fulfillment") || lower.contains("carrier")) {
            return "fulfillment";
        }
        if (lower.contains("start date") || lower.contains("deadline") || lower.contains("timeline")) {
            return "timeline_dates";
        }
        if ("Design Details".equalsIgnoreCase(category) || lower.contains("modern") || lower.contains("visual")) {
            return "design_style";
        }
        if ("Performance".equalsIgnoreCase(category) || lower.contains("fast") || lower.contains("scalable") || lower.contains("performance")) {
            return "performance_targets";
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category) || lower.contains("hosting") || lower.contains("ownership")) {
            return "responsibilities";
        }
        if (ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(category) || lower.contains("sign-off") || lower.contains("acceptance")) {
            return "acceptance_criteria";
        }
        return "";
    }

    private static List<String> buildAcceptanceCriteria(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        List<String> items = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (String desc : descriptionsForCategory(confirmedRequirements, ExtractionCategory.ACCEPTANCE_CRITERIA)) {
            addUniqueBySemanticKey(items, seenKeys, desc);
        }
        for (String desc : descriptionsForCategory(unclearRequirements, ExtractionCategory.ACCEPTANCE_CRITERIA)) {
            addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + desc);
        }
        for (String desc : descriptionsForCategory(missingDecisions, ExtractionCategory.ACCEPTANCE_CRITERIA)) {
            addUniqueBySemanticKey(items, seenKeys, TO_BE_CONFIRMED + ": " + desc);
        }

        if (items.isEmpty()) {
            items.add(TO_BE_CONFIRMED);
        }
        return List.copyOf(items);
    }

    private static void addUniqueBySemanticKey(List<String> target, Set<String> seenKeys, String candidate) {
        String key = SemanticDeduplicationSupport.semanticKey(candidate);
        if (key.isEmpty()) {
            key = EvidenceMatcher.normalizeText(candidate);
        }
        if (seenKeys.add(key)) {
            target.add(candidate);
        }
    }

    private static List<String> descriptionsForCategory(
            List<Requirement> requirements,
            ExtractionCategory category
    ) {
        List<String> descriptions = new ArrayList<>();
        for (Requirement req : safeList(requirements)) {
            if (category.label().equals(req.category())
                    && req.description() != null
                    && !req.description().isBlank()) {
                descriptions.add(req.description().trim());
            }
        }
        return descriptions;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
