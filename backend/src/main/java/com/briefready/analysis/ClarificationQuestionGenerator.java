package com.briefready.analysis;

import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
                           
/**
 * Generates prioritized clarification questions strictly grounded in validated
 * contradictions, {@code UNCLEAR} items, and {@code MISSING} items derived from the client's actual request.
 * <p>
 * Priority rules:
 * <ul>
 *   <li>{@code HIGH}: Scope blockers, deadline conflicts, and missing critical deliverables.</li>
 *   <li>{@code MEDIUM}: Responsibilities, content requirements, design details, and non-blocking constraints.</li>
 *   <li>{@code LOW}: Non-blocking preferences and optional enhancements.</li>
 * </ul>
 */     
final class ClarificationQuestionGenerator {

    private static final Pattern NON_BLOCKING_PREFERENCE_PATTERN = Pattern.compile(
            "\\b(?:nice[-\\s]to[-\\s]have|optional(?:ly)?|prefer(?:red|ence|ably)?|if\\s+possible"
                    + "|future\\s+phase|post[-\\s]mvp|phase\\s+2|eventually|bonus|wishlist|cosmetic|non[-\\s]blocking)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DESIGN_DETAIL_PATTERN = Pattern.compile(
            "\\b(?:design|ui|ux|branding|brand|logo|layout|wireframe|mockup|figma"
                    + "|palette|color\\s+scheme|typography|font|visual\\s+style|theme|styling)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SCOPE_BLOCKER_PATTERN = Pattern.compile(
            "\\b(?:blocker|blocking|critical|core|integration|integrations|compliance|gdpr|hipaa|pci"
                    + "|security|authentication|auth|sso|payment|payments|kickoff|scope)\\b",
            Pattern.CASE_INSENSITIVE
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

    private static final Pattern LEADING_VERB_SCAFFOLD = Pattern.compile(
            "^(?:please\\s+)?(?:clarify|define|specify|confirm|determine|decide|establish|identify)\\s+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TRAILING_ABSENCE_PHRASE = Pattern.compile(
            "(?:\\s+(?:is|are|was|were))?\\s*(?:not\\s+(?:mentioned|specified|provided|defined|stated|decided|set|confirmed)|unspecified|undecided|unassigned|omitted|missing(?:\\s+from\\s+(?:the\\s+)?request)?)$",
            Pattern.CASE_INSENSITIVE
    );

    private ClarificationQuestionGenerator() {
    }

    static List<ClarificationQuestion> generate(
            String originalRequest,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Contradiction> contradictions,
            List<ClarificationQuestion> rawQuestions
    ) {
        return generate(originalRequest, unclearRequirements, missingDecisions, contradictions, null, rawQuestions);
    }

    static List<ClarificationQuestion> generate(
            String originalRequest,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Contradiction> contradictions,
            ReadinessAssessment readinessAssessment,
            List<ClarificationQuestion> rawQuestions
    ) {
        return generate(
                originalRequest,
                List.of(),
                unclearRequirements,
                missingDecisions,
                contradictions,
                readinessAssessment,
                rawQuestions
        );
    }

    static List<ClarificationQuestion> generate(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Contradiction> contradictions,
            ReadinessAssessment readinessAssessment,
            List<ClarificationQuestion> rawQuestions
    ) {
        List<QuestionCandidate> candidates = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        Set<String> seenQuestions = new LinkedHashSet<>();
        Set<String> coveredCategories = new LinkedHashSet<>();

        for (Contradiction contradiction : safeList(contradictions)) {
            if (contradiction.conflictingStatements().size() < 2) {
                continue;
            }
            String first = contradiction.conflictingStatements().get(0);
            String second = contradiction.conflictingStatements().get(1);
            String key = dedupeKey("contradiction", first + "||" + second);
            if (!seenKeys.add(key)) {
                continue;
            }
            String questionText = buildContradictionQuestion(first, second);
            String reason = buildContradictionReason(contradiction);
            addCandidate(candidates, seenQuestions, QuestionPriority.HIGH, questionText, reason);
            markContradictionCoveredCategories(contradiction.description(), coveredCategories);
        }

        for (Requirement unclear : safeList(unclearRequirements)) {
            String key = dedupeKey(unclear.category(), unclear.description());
            String semanticTopic = SemanticDeduplicationSupport.unresolvedSemanticKey(unclear.description());
            if (!seenKeys.add(key) || (!semanticTopic.isEmpty() && !seenKeys.add("topic::" + semanticTopic))) {
                continue;
            }
            QuestionPriority priority = priorityForUnclear(unclear);
            String questionText = buildUnclearQuestion(originalRequest, unclear);
            String reason = buildUnclearReason(originalRequest, unclear, priority);
            addCandidate(candidates, seenQuestions, priority, questionText, reason);
            if (unclear.category() != null) {
                coveredCategories.add(ExtractionCategory.normalize(unclear.category()));
            }
        }

        for (Requirement missing : safeList(missingDecisions)) {
            String key = dedupeKey(missing.category(), missing.description());
            String semanticTopic = SemanticDeduplicationSupport.unresolvedSemanticKey(missing.description());
            if (!seenKeys.add(key) || (!semanticTopic.isEmpty() && !seenKeys.add("topic::" + semanticTopic))) {
                continue;
            }
            QuestionPriority priority = priorityForMissing(missing);
            String questionText = buildMissingQuestion(missing);
            String reason = buildMissingReason(missing, priority);
            addCandidate(candidates, seenQuestions, priority, questionText, reason);
            if (missing.category() != null) {
                coveredCategories.add(ExtractionCategory.normalize(missing.category()));
            }
        }

        appendReadinessGapQuestions(readinessAssessment, coveredCategories, seenKeys, seenQuestions, candidates);
        appendDomainDiscoveryQuestions(
                originalRequest,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                seenKeys,
                seenQuestions,
                candidates
        );

        if (candidates.isEmpty()) {
            for (ClarificationQuestion raw : safeList(rawQuestions)) {
                if (raw == null || raw.question() == null || raw.question().isBlank()) {
                    continue;
                }
                if (EvidenceMatcher.containsEvidence(originalRequest, raw.reason())
                        || referencesRequestTerms(originalRequest, raw.question())) {
                    QuestionPriority priority = raw.priority() != null ? raw.priority() : QuestionPriority.MEDIUM;
                    addCandidate(candidates, seenQuestions, priority, raw.question().trim(), raw.reason());
                }
            }
        }

        candidates.sort(Comparator.comparingInt(c -> priorityRank(c.priority())));

        List<ClarificationQuestion> result = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            QuestionCandidate candidate = candidates.get(i);
            result.add(new ClarificationQuestion(
                    "Q-" + (i + 1),
                    candidate.question(),
                    candidate.priority(),
                    candidate.reason()
            ));
        }
        return List.copyOf(result);
    }

    private static void appendDomainDiscoveryQuestions(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            Set<String> seenKeys,
            Set<String> seenQuestions,
            List<QuestionCandidate> candidates
    ) {
        if (confirmedRequirements == null || confirmedRequirements.isEmpty()) {
            return;
        }
        StringBuilder confirmedText = new StringBuilder();
        for (Requirement req : confirmedRequirements) {
            if (req != null && req.description() != null) {
                confirmedText.append(' ').append(req.description());
            }
        }
        String combinedConfirmed = (safeText(originalRequest) + " " + confirmedText).trim();
        if (ECOMMERCE_EXCLUDE_PATTERN.matcher(combinedConfirmed).find()
                || !ECOMMERCE_SIGNAL_PATTERN.matcher(combinedConfirmed).find()) {
            return;
        }

        String unresolvedAndConfirmed = combinedConfirmed
                + " " + collectDescriptions(unclearRequirements)
                + " " + collectDescriptions(missingDecisions);

        if (!PAYMENT_EXCLUDE_PATTERN.matcher(combinedConfirmed).find()
                && !PAYMENT_PROVIDER_CONFIRMED_PATTERN.matcher(confirmedText.toString()).find()
                && !PAYMENT_PROVIDER_CONFIRMED_PATTERN.matcher(safeText(originalRequest)).find()
                && !alreadyCoversPaymentDecision(unclearRequirements, missingDecisions)
                && seenKeys.add("topic::payment_methods")) {
            addCandidate(
                    candidates,
                    seenQuestions,
                    QuestionPriority.HIGH,
                    "Which payment gateway or checkout provider should we support (e.g., Stripe, Razorpay, Cashfree, or PayPal)?",
                    "E-commerce payment provider selection is not yet confirmed and affects checkout, webhooks, and currency support."
            );
        }

        if (!DIGITAL_OR_NO_SHIPPING_PATTERN.matcher(combinedConfirmed).find()
                && !SHIPPING_MENTIONED_PATTERN.matcher(unresolvedAndConfirmed).find()
                && seenKeys.add("topic::fulfillment")) {
            addCandidate(
                    candidates,
                    seenQuestions,
                    QuestionPriority.MEDIUM,
                    "How should shipping and fulfillment work (physical shipping rates/carriers, local delivery, or digital downloads)?",
                    "E-commerce shipping and fulfillment rules determine address capture, carrier/flat-rate calculation, and order flows."
            );
        }
    }

    private static boolean alreadyCoversPaymentDecision(
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions
    ) {
        for (Requirement req : safeList(unclearRequirements)) {
            if (req != null && req.description() != null
                    && req.description().toLowerCase().contains("payment")) {
                return true;
            }
        }
        for (Requirement req : safeList(missingDecisions)) {
            if (req != null && req.description() != null
                    && req.description().toLowerCase().contains("payment")) {
                return true;
            }
        }
        return false;
    }

    private static String collectDescriptions(List<Requirement> requirements) {
        StringBuilder sb = new StringBuilder();
        for (Requirement req : safeList(requirements)) {
            if (req != null && req.description() != null) {
                sb.append(' ').append(req.description());
            }
        }
        return sb.toString();
    }

    private static String safeText(String text) {
        return text == null ? "" : text;
    }

    private static void appendReadinessGapQuestions(
            ReadinessAssessment readiness,
            Set<String> coveredCategories,
            Set<String> seenKeys,
            Set<String> seenQuestions,
            List<QuestionCandidate> candidates
    ) {
        if (readiness == null) {
            return;
        }
        addGapIfUncovered(
                readiness.scope(),
                Set.of(
                        ExtractionCategory.PROJECT_TYPE.label(),
                        ExtractionCategory.FEATURES.label(),
                        ExtractionCategory.CONTENT_REQUIREMENTS.label()
                ),
                QuestionPriority.HIGH,
                "Which core features and user workflows need to be included for launch?",
                readiness.reasonFor("scope"),
                "Project scope needs confirmation before kickoff.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
        addGapIfUncovered(
                readiness.deliverables(),
                Set.of(ExtractionCategory.DELIVERABLES.label()),
                QuestionPriority.HIGH,
                "Which specific deliverables or modules should be included at handoff?",
                readiness.reasonFor("deliverables"),
                "Expected deliverables are not yet confirmed.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
        addGapIfUncovered(
                readiness.timeline(),
                Set.of(ExtractionCategory.DATES_DEADLINES.label()),
                QuestionPriority.HIGH,
                "What target launch date or key milestones are you aiming for?",
                readiness.reasonFor("timeline"),
                "Target launch dates have not been set yet.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
        addGapIfUncovered(
                readiness.responsibilities(),
                Set.of(ExtractionCategory.RESPONSIBILITIES.label()),
                QuestionPriority.MEDIUM,
                "Who will handle content, hosting, and ongoing maintenance after launch?",
                readiness.reasonFor("responsibilities"),
                "Ownership between teams is still open.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
        addGapIfUncovered(
                readiness.constraints(),
                Set.of(ExtractionCategory.CONSTRAINTS.label()),
                QuestionPriority.MEDIUM,
                "Are there any budget, hosting, security, or compliance limits we should work within?",
                readiness.reasonFor("constraints"),
                "Budget or technical limits have not been specified.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
        addGapIfUncovered(
                readiness.acceptanceCriteria(),
                Set.of(ExtractionCategory.ACCEPTANCE_CRITERIA.label()),
                QuestionPriority.HIGH,
                "What testing standards or sign-off criteria must pass before launch?",
                readiness.reasonFor("acceptanceCriteria"),
                "Launch sign-off criteria have not been defined yet.",
                coveredCategories,
                seenKeys,
                seenQuestions,
                candidates
        );
    }

    private static void addGapIfUncovered(
            ReadinessStatus status,
            Set<String> expectedCategories,
            QuestionPriority priority,
            String question,
            String readinessReason,
            String fallbackReason,
            Set<String> coveredCategories,
            Set<String> seenKeys,
            Set<String> seenQuestions,
            List<QuestionCandidate> candidates
    ) {
        if (status == null || status == ReadinessStatus.READY) {
            return;
        }
        for (String category : expectedCategories) {
            if (coveredCategories.contains(category)) {
                return;
            }
        }
        String key = dedupeKey("readiness-gap", String.join(",", expectedCategories));
        if (!seenKeys.add(key)) {
            return;
        }
        String reason = (readinessReason != null && !readinessReason.isBlank())
                ? readinessReason
                : fallbackReason;
        addCandidate(candidates, seenQuestions, priority, question, reason);
    }

    private static void markContradictionCoveredCategories(String description, Set<String> coveredCategories) {
        if (description == null) {
            return;
        }
        String lower = EvidenceMatcher.normalizeText(description);
        if (lower.contains("deadline") || lower.contains("timeline") || lower.contains("date") || lower.contains("schedule")) {
            coveredCategories.add(ExtractionCategory.DATES_DEADLINES.label());
        }
        if (lower.contains("responsibility") || lower.contains("ownership")) {
            coveredCategories.add(ExtractionCategory.RESPONSIBILITIES.label());
        }
        if (lower.contains("constraint")) {
            coveredCategories.add(ExtractionCategory.CONSTRAINTS.label());
        }
        if (lower.contains("scope") || lower.contains("feature")) {
            coveredCategories.add(ExtractionCategory.FEATURES.label());
        }
        if (lower.contains("deliverable")) {
            coveredCategories.add(ExtractionCategory.DELIVERABLES.label());
        }
    }

    private static QuestionPriority priorityForUnclear(Requirement unclear) {
        if (isNonBlockingPreference(unclear)) {
            return QuestionPriority.LOW;
        }
        String category = unclear.category();
        if (isDesignDetail(unclear)) {
            return QuestionPriority.MEDIUM;
        }
        if (ExtractionCategory.PROJECT_TYPE.label().equals(category)
                || ExtractionCategory.DELIVERABLES.label().equals(category)
                || ExtractionCategory.FEATURES.label().equals(category)
                || ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
            return QuestionPriority.HIGH;
        }
        if (ExtractionCategory.CONSTRAINTS.label().equals(category) && hasScopeBlockerSignal(unclear)) {
            return QuestionPriority.HIGH;
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)
                || ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category)
                || ExtractionCategory.CONSTRAINTS.label().equals(category)
                || ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(category)) {
            return QuestionPriority.MEDIUM;
        }
        return QuestionPriority.MEDIUM;
    }

    private static QuestionPriority priorityForMissing(Requirement missing) {
        if (isNonBlockingPreference(missing)) {
            return QuestionPriority.LOW;
        }
        String category = missing.category();
        if (ExtractionCategory.PROJECT_TYPE.label().equals(category)
                || ExtractionCategory.DELIVERABLES.label().equals(category)
                || ExtractionCategory.FEATURES.label().equals(category)
                || ExtractionCategory.DATES_DEADLINES.label().equals(category)
                || ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(category)) {
            return QuestionPriority.HIGH;
        }
        if (ExtractionCategory.CONSTRAINTS.label().equals(category) && hasScopeBlockerSignal(missing)) {
            return QuestionPriority.HIGH;
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)
                || ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category)
                || ExtractionCategory.CONSTRAINTS.label().equals(category)
                || isDesignDetail(missing)) {
            return QuestionPriority.MEDIUM;
        }
        return QuestionPriority.MEDIUM;
    }

    private static boolean isNonBlockingPreference(Requirement item) {
        if (ExtractionCategory.DATES_DEADLINES.label().equals(item.category())
                || ExtractionCategory.DELIVERABLES.label().equals(item.category())
                || ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(item.category())) {
            return false;
        }
        return matchesAny(NON_BLOCKING_PREFERENCE_PATTERN, item.description(), item.evidence(), item.explanation());
    }

    private static boolean isDesignDetail(Requirement item) {
        if ("Design Details".equalsIgnoreCase(item.category()) || "Design".equalsIgnoreCase(item.category())) {
            return true;
        }
        return matchesAny(DESIGN_DETAIL_PATTERN, item.description(), item.evidence())
                && !ExtractionCategory.DELIVERABLES.label().equals(item.category())
                && !ExtractionCategory.DATES_DEADLINES.label().equals(item.category())
                && !ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(item.category());
    }

    private static boolean hasScopeBlockerSignal(Requirement item) {
        return matchesAny(SCOPE_BLOCKER_PATTERN, item.description(), item.evidence(), item.explanation());
    }

    private static boolean matchesAny(Pattern pattern, String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank() && pattern.matcher(value).find()) {
                return true;
            }
        }
        return false;
    }

    private static void addCandidate(
            List<QuestionCandidate> candidates,
            Set<String> seenQuestions,
            QuestionPriority priority,
            String question,
            String reason
    ) {
        String normalizedQuestion = EvidenceMatcher.normalizeText(question);
        if (!normalizedQuestion.isEmpty() && seenQuestions.add(normalizedQuestion)) {
            candidates.add(new QuestionCandidate(priority, question.trim(), cleanText(reason)));
        }
    }

    private static String buildContradictionQuestion(String first, String second) {
        return "You mentioned both \"" + first + "\" and \"" + second + "\" — which option should we plan around?";
    }

    private static String buildContradictionReason(Contradiction contradiction) {
        return cleanText(contradiction.description()) + " " + cleanText(contradiction.impact());
    }

    private static String buildUnclearQuestion(String originalRequest, Requirement unclear) {
        String topic = normalizeTopic(unclear.description());
        String category = ExtractionCategory.normalize(unclear.category());
        boolean hasQuote = unclear.evidence() != null
                && !unclear.evidence().isBlank()
                && EvidenceMatcher.containsEvidence(originalRequest, unclear.evidence());

        if (hasQuote) {
            String quote = cleanText(unclear.evidence());
            boolean quoteCoversTopic = quoteCoversTopic(quote, topic);
            String extraTopic = stripDuplicateLeadingQuote(quote, topic);

            if (ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
                if (quoteCoversTopic || extraTopic.isEmpty()) {
                    return "You mentioned \"" + quote + "\" — what exact target date or milestone schedule should we plan for?";
                }
                return "You mentioned \"" + quote + "\" — what target date applies to " + extraTopic + "?";
            }
            if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)) {
                return (quoteCoversTopic || extraTopic.isEmpty())
                        ? "You mentioned \"" + quote + "\" — who should own this on your side vs. ours?"
                        : "Regarding \"" + quote + "\", who will be responsible for " + extraTopic + "?";
            }
            if (ExtractionCategory.CONSTRAINTS.label().equals(category)) {
                return (quoteCoversTopic || extraTopic.isEmpty())
                        ? "You mentioned \"" + quote + "\" — what specific limits or requirements should we follow?"
                        : "Regarding \"" + quote + "\", what exact limits apply to " + extraTopic + "?";
            }
            if ("Design Details".equalsIgnoreCase(category)
                    || topic.contains("\"" + quote + "\"")) {
                return "You mentioned \"" + quote + "\" — what visual or quality expectations do you have in mind?";
            }
            if ("Performance".equalsIgnoreCase(category)) {
                return "You mentioned \"" + quote + "\" — what measurable performance or scalability targets (load time, concurrency, uptime) should we meet?";
            }
            if (quoteCoversTopic || extraTopic.isEmpty()) {
                return "You mentioned \"" + quote + "\" — what specific scope or behavior do you have in mind?";
            }
            return "Regarding \"" + quote + "\", could you clarify " + ensureTrailingQuestionMark(extraTopic);
        }

        if (ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
            return "What exact target date or milestone schedule applies to " + ensureTrailingQuestionMark(topic);
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)) {
            return "Who will be responsible for " + ensureTrailingQuestionMark(topic);
        }
        return "Could you clarify " + ensureTrailingQuestionMark(topic);
    }

    private static String buildMissingQuestion(Requirement missing) {
        String topic = stripTrailingAbsence(normalizeTopic(missing.description()));
        String category = ExtractionCategory.normalize(missing.category());

        if (ExtractionCategory.DATES_DEADLINES.label().equals(category)) {
            if (EvidenceMatcher.normalizeText(topic).contains("start date")) {
                return "What start date and target completion date should we plan around?";
            }
            return "What target launch date or milestone schedule are you aiming for regarding " + ensureTrailingQuestionMark(topic);
        }
        if (ExtractionCategory.DELIVERABLES.label().equals(category)) {
            return "Should " + topic + " be included as a deliverable, and what should it cover?";
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)) {
            return "Who will be responsible for " + ensureTrailingQuestionMark(topic);
        }
        if (ExtractionCategory.ACCEPTANCE_CRITERIA.label().equals(category)) {
            String lower = EvidenceMatcher.normalizeText(topic);
            if (lower.contains("sign-off") || lower.contains("sign off")) {
                return "What specific conditions are needed for " + topic + " before final approval?";
            }
            return "What " + topic + " must be met before final sign-off?";
        }
        if (ExtractionCategory.CONSTRAINTS.label().equals(category)) {
            return "Are there any specific limits or requirements around " + ensureTrailingQuestionMark(topic);
        }
        if (ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category)) {
            return "Who will provide " + topic + ", and in what format?";
        }
        return "Could you confirm what is expected for " + ensureTrailingQuestionMark(topic);
    }

    private static String buildUnclearReason(String originalRequest, Requirement unclear, QuestionPriority priority) {
        String base = cleanText(unclear.explanation());
        String prefix = priority == QuestionPriority.HIGH
                ? "Needed before kickoff"
                : priority == QuestionPriority.LOW
                ? "Helpful preference to confirm"
                : "Needs alignment";
        if (unclear.evidence() != null
                && !unclear.evidence().isBlank()
                && EvidenceMatcher.containsEvidence(originalRequest, unclear.evidence())) {
            return prefix + " based on \"" + cleanText(unclear.evidence()) + "\": " + base;
        }
        return prefix + ": " + base;
    }

    private static String buildMissingReason(Requirement missing, QuestionPriority priority) {
        String base = cleanText(missing.explanation());
        String prefix = priority == QuestionPriority.HIGH
                ? "Missing critical detail"
                : priority == QuestionPriority.LOW
                ? "Optional detail not mentioned"
                : "Not yet specified";
        return prefix + ": " + base;
    }

    private static boolean quoteCoversTopic(String quote, String topic) {
        String normQuote = EvidenceMatcher.normalizeText(quote);
        String normTopic = EvidenceMatcher.normalizeText(topic);
        return normTopic.isEmpty() || normQuote.equals(normTopic) || normQuote.contains(normTopic);
    }

    private static String stripDuplicateLeadingQuote(String quote, String topic) {
        String normQuote = EvidenceMatcher.normalizeText(quote);
        String normTopic = EvidenceMatcher.normalizeText(topic);
        if (normQuote.isEmpty() || normTopic.isEmpty() || !normTopic.startsWith(normQuote)) {
            return topic;
        }
        if (normTopic.length() == normQuote.length()) {
            return "";
        }
        String remainder = normTopic.substring(normQuote.length()).replaceFirst("^[\\s,:;-]+", "").trim();
        return remainder;
    }

    private static String normalizeTopic(String raw) {
        String cleaned = cleanText(raw).replaceAll("[.?]+$", "");
        String stripped = LEADING_VERB_SCAFFOLD.matcher(cleaned).replaceFirst("").trim();
        return lowercaseLeading(stripped.isEmpty() ? cleaned : stripped);
    }

    private static String stripTrailingAbsence(String topic) {
        String stripped = TRAILING_ABSENCE_PHRASE.matcher(topic).replaceFirst("").trim();
        return stripped.isEmpty() ? topic : stripped;
    }

    private static boolean referencesRequestTerms(String originalRequest, String text) {
        if (originalRequest == null || text == null || text.isBlank()) {
            return false;
        }
        String normalizedSource = EvidenceMatcher.normalizeText(originalRequest);
        for (String token : EvidenceMatcher.normalizeText(text).split("\\s+")) {
            if (token.length() >= 5 && normalizedSource.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static int priorityRank(QuestionPriority priority) {
        return switch (priority) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
        };
    }

    private static String dedupeKey(String category, String description) {
        return EvidenceMatcher.normalizeText(category) + "::" + EvidenceMatcher.normalizeText(description);
    }

    private static String cleanText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private static String lowercaseLeading(String value) {
        if (value.isEmpty()) {
            return value;
        }
        if (value.length() > 1 && Character.isUpperCase(value.charAt(0)) && Character.isUpperCase(value.charAt(1))) {
            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }

    private static String ensureTrailingQuestionMark(String text) {
        String trimmed = text.replaceAll("[.?]+$", "");
        return trimmed + "?";
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    private record QuestionCandidate(QuestionPriority priority, String question, String reason) {
    }
}
