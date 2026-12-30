package com.briefready.analysis;

import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects obvious conflicts across deadlines, responsibilities, feature constraints,
 * and scope statements strictly from grounded source statements. Never chooses a winner.
 */
final class ContradictionDetector {

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?;\\n])\\s+|\\n+");

    private static final Pattern DEADLINE_PHRASE = Pattern.compile(
            "\\b(?:in|within)\\s+\\d+\\s+(?:days?|weeks?|months?)\\b"
                    + "|\\b(?:by|before|deadline(?:\\s+is)?|due|launch(?:ing)?(?:\\s+by)?)\\s+"
                    + "(?:(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s+\\d{4})?|q[1-4](?:\\s+\\d{4})?|end of (?:the )?(?:week|month|quarter|year))\\b"
                    + "|\\b(?:no\\s+(?:fixed|hard|set)\\s+deadline|flexible\\s+timeline|asap)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CLIENT_OWNERSHIP = Pattern.compile(
            "\\b(?:client(?:\\s+(?:team|staff|company))?|we|our\\s+(?:(?:it|engineering|ops|marketing)\\s+team|team|it|staff|marketing|company))\\s+(?:will|shall|should|must|to)?\\s*"
                    + "(?:provide|supply|own|manage|handle|host|write|create|deliver|maintain|deploy)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern VENDOR_OWNERSHIP = Pattern.compile(
            "\\b(?:vendor|agency|contractor|developer|you|your\\s+(?:team|company)|briefready|the\\s+team)\\s+(?:will|shall|should|must|to)?\\s*"
                    + "(?:provide|supply|own|manage|handle|host|write|create|deliver|maintain|deploy)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NEGATION_CONSTRAINT = Pattern.compile(
            "\\b(?:no|without|exclude(?:s|d)?|avoid|(?:must|do|should)\\s+not|cannot|can't|never|out\\s+of\\s+scope|zero)\\s+([a-z0-9\\s-]{3,45})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern POSITIVE_INCLUSION = Pattern.compile(
            "\\b(?:must|should|need\\s+to|will|include(?:s|d)?|require(?:s|d)?|sync(?:ing)?\\s+with|integrate\\s+with|support(?:s|ing)?)\\s+([a-z0-9\\s-]{3,45})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MINIMAL_SCOPE = Pattern.compile(
            "\\b(?:mvp\\s+only|phase\\s+1\\s+only|keep\\s+it\\s+(?:simple|lightweight|minimal)|only\\s+(?:core|basic)|no\\s+external\\s+integrations?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXPANSIVE_SCOPE = Pattern.compile(
            "\\b(?:full\\s+enterprise|all\\s+(?:features|modules)|sync\\s+(?:with|invoices?\\s+to)\\s+\\w+|native\\s+(?:ios|android)\\s+apps?|multi-tenant\\s+erp|everything\\s+included)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<String> OWNERSHIP_TOPICS = List.of(
            "hosting", "host", "deploy", "deployment", "content", "copy", "design", "testing", "qa", "maintenance", "data"
    );

    private static final List<List<String>> CONSTRAINT_TOPIC_GROUPS = List.of(
            List.of("integration", "integrations", "integrate", "integrates", "integrating", "sync", "syncs", "syncing", "quickbooks", "api"),
            List.of("mobile", "ios", "android"),
            List.of("offline", "local-only"),
            List.of("cloud", "online"),
            List.of("login", "auth", "authentication", "sso"),
            List.of("payment", "payments", "billing", "stripe"),
            List.of("analytics", "reporting", "dashboard")
    );

    private ContradictionDetector() {
    }

    static DetectionResult detect(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Contradiction> rawContradictions
    ) {
        return detect(originalRequest, confirmedRequirements, unclearRequirements, rawContradictions, Set.of());
    }

    static DetectionResult detect(
            String originalRequest,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Contradiction> rawContradictions,
            Set<String> suppressedPairKeys
    ) {
        List<Contradiction> detected = new ArrayList<>();
        Set<String> seenPairs = new LinkedHashSet<>(suppressedPairKeys == null ? Set.of() : suppressedPairKeys);
        List<String> clauses = splitClauses(originalRequest);

        detectDeadlineConflicts(originalRequest, clauses, confirmedRequirements, unclearRequirements, detected, seenPairs);
        detectResponsibilityConflicts(clauses, detected, seenPairs);
        detectConstraintConflicts(clauses, detected, seenPairs);
        detectScopeConflicts(clauses, detected, seenPairs);
        mergeValidProviderContradictions(originalRequest, rawContradictions, detected, seenPairs);

        Set<String> conflictedExcerpts = new LinkedHashSet<>();
        for (Contradiction c : detected) {
            for (String stmt : c.conflictingStatements()) {
                conflictedExcerpts.add(EvidenceMatcher.normalizeText(stmt));
            }
        }

        List<Requirement> updatedConfirmed = new ArrayList<>();
        List<Requirement> updatedUnclear = new ArrayList<>(safeList(unclearRequirements));

        for (Requirement req : safeList(confirmedRequirements)) {
            if (isImpactedByConflict(req, conflictedExcerpts)) {
                updatedUnclear.add(new Requirement(
                        req.id(),
                        req.category(),
                        req.description(),
                        RequirementClassification.UNCLEAR,
                        req.evidence(),
                        appendConflictNote(req.explanation())
                ));
            } else {
                updatedConfirmed.add(req);
            }
        }

        return new DetectionResult(
                List.copyOf(detected),
                List.copyOf(updatedConfirmed),
                List.copyOf(updatedUnclear)
        );
    }

    private static void detectDeadlineConflicts(
            String originalRequest,
            List<String> clauses,
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Contradiction> detected,
            Set<String> seenPairs
    ) {
        List<MatchedPhrase> matches = new ArrayList<>();
        Matcher matcher = DEADLINE_PHRASE.matcher(originalRequest);
        while (matcher.find()) {
            String phrase = matcher.group().trim();
            String clause = findContainingClause(clauses, phrase).orElse(phrase);
            matches.add(new MatchedPhrase(EvidenceMatcher.normalizeText(phrase), clause));
        }

        for (Requirement req : combine(confirmed, unclear)) {
            if (ExtractionCategory.DATES_DEADLINES.label().equals(req.category())
                    && req.evidence() != null
                    && !req.evidence().isBlank()
                    && DEADLINE_PHRASE.matcher(req.evidence()).find()
                    && EvidenceMatcher.containsEvidence(originalRequest, req.evidence())) {
                String normalized = EvidenceMatcher.normalizeText(req.evidence());
                boolean alreadyTracked = matches.stream().anyMatch(m ->
                        m.normalizedKey().contains(normalized) || normalized.contains(m.normalizedKey()));
                if (!alreadyTracked) {
                    matches.add(new MatchedPhrase(normalized, req.evidence().trim()));
                }
            }
        }

        if (matches.size() < 2) {
            return;
        }

        MatchedPhrase first = matches.get(0);
        for (int i = 1; i < matches.size(); i++) {
            MatchedPhrase other = matches.get(i);
            if (!first.normalizedKey().equals(other.normalizedKey())
                    && !first.clause().equalsIgnoreCase(other.clause())) {
                addContradiction(
                        detected,
                        seenPairs,
                        "Conflicting deadline statements detected in the client request.",
                        first.clause(),
                        other.clause(),
                        "High impact on delivery schedule; neither timeline can be confirmed without client clarification."
                );
                break;
            }
        }
    }

    private static void detectResponsibilityConflicts(
            List<String> clauses,
            List<Contradiction> detected,
            Set<String> seenPairs
    ) {
        List<String> clientClauses = clauses.stream()
                .filter(c -> CLIENT_OWNERSHIP.matcher(c).find())
                .toList();
        List<String> vendorClauses = clauses.stream()
                .filter(c -> VENDOR_OWNERSHIP.matcher(c).find())
                .toList();

        for (String clientClause : clientClauses) {
            for (String vendorClause : vendorClauses) {
                if (clientClause.equalsIgnoreCase(vendorClause)) {
                    continue;
                }
                if (sharesTopic(clientClause, vendorClause, OWNERSHIP_TOPICS)) {
                    addContradiction(
                            detected,
                            seenPairs,
                            "Conflicting responsibility ownership statements detected.",
                            clientClause,
                            vendorClause,
                            "High risk of missed handoffs or duplicated effort until ownership is clarified."
                    );
                }
            }
        }
    }

    private static void detectConstraintConflicts(
            List<String> clauses,
            List<Contradiction> detected,
            Set<String> seenPairs
    ) {
        List<String> negated = clauses.stream()
                .filter(c -> NEGATION_CONSTRAINT.matcher(c).find())
                .toList();
        List<String> positive = clauses.stream()
                .filter(c -> POSITIVE_INCLUSION.matcher(c).find())
                .toList();

        for (String negClause : negated) {
            for (String posClause : positive) {
                if (negClause.equalsIgnoreCase(posClause)) {
                    continue;
                }
                if (sharesTopicGroup(negClause, posClause, CONSTRAINT_TOPIC_GROUPS)
                        || sharesSpecificConstraintTarget(negClause, posClause)) {
                    addContradiction(
                            detected,
                            seenPairs,
                            "Conflicting feature constraint statements detected.",
                            negClause,
                            posClause,
                            "Feature boundary is contradictory; work cannot proceed safely until the constraint is resolved."
                    );
                }
            }
        }
    }

    private static void detectScopeConflicts(
            List<String> clauses,
            List<Contradiction> detected,
            Set<String> seenPairs
    ) {
        List<String> minimalClauses = clauses.stream()
                .filter(c -> MINIMAL_SCOPE.matcher(c).find())
                .toList();
        List<String> expansiveClauses = clauses.stream()
                .filter(c -> EXPANSIVE_SCOPE.matcher(c).find())
                .toList();

        for (String minimal : minimalClauses) {
            for (String expansive : expansiveClauses) {
                if (minimal.equalsIgnoreCase(expansive)) {
                    continue;
                }
                addContradiction(
                        detected,
                        seenPairs,
                        "Conflicting scope boundary statements detected.",
                        minimal,
                        expansive,
                        "High scope-creep risk; minimal MVP boundary conflicts with expanded capability requests."
                );
            }
        }
    }

    private static void mergeValidProviderContradictions(
            String originalRequest,
            List<Contradiction> rawContradictions,
            List<Contradiction> detected,
            Set<String> seenPairs
    ) {
        for (Contradiction raw : safeList(rawContradictions)) {
            if (raw == null || raw.conflictingStatements() == null || raw.conflictingStatements().size() < 2) {
                continue;
            }
            List<String> groundedStatements = new ArrayList<>();
            for (String stmt : raw.conflictingStatements()) {
                Optional<EvidenceMatcher.TextSpan> span = EvidenceMatcher.findSpan(originalRequest, stmt);
                if (span.isPresent()) {
                    groundedStatements.add(span.get().matchedSlice());
                }
            }
            if (groundedStatements.size() >= 2) {
                String s1 = groundedStatements.get(0);
                String s2 = groundedStatements.get(1);
                if (!EvidenceMatcher.normalizeText(s1).equals(EvidenceMatcher.normalizeText(s2))) {
                    addContradiction(
                            detected,
                            seenPairs,
                            raw.description(),
                            s1,
                            s2,
                            raw.impact()
                    );
                }
            }
        }
    }

    private static boolean sharesSpecificConstraintTarget(String negClause, String posClause) {
        Matcher negMatcher = NEGATION_CONSTRAINT.matcher(negClause);
        if (!negMatcher.find()) {
            return false;
        }
        String negTarget = EvidenceMatcher.normalizeText(negMatcher.group(1));
        String posNorm = EvidenceMatcher.normalizeText(posClause);
        for (String token : negTarget.split("\\s+")) {
            if (token.length() >= 4 && !isStopWord(token) && posNorm.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sharesTopicGroup(String first, String second, List<List<String>> groups) {
        String a = EvidenceMatcher.normalizeText(first);
        String b = EvidenceMatcher.normalizeText(second);
        for (List<String> group : groups) {
            boolean inA = group.stream().anyMatch(word -> containsWord(a, word));
            boolean inB = group.stream().anyMatch(word -> containsWord(b, word));
            if (inA && inB) {
                return true;
            }
        }
        return false;
    }

    private static boolean sharesTopic(String first, String second, List<String> topics) {
        String a = EvidenceMatcher.normalizeText(first);
        String b = EvidenceMatcher.normalizeText(second);
        for (String topic : topics) {
            if (containsWord(a, topic) && containsWord(b, topic)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsWord(String text, String word) {
        return Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(text).find();
    }

    private static boolean isStopWord(String token) {
        return Set.of("that", "this", "with", "from", "will", "must", "only", "external", "feature", "features")
                .contains(token);
    }

    private static boolean isImpactedByConflict(Requirement req, Set<String> conflictedExcerpts) {
        if (conflictedExcerpts.isEmpty() || req.evidence() == null || req.evidence().isBlank()) {
            return false;
        }
        String normalizedEvidence = EvidenceMatcher.normalizeText(req.evidence());
        for (String excerpt : conflictedExcerpts) {
            if (excerpt.contains(normalizedEvidence) || normalizedEvidence.contains(excerpt)) {
                return true;
            }
        }
        return false;
    }

    private static String appendConflictNote(String explanation) {
        String note = "Flagged as UNCLEAR due to conflicting statements in the request; client clarification required.";
        if (explanation == null || explanation.isBlank()) {
            return note;
        }
        if (explanation.contains(note)) {
            return explanation;
        }
        return explanation + " (" + note + ")";
    }

    static String canonicalPairKey(String firstStatement, String secondStatement) {
        String n1 = EvidenceMatcher.normalizeText(firstStatement);
        String n2 = EvidenceMatcher.normalizeText(secondStatement);
        return n1.compareTo(n2) <= 0 ? n1 + "||" + n2 : n2 + "||" + n1;
    }

    private static void addContradiction(
            List<Contradiction> detected,
            Set<String> seenPairs,
            String description,
            String firstStatement,
            String secondStatement,
            String impact
    ) {
        String s1 = firstStatement.trim();
        String s2 = secondStatement.trim();
        String pairKey = canonicalPairKey(s1, s2);
        if (!seenPairs.add(pairKey)) {
            return;
        }
        String id = "CON-" + (detected.size() + 1);
        detected.add(new Contradiction(id, description, List.of(s1, s2), impact));
    }

    private static List<String> splitClauses(String originalRequest) {
        if (originalRequest == null || originalRequest.isBlank()) {
            return List.of();
        }
        List<String> clauses = new ArrayList<>();
        for (String sentence : SENTENCE_SPLIT.split(originalRequest.trim())) {
            String trimmed = sentence.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] contrastParts = trimmed.split(",\\s+(?=(?:though|although|but|however|yet|while|even\\s+though)\\b)|\\s+(?=even\\s+though\\b)");
            for (String part : contrastParts) {
                String clean = part.trim().replaceAll("[,.;]+$", "").trim();
                if (!clean.isEmpty()) {
                    clauses.add(clean);
                }
            }
        }
        return clauses;
    }

    private static Optional<String> findContainingClause(List<String> clauses, String phrase) {
        String normalizedPhrase = EvidenceMatcher.normalizeText(phrase);
        for (String clause : clauses) {
            if (EvidenceMatcher.normalizeText(clause).contains(normalizedPhrase)) {
                return Optional.of(clause);
            }
        }
        return Optional.empty();
    }

    private static List<Requirement> combine(List<Requirement> first, List<Requirement> second) {
        List<Requirement> combined = new ArrayList<>();
        combined.addAll(safeList(first));
        combined.addAll(safeList(second));
        return combined;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    private record MatchedPhrase(String normalizedKey, String clause) {
    }

    record DetectionResult(
            List<Contradiction> contradictions,
            List<Requirement> updatedConfirmed,
            List<Requirement> updatedUnclear
    ) {
    }
}
