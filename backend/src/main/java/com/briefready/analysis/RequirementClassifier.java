package com.briefready.analysis;

import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies deterministic classification rules across requirements and deliverables:
 * <ul>
 *   <li>{@code CONFIRMED}: explicitly stated, grounded in source text, and non-vague/non-conflicting.</li>
 *   <li>{@code UNCLEAR}: mentioned in source text but vague, incomplete, conflicting, or unverified.</li>
 *   <li>{@code MISSING}: relevant decision absent from the request.</li>
 * </ul>
 */
final class RequirementClassifier {

    private static final List<Pattern> STYLE_MODIFIER_PATTERNS = List.of(
            Pattern.compile("\\bclean\\s+(?:design|ui|interface|look)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bclean\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\beasy\\s+to\\s+use\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\beasy[-\\s]to[-\\s]use\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhigh[-\\s]quality\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bmodern(?:ized)?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsleek\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bintuitive\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\buser[-\\s]friendly\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bseamless(?:ly)?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcutting[-\\s]edge\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bstate[-\\s]of[-\\s]the[-\\s]art\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bvisually\\s+appealing\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:nice|good)[-\\s]looking\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bbest[-\\s]in[-\\s]class\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bworld[-\\s]class\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\benterprise[-\\s]grade\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhigh[-\\s]performance\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\blow[-\\s]latency\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bfast\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsnappy\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bscalable\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\brobust\\b", Pattern.CASE_INSENSITIVE)
    );

    private static final List<Pattern> UNCERTAINTY_OR_CONFLICT_PATTERNS = List.of(
            Pattern.compile("\\btbd\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bto be decided\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bto be determined\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bto be confirmed\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bto be finalized\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot finalized\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bneeds confirmation\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bstill open\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot yet (?:decided|defined|confirmed|finalized)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpending\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bmaybe\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpossibly\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bapproximately\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bapprox\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot sure\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\buncertain\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bunspecified\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\btentative\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bor similar\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\betc\\.?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\basap\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bas\\s+soon\\s+as\\s+possible\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bvarious\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bflexible\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bconflict(?:ing|s)?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcontradict(?:ing|s|ion)?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bunclear whether\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\beven though\\b", Pattern.CASE_INSENSITIVE)
    );

    private static final Pattern CONCRETE_DURATION_PATTERN = Pattern.compile(
            "\\b(\\d+)\\s*(?:-|\\s)\\s*(calendar\\s+|business\\s+|working\\s+)?(days?|weeks?|months?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern UNRESOLVED_TIMELINE_DETAILS_PATTERN = Pattern.compile(
            "\\b(?:start\\s+date|kickoff\\s+date|end\\s+date|final\\s+(?:date|deadline)|calendar\\s+deadline|exact\\s+deadline)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern FIXED_CALENDAR_DATE_PATTERN = Pattern.compile(
            "\\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s+\\d{4})?"
                    + "|\\b\\d{4}-\\d{2}-\\d{2}\\b"
                    + "|\\bq[1-4]\\s+\\d{4}\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> NON_CONCRETE_AESTHETIC_WORDS = Set.of(
            "design", "ui", "ux", "interface", "style", "styling", "look", "feel",
            "experience", "aesthetic", "visual", "visuals", "layout", "branding",
            "theme", "quality", "performance", "speed"
    );

    private static final List<Pattern> INCOMPLETE_TIMELINE_PATTERNS = List.of(
            Pattern.compile("\\bif\\s+possible\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bideally\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhopefully\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\baiming\\s+for\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\broughly\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsometime\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsoon\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bshortly\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\beventually\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnext\\s+(?:week|month|quarter|year)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bthis\\s+(?:week|month|quarter)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcoming\\s+(?:weeks?|months?)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:few|couple(?:\\s+of)?|several)\\s+(?:days?|weeks?|months?)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bq[1-4]\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:early|mid|late)[-\\s]+(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?|month|quarter|year)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:spring|summer|fall|autumn|winter)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:incomplete|no\\s+fixed|no\\s+hard|no\\s+exact)\\s+(?:timeline|deadline|date)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsubject\\s+to\\b", Pattern.CASE_INSENSITIVE)
    );

    private static final Pattern SOURCE_INCOMPLETE_TIMELINE_PHRASE = Pattern.compile(
            "\\b(?:launch(?:ing)?|deliver(?:y)?|deadline|due|release|ship|go\\s+live|target(?:ing)?)"
                    + "[^.!?;\\n]{0,45}"
                    + "(?:if\\s+possible|ideally|hopefully|next\\s+(?:week|month|quarter|year)"
                    + "|this\\s+(?:week|month|quarter)|few\\s+(?:days?|weeks?|months?)"
                    + "|couple\\s+(?:of\\s+)?(?:days?|weeks?|months?)|q[1-4]|soon|shortly|asap|tentative|flexible)",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<Pattern> ABSENCE_PATTERNS = List.of(
            Pattern.compile("\\bnot mentioned\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot specified\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot provided\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot defined\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot stated\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot decided\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bundecided\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bunassigned\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\babsent from\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bomitted\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bmissing from\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bno .+ (?:mentioned|provided|specified|defined|stated|decided|assigned|established)\\b", Pattern.CASE_INSENSITIVE)
    );

    private RequirementClassifier() {
    }

    static ClassificationResult classify(
            String originalRequest,
            List<Requirement> confirmedCandidates,
            List<Requirement> unclearCandidates,
            List<Requirement> missingCandidates
    ) {
        List<Requirement> confirmed = new ArrayList<>();
        List<Requirement> unclear = new ArrayList<>();
        List<Requirement> missing = new ArrayList<>();
        Set<String> seenSplitModifiers = new HashSet<>();

        List<Requirement> allCandidates = new ArrayList<>();
        allCandidates.addAll(safeList(confirmedCandidates));
        allCandidates.addAll(safeList(unclearCandidates));
        allCandidates.addAll(safeList(missingCandidates));

        for (Requirement item : allCandidates) {
            for (Requirement classified : classifyRequirement(originalRequest, item)) {
                switch (classified.classification()) {
                    case CONFIRMED -> confirmed.add(classified);
                    case UNCLEAR -> {
                        if (isDuplicateModifier(classified, seenSplitModifiers)) {
                            continue;
                        }
                        unclear.add(classified);
                    }
                    case MISSING -> missing.add(classified);
                }
            }
        }

        appendUnresolvedRelativeDurationGap(originalRequest, confirmed, unclear, missing);

        SemanticDeduplicationSupport.RequirementDeduplicationResult deduplicated =
                SemanticDeduplicationSupport.deduplicateRequirements(
                        originalRequest,
                        confirmed,
                        unclear,
                        missing
                );

        return new ClassificationResult(
                deduplicated.confirmed(),
                deduplicated.unclear(),
                deduplicated.missing(),
                deduplicated.mergedIdRemap(),
                deduplicated.preservedEvidenceQuotesById()
        );
    }

    static List<Deliverable> filterDeliverables(
            String originalRequest,
            List<Deliverable> deliverables,
            List<Requirement> missingDecisions,
            List<Requirement> unclearRequirements
    ) {
        Set<String> blockedIds = new HashSet<>();
        Set<String> blockedDescriptions = new HashSet<>();
        for (Requirement missing : safeList(missingDecisions)) {
            if (missing.id() != null && !missing.id().isBlank()) {
                blockedIds.add(missing.id().trim().toLowerCase(Locale.ROOT));
            }
            String normalizedDesc = EvidenceMatcher.normalizeText(missing.description());
            if (!normalizedDesc.isEmpty()) {
                blockedDescriptions.add(normalizedDesc);
            }
        }
        for (Requirement unclear : safeList(unclearRequirements)) {
            if (unclear.evidence() == null || unclear.evidence().isBlank()) {
                if (unclear.id() != null && !unclear.id().isBlank()) {
                    blockedIds.add(unclear.id().trim().toLowerCase(Locale.ROOT));
                }
                String normalizedDesc = EvidenceMatcher.normalizeText(unclear.description());
                if (!normalizedDesc.isEmpty()) {
                    blockedDescriptions.add(normalizedDesc);
                }
            }
        }

        List<Deliverable> result = new ArrayList<>();
        for (Deliverable item : safeList(deliverables)) {
            if (item.userAdded()) {
                result.add(item);
                continue;
            }

            var spanOpt = EvidenceMatcher.findSpan(originalRequest, item.source());
            boolean sourceVerified = spanOpt.isPresent();
            boolean polarityValid = sourceVerified
                    && EvidenceMatcher.isPolarityCompatible(originalRequest, spanOpt.get(), item.description());
            boolean referencesBlocked = isMissingDeliverable(item, blockedIds, blockedDescriptions);
            boolean negativeDescription = EvidenceMatcher.hasNegativePolarity(item.description());
            boolean uncertainOrConflicting = matchesAny(item.source(), UNCERTAINTY_OR_CONFLICT_PATTERNS)
                    || matchesAny(item.description(), UNCERTAINTY_OR_CONFLICT_PATTERNS);
            boolean hasStyleModifier = matchesAny(item.source(), STYLE_MODIFIER_PATTERNS)
                    || matchesAny(item.description(), STYLE_MODIFIER_PATTERNS);

            if (sourceVerified && polarityValid && !referencesBlocked && !negativeDescription && !uncertainOrConflicting) {
                if (!hasStyleModifier) {
                    result.add(new Deliverable(
                            item.id(),
                            item.description(),
                            spanOpt.get().matchedSlice(),
                            item.confirmed(),
                            false
                    ));
                    continue;
                }

                Optional<Deliverable> strippedCore = tryStripStyleModifierDeliverable(
                        originalRequest,
                        item,
                        spanOpt.get().matchedSlice()
                );
                if (strippedCore.isPresent()) {
                    result.add(strippedCore.get());
                    continue;
                }
            }

            result.add(new Deliverable(
                    item.id(),
                    item.description(),
                    sourceVerified && polarityValid && !referencesBlocked && !negativeDescription ? spanOpt.get().matchedSlice() : null,
                    false,
                    false
            ));
        }
        return List.copyOf(result);
    }

    private static List<Requirement> classifyRequirement(String originalRequest, Requirement item) {
        String category = ExtractionCategory.normalize(item.category());
        var spanOpt = EvidenceMatcher.findSpan(originalRequest, item.evidence());
        boolean hasVerifiedEvidence = spanOpt.isPresent();

        if ((ExtractionCategory.FEATURES.label().equals(category)
                || ExtractionCategory.DELIVERABLES.label().equals(category))
                && EvidenceMatcher.hasNegativePolarity(item.description())) {
            category = ExtractionCategory.CONSTRAINTS.label();
        } else if ((ExtractionCategory.FEATURES.label().equals(category)
                || ExtractionCategory.DELIVERABLES.label().equals(category)
                || ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category))
                && BriefScopeQualitySupport.isClientResponsibility(category, item.description())) {
            category = ExtractionCategory.RESPONSIBILITIES.label();
        }

        if (item.classification() == RequirementClassification.MISSING
                || (!hasVerifiedEvidence && isExplicitlyAbsent(item))) {
            if (ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
                if (hasVerifiedEvidence
                        && !isExplicitlyAbsent(item)
                        && EvidenceMatcher.isPolarityCompatible(originalRequest, spanOpt.get(), item.description())) {
                    return List.of(new Requirement(
                            item.id(),
                            category,
                            item.description(),
                            RequirementClassification.UNCLEAR,
                            spanOpt.get().matchedSlice(),
                            appendNote(item.explanation(), "Incomplete timeline mentioned in request requires clarification.")
                    ));
                }
                Optional<String> sourceTimeline = findIncompleteTimelinePhrase(originalRequest);
                if (sourceTimeline.isPresent()) {
                    return List.of(new Requirement(
                            item.id(),
                            category,
                            item.description(),
                            RequirementClassification.UNCLEAR,
                            sourceTimeline.get(),
                            appendNote(item.explanation(), "Incomplete timeline mentioned in request requires clarification.")
                    ));
                }
            }
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.MISSING,
                    null,
                    item.explanation()
            ));
        }

        if (item.classification() == RequirementClassification.UNCLEAR) {
            boolean polarityCompatible = !hasVerifiedEvidence
                    || EvidenceMatcher.isPolarityCompatible(originalRequest, spanOpt.get(), item.description());
            String validEvidence = hasVerifiedEvidence && polarityCompatible ? spanOpt.get().matchedSlice() : null;
            String explanation = item.explanation();
            if (hasVerifiedEvidence && !polarityCompatible) {
                explanation = appendNote(explanation, "Unverified evidence quote removed due to negation mismatch.");
            } else if (!hasVerifiedEvidence && item.evidence() != null && !item.evidence().isBlank()) {
                explanation = appendNote(explanation, "Unverified evidence quote removed.");
            }
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.UNCLEAR,
                    validEvidence,
                    explanation
            ));
        }

        if (!hasVerifiedEvidence) {
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.UNCLEAR,
                    null,
                    appendNote(item.explanation(), "Downgraded: supporting evidence was not found in the original request.")
            ));
        }

        if (!EvidenceMatcher.isPolarityCompatible(originalRequest, spanOpt.get(), item.description())) {
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.UNCLEAR,
                    null,
                    appendNote(item.explanation(), "Downgraded: source context negates the claimed requirement.")
            ));
        }

        if (ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
            Optional<List<Requirement>> splitDuration = trySplitConfirmedDurationWithUnresolvedDetails(
                    originalRequest,
                    item,
                    spanOpt.get()
            );
            if (splitDuration.isPresent()) {
                return splitDuration.get();
            }
            if (isIncompleteTimeline(item)) {
                return List.of(new Requirement(
                        item.id(),
                        category,
                        item.description(),
                        RequirementClassification.UNCLEAR,
                        spanOpt.get().matchedSlice(),
                        appendNote(item.explanation(), "Downgraded: timeline is incomplete or conditional and requires clarification.")
                ));
            }
        }

        if (hasUncertaintyOrConflict(item)) {
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.UNCLEAR,
                    spanOpt.get().matchedSlice(),
                    appendNote(item.explanation(), "Downgraded: requirement is vague, incomplete, or conflicting.")
            ));
        }

        if (hasStyleModifier(item)) {
            Optional<List<Requirement>> splitCoreAndModifier = trySplitExplicitCoreFromStyleModifiers(
                    originalRequest,
                    category,
                    item,
                    spanOpt.get()
            );
            if (splitCoreAndModifier.isPresent()) {
                return splitCoreAndModifier.get();
            }
            return List.of(new Requirement(
                    item.id(),
                    category,
                    item.description(),
                    RequirementClassification.UNCLEAR,
                    spanOpt.get().matchedSlice(),
                    appendNote(item.explanation(), "Downgraded: requirement is vague, incomplete, or conflicting.")
            ));
        }

        return List.of(new Requirement(
                item.id(),
                category,
                item.description(),
                RequirementClassification.CONFIRMED,
                spanOpt.get().matchedSlice(),
                item.explanation()
        ));
    }

    private static boolean isMissingDeliverable(
            Deliverable item,
            Set<String> missingIds,
            Set<String> missingDescriptions
    ) {
        if (item.source() != null && missingIds.contains(item.source().trim().toLowerCase(Locale.ROOT))) {
            return true;
        }
        String normalizedDesc = EvidenceMatcher.normalizeText(item.description());
        if (!normalizedDesc.isEmpty() && missingDescriptions.contains(normalizedDesc)) {
            return true;
        }
        return matchesAny(item.description(), ABSENCE_PATTERNS);
    }

    private static Optional<List<Requirement>> trySplitExplicitCoreFromStyleModifiers(
            String originalRequest,
            String category,
            Requirement item,
            EvidenceMatcher.TextSpan verifiedSpan
    ) {
        String strippedDesc = stripStyleModifiers(item.description());
        if (!hasConcreteCore(strippedDesc)) {
            return Optional.empty();
        }

        String strippedEvidence = stripStyleModifiers(verifiedSpan.matchedSlice());
        Optional<EvidenceMatcher.TextSpan> coreSpanOpt = Optional.empty();
        if (!strippedEvidence.isBlank() && !strippedEvidence.equalsIgnoreCase(verifiedSpan.matchedSlice())) {
            coreSpanOpt = EvidenceMatcher.findSpan(originalRequest, strippedEvidence);
        } else if (!matchesAny(verifiedSpan.matchedSlice(), STYLE_MODIFIER_PATTERNS)) {
            coreSpanOpt = Optional.of(verifiedSpan);
        }

        if (coreSpanOpt.isEmpty()
                || !EvidenceMatcher.isPolarityCompatible(originalRequest, coreSpanOpt.get(), strippedDesc)) {
            return Optional.empty();
        }

        List<String> modifiers = extractStyleModifiers(verifiedSpan.matchedSlice());
        if (modifiers.isEmpty()) {
            modifiers = extractStyleModifiers(item.description());
        }
        if (modifiers.isEmpty()) {
            return Optional.empty();
        }

        List<String> designModifiers = new ArrayList<>();
        List<String> performanceModifiers = new ArrayList<>();
        for (String mod : modifiers) {
            if (BriefScopeQualitySupport.isPerformanceModifier(mod)) {
                performanceModifiers.add(mod);
            } else {
                designModifiers.add(mod);
            }
        }

        Requirement confirmedCore = new Requirement(
                item.id(),
                category,
                capitalizeLeading(strippedDesc),
                RequirementClassification.CONFIRMED,
                coreSpanOpt.get().matchedSlice(),
                item.explanation()
        );

        List<Requirement> splitResults = new ArrayList<>();
        splitResults.add(confirmedCore);

        if (!designModifiers.isEmpty()) {
            String primaryDesign = designModifiers.get(0);
            String designLabel = String.join(", ", designModifiers);
            String designEvidence = EvidenceMatcher.findSpan(originalRequest, primaryDesign)
                    .map(EvidenceMatcher.TextSpan::matchedSlice)
                    .orElse(primaryDesign);
            splitResults.add(new Requirement(
                    item.id() + "-MOD",
                    "Design Details",
                    "Visual or quality expectations for \"" + designLabel + "\"",
                    RequirementClassification.UNCLEAR,
                    designEvidence,
                    "Vague design modifier \"" + designLabel + "\" separated from confirmed core requirement and flagged for clarification."
            ));
        }

        if (!performanceModifiers.isEmpty()) {
            String primaryPerf = performanceModifiers.get(0);
            String perfLabel = String.join(", ", performanceModifiers);
            String perfEvidence = EvidenceMatcher.findSpan(originalRequest, primaryPerf)
                    .map(EvidenceMatcher.TextSpan::matchedSlice)
                    .orElse(primaryPerf);
            splitResults.add(new Requirement(
                    item.id() + "-PERF-MOD",
                    "Performance",
                    "Performance or scalability targets for \"" + perfLabel + "\"",
                    RequirementClassification.UNCLEAR,
                    perfEvidence,
                    "Vague performance modifier \"" + perfLabel + "\" separated from confirmed core requirement and flagged for clarification."
            ));
        }

        return Optional.of(List.copyOf(splitResults));
    }

    private static Optional<Deliverable> tryStripStyleModifierDeliverable(
            String originalRequest,
            Deliverable item,
            String verifiedSlice
    ) {
        String strippedDesc = stripStyleModifiers(item.description());
        if (!hasConcreteCore(strippedDesc)) {
            return Optional.empty();
        }

        String strippedSource = stripStyleModifiers(verifiedSlice);
        Optional<EvidenceMatcher.TextSpan> coreSpan = !matchesAny(verifiedSlice, STYLE_MODIFIER_PATTERNS)
                ? Optional.of(new EvidenceMatcher.TextSpan(0, 0, verifiedSlice))
                : EvidenceMatcher.findSpan(originalRequest, strippedSource);

        if (coreSpan.isEmpty()) {
            return Optional.empty();
        }

        String finalSource = coreSpan.get().matchedSlice();
        return Optional.of(new Deliverable(
                item.id(),
                capitalizeLeading(strippedDesc),
                finalSource,
                item.confirmed(),
                false
        ));
    }

    private static Optional<List<Requirement>> trySplitConfirmedDurationWithUnresolvedDetails(
            String originalRequest,
            Requirement item,
            EvidenceMatcher.TextSpan verifiedSpan
    ) {
        Matcher sourceDuration = CONCRETE_DURATION_PATTERN.matcher(verifiedSpan.matchedSlice());
        if (!sourceDuration.find()) {
            return Optional.empty();
        }

        boolean mentionsUnresolved = matchesAny(item.description(), UNCERTAINTY_OR_CONFLICT_PATTERNS)
                || UNRESOLVED_TIMELINE_DETAILS_PATTERN.matcher(item.description()).find()
                || isIncompleteTimeline(item);

        if (!mentionsUnresolved) {
            return Optional.empty();
        }

        // Only preserve duration when there are no conflicting timelines and the duration itself is concrete
        if (matchesAny(item.description(), List.of(
                Pattern.compile("\\bconflict(?:ing|s)?\\b", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\bcontradict(?:ing|s|ion)?\\b", Pattern.CASE_INSENSITIVE)
        ))) {
            return Optional.empty();
        }

        String matchedDuration = sourceDuration.group().trim();
        Optional<EvidenceMatcher.TextSpan> durationSpan = EvidenceMatcher.findSpan(originalRequest, matchedDuration);
        if (durationSpan.isEmpty()) {
            return Optional.empty();
        }

        String durationDescription = formatDurationDescription(matchedDuration);
        Requirement confirmedDuration = new Requirement(
                item.id(),
                ExtractionCategory.DATES_DEADLINES.label(),
                durationDescription,
                RequirementClassification.CONFIRMED,
                durationSpan.get().matchedSlice(),
                "Explicit delivery duration confirmed from the client request."
        );

        String normalizedRequest = EvidenceMatcher.normalizeText(originalRequest);
        boolean mentionsStartOrDeadline = UNRESOLVED_TIMELINE_DETAILS_PATTERN.matcher(normalizedRequest).find()
                || UNRESOLVED_TIMELINE_DETAILS_PATTERN.matcher(item.description()).find();
        Requirement unresolvedDate = new Requirement(
                item.id() + "-DATE",
                ExtractionCategory.DATES_DEADLINES.label(),
                "Start date and final calendar deadline",
                mentionsStartOrDeadline && EvidenceMatcher.containsEvidence(originalRequest, "start date")
                        ? RequirementClassification.UNCLEAR
                        : RequirementClassification.MISSING,
                mentionsStartOrDeadline && EvidenceMatcher.containsEvidence(originalRequest, "start date")
                        ? EvidenceMatcher.findSpan(originalRequest, "start date").map(EvidenceMatcher.TextSpan::matchedSlice).orElse(null)
                        : null,
                "Duration is specified, but the exact start date and final calendar deadline are unresolved."
        );

        return Optional.of(List.of(confirmedDuration, unresolvedDate));
    }

    private static void appendUnresolvedRelativeDurationGap(
            String originalRequest,
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Requirement> missing
    ) {
        if (originalRequest == null || FIXED_CALENDAR_DATE_PATTERN.matcher(originalRequest).find()) {
            return;
        }
        boolean hasConfirmedDuration = confirmed.stream()
                .anyMatch(req -> ExtractionCategory.DATES_DEADLINES.label().equals(req.category())
                        && CONCRETE_DURATION_PATTERN.matcher(req.description() + " " + safeStr(req.evidence())).find());
        if (!hasConfirmedDuration) {
            return;
        }
        boolean alreadyHasUnresolvedDate = unclear.stream()
                .anyMatch(req -> ExtractionCategory.DATES_DEADLINES.label().equals(req.category()))
                || missing.stream()
                .anyMatch(req -> ExtractionCategory.DATES_DEADLINES.label().equals(req.category()));
        if (alreadyHasUnresolvedDate) {
            return;
        }

        missing.add(new Requirement(
                "REQ-TIMELINE-GAP",
                ExtractionCategory.DATES_DEADLINES.label(),
                "Start date and final calendar deadline",
                RequirementClassification.MISSING,
                null,
                "A relative duration was specified without an explicit start date or fixed calendar deadline."
        ));
    }

    private static String stripStyleModifiers(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String result = text;
        for (Pattern pattern : STYLE_MODIFIER_PATTERNS) {
            result = pattern.matcher(result).replaceAll(" ");
        }
        result = result.replaceAll("\\s*,\\s*,+", ",")
                .replaceAll("\\s+,", ",")
                .replaceAll("^[,\\s-]+|[,\\s-]+$", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
        return result;
    }

    private static List<String> extractStyleModifiers(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> matched = new ArrayList<>();
        for (Pattern pattern : STYLE_MODIFIER_PATTERNS) {
            Matcher m = pattern.matcher(text);
            while (m.find()) {
                String token = m.group().trim();
                boolean duplicate = matched.stream().anyMatch(existing -> existing.equalsIgnoreCase(token));
                if (!duplicate) {
                    matched.add(token);
                }
            }
        }
        return matched;
    }

    private static boolean hasConcreteCore(String stripped) {
        if (stripped == null || stripped.isBlank() || stripped.length() < 3) {
            return false;
        }
        String[] tokens = stripped.toLowerCase(Locale.ROOT).split("[^a-z0-9-]+");
        for (String token : tokens) {
            if (token.length() >= 3 && !NON_CONCRETE_AESTHETIC_WORDS.contains(token)
                    && !Set.of("and", "with", "for", "the", "app").contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static String formatDurationDescription(String matchedDuration) {
        Matcher m = Pattern.compile("(\\d+)\\s*(?:-|\\s)\\s*(?:calendar\\s+|business\\s+|working\\s+)?(day|week|month)s?", Pattern.CASE_INSENSITIVE)
                .matcher(matchedDuration);
        if (m.find()) {
            return m.group(1) + "-" + m.group(2).toLowerCase(Locale.ROOT) + " duration";
        }
        return capitalizeLeading(matchedDuration);
    }

    private static boolean isDuplicateModifier(Requirement candidate, Set<String> seenSplitModifiers) {
        if (candidate.id() == null || (!candidate.id().endsWith("-MOD") && !candidate.id().endsWith("-PERF-MOD"))) {
            return false;
        }
        String key = EvidenceMatcher.normalizeText(candidate.evidence() + "::" + candidate.description());
        return !seenSplitModifiers.add(key);
    }

    private static String capitalizeLeading(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String safeStr(String value) {
        return value == null ? "" : value;
    }

    private static boolean isExplicitlyAbsent(Requirement item) {
        return matchesAny(item.description(), ABSENCE_PATTERNS)
                || matchesAny(item.explanation(), ABSENCE_PATTERNS);
    }

    private static boolean hasUncertaintyOrConflict(Requirement item) {
        return matchesAny(item.evidence(), UNCERTAINTY_OR_CONFLICT_PATTERNS)
                || matchesAny(item.description(), UNCERTAINTY_OR_CONFLICT_PATTERNS);
    }

    private static boolean hasStyleModifier(Requirement item) {
        return matchesAny(item.evidence(), STYLE_MODIFIER_PATTERNS)
                || matchesAny(item.description(), STYLE_MODIFIER_PATTERNS);
    }

    private static boolean isIncompleteTimeline(Requirement item) {
        return matchesAny(item.evidence(), INCOMPLETE_TIMELINE_PATTERNS)
                || matchesAny(item.description(), INCOMPLETE_TIMELINE_PATTERNS);
    }

    private static Optional<String> findIncompleteTimelinePhrase(String originalRequest) {
        if (originalRequest == null || originalRequest.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = SOURCE_INCOMPLETE_TIMELINE_PHRASE.matcher(originalRequest);
        if (matcher.find()) {
            return Optional.of(matcher.group().trim());
        }
        return Optional.empty();
    }

    private static boolean matchesAny(String text, List<Pattern> patterns) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (Pattern pattern : patterns) {
            if (pattern.matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    private static String appendNote(String explanation, String note) {
        if (explanation == null || explanation.isBlank()) {
            return note;
        }
        if (explanation.contains(note)) {
            return explanation;
        }
        return explanation + " (" + note + ")";
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    record ClassificationResult(
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Requirement> missing,
            Map<String, String> mergedIdRemap,
            Map<String, List<String>> preservedEvidenceQuotesById
    ) {
        ClassificationResult(
                List<Requirement> confirmed,
                List<Requirement> unclear,
                List<Requirement> missing
        ) {
            this(confirmed, unclear, missing, Map.of(), Map.of());
        }
    }
}
