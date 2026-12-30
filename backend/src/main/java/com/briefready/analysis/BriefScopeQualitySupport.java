package com.briefready.analysis;

import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.Requirement;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic brief-quality helpers for:
 * <ul>
 *   <li>Splitting compound features/deliverables into concise actionable deliverables while keeping source traceability.</li>
 *   <li>Separating client/stakeholder operational responsibilities from software scope and engineering modules.</li>
 *   <li>Categorizing unresolved design and performance expectations distinctly from core functional scope.</li>
 * </ul>
 */
final class BriefScopeQualitySupport {

    private static final Pattern PERFORMANCE_MODIFIER_PATTERN = Pattern.compile(
            "\\b(?:fast|snappy|scalable|robust|high[-\\s]performance|low[-\\s]latency|ultra[-\\s]fast|lightning[-\\s]fast|performance|scalability|throughput|latency)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DESIGN_MODIFIER_PATTERN = Pattern.compile(
            "\\b(?:modern(?:ized)?|sleek|clean\\s+(?:design|ui|interface|look)|clean|visually\\s+appealing|nice[-\\s]looking|good[-\\s]looking|aesthetic|ui|ux|visual|branding|theme|layout|typography|palette)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CLIENT_RESPONSIBILITY_ACTOR_PATTERN = Pattern.compile(
            "^(?:the\\s+)?(?:client|customer|stakeholder|business\\s+owner|product\\s+owner|owner|client\\s+team|your\\s+team|marketing\\s+team|ops\\s+team)"
                    + "\\s+(?:will\\s+|is\\s+to\\s+|to\\s+|must\\s+|should\\s+|shall\\s+)?"
                    + "(?:provide|provides|provided|supply|supplies|supplied|furnish|prepare|prepares|write|writes|deliver|delivers|manage|manages|own|owns|handle|handles|coordinate|obtain|review|reviews|approve|approves|send|sends|upload|uploads|host|hosts|maintain|maintains|pay\\s+for)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CLIENT_OWNERSHIP_PHRASE_PATTERN = Pattern.compile(
            "\\b(?:client[-\\s]supplied|client[-\\s]provided|client[-\\s]managed|owned\\s+by\\s+(?:the\\s+)?client"
                    + "|hosting\\s+ownership|domain\\s+ownership|content\\s+ownership|copywriting\\s+ownership"
                    + "|client\\s+responsibilit(?:y|ies)|legal\\s+review)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SOFTWARE_NOUN_GUARD_PATTERN = Pattern.compile(
            "\\b(?:portal|app|application|website|platform|dashboard|interface|module|endpoint|api|form|screen|page|system|service|engine|upload\\s+flow)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEADING_FILLER_PATTERN = Pattern.compile(
            "^(?:and\\s+|&\\s+|with\\s+|including\\s+|plus\\s+|a\\s+|an\\s+|the\\s+|build\\s+|create\\s+|develop\\s+|implement\\s+|deliver\\s+|support\\s+|add\\s+)+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAIRED_MODIFIER_CONNECTOR_PATTERN = Pattern.compile(
            "^(?:desktop|mobile|web|ios|android|light|dark|read|write|search|filter|filters|view|edit|create|delete|csv|pdf|excel|email|sms|cards?|upi|wallets?|privacy|security|terms|conditions|clean|modern|fast|scalable|simple|responsive)$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern STANDALONE_FEATURE_NOUN_PATTERN = Pattern.compile(
            "\\b(?:login|authentication|auth|signup|registration|catalog|cart|checkout|payments?|gateway|orders?|tracking|inventory|search|dashboard|analytics|reports?|reporting|invoices?|billing|appointments?|scheduling|notifications?|admin|messaging|chat|profiles?|booking|reviews?|wishlist|coupons?|cms|portfolio|showcase|contact\\s+form|export|import)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private BriefScopeQualitySupport() {
    }

    static boolean isPerformanceModifier(String text) {
        return hasText(text) && PERFORMANCE_MODIFIER_PATTERN.matcher(text).find();
    }

    static boolean isDesignModifier(String text) {
        return hasText(text) && DESIGN_MODIFIER_PATTERN.matcher(text).find();
    }

    static boolean isClientResponsibility(String category, String description) {
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(ExtractionCategory.normalize(category))) {
            return true;
        }
        if (!hasText(description)) {
            return false;
        }
        String trimmed = description.trim();
        if (CLIENT_RESPONSIBILITY_ACTOR_PATTERN.matcher(trimmed).find()) {
            // Do not misclassify software features like "Client login portal" or "Customer upload form"
            if (!SOFTWARE_NOUN_GUARD_PATTERN.matcher(trimmed).find()
                    || trimmed.toLowerCase(Locale.ROOT).startsWith("client ")
                    || trimmed.toLowerCase(Locale.ROOT).startsWith("customer ")
                    || trimmed.toLowerCase(Locale.ROOT).startsWith("stakeholder ")
                    || trimmed.toLowerCase(Locale.ROOT).startsWith("your team ")) {
                // If it explicitly builds an app/portal ("Client builds a portal"? No, "Client provides brand assets")
                return !Pattern.compile("\\b(?:login|signup|checkout|dashboard\\s+ui|portal\\s+web\\s+app)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(trimmed).find();
            }
        }
        return CLIENT_OWNERSHIP_PHRASE_PATTERN.matcher(trimmed).find();
    }

    static List<Deliverable> splitCompoundDeliverable(String originalRequest, Deliverable base) {
        if (base == null || !hasText(base.description())) {
            return List.of();
        }
        if (!base.confirmed() || base.userAdded() || isClientResponsibility(null, base.description())) {
            return List.of(base);
        }

        List<String> parts = splitCompoundFeatureDescriptions(base.description());
        if (parts.size() <= 1) {
            return List.of(base);
        }

        List<Deliverable> splitResult = new ArrayList<>(parts.size());
        String baseId = hasText(base.id()) ? base.id().trim() : "DEL";
        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i);
            if (EvidenceMatcher.hasNegativePolarity(part)) {
                continue;
            }
            Optional<EvidenceMatcher.TextSpan> partSpan = EvidenceMatcher.findSpan(originalRequest, part);
            if (partSpan.isPresent() && !EvidenceMatcher.isPolarityCompatible(originalRequest, partSpan.get(), part)) {
                continue;
            }
            String partSource = partSpan.map(EvidenceMatcher.TextSpan::matchedSlice).orElse(base.source());
            String childId = i == 0 ? baseId : baseId + "-" + (i + 1);
            splitResult.add(new Deliverable(
                    childId,
                    capitalizeLeading(part),
                    partSource,
                    true,
                    false
            ));
        }
        return splitResult.isEmpty() ? List.of(base) : List.copyOf(splitResult);
    }

    static List<String> splitCompoundFeatureDescriptions(String rawText) {
        if (!hasText(rawText)) {
            return List.of();
        }
        String trimmed = rawText.trim();
        if (EvidenceMatcher.hasNegativePolarity(trimmed)) {
            return List.of(trimmed);
        }

        // First split top-level commas / semicolons outside parentheses and numbers (e.g. "A, B, and C")
        List<String> topLevelSegments = splitTopLevelPunctuation(trimmed);
        List<String> refined = new ArrayList<>();

        for (String segment : topLevelSegments) {
            List<String> conjunctionParts = splitTopLevelConjunctions(segment);
            refined.addAll(conjunctionParts);
        }

        List<String> cleanedParts = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (String candidate : refined) {
            String cleaned = cleanPart(candidate);
            if (cleaned.isEmpty() || !isActionableSegment(cleaned)) {
                continue;
            }
            String key = SemanticDeduplicationSupport.semanticKey(cleaned);
            String dedupeKey = key.isEmpty() ? EvidenceMatcher.normalizeText(cleaned) : key;
            if (seenKeys.add(dedupeKey)) {
                cleanedParts.add(capitalizeLeading(cleaned));
            }
        }

        if (cleanedParts.size() <= 1) {
            return List.of(trimmed);
        }
        return List.copyOf(cleanedParts);
    }

    static boolean isUnresolvedDesignDecision(Requirement req) {
        if (req == null) {
            return false;
        }
        String cat = ExtractionCategory.normalize(req.category());
        if ("Design Details".equalsIgnoreCase(cat)) {
            return true;
        }
        return isDesignModifier(req.description()) && !isPerformanceModifier(req.description());
    }

    static boolean isUnresolvedPerformanceDecision(Requirement req) {
        if (req == null) {
            return false;
        }
        String cat = ExtractionCategory.normalize(req.category());
        if ("Performance".equalsIgnoreCase(cat)) {
            return true;
        }
        return isPerformanceModifier(req.description());
    }

    private static List<String> splitTopLevelPunctuation(String text) {
        List<String> segments = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int parenDepth = 0;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '(') {
                parenDepth++;
                current.append(ch);
            } else if (ch == ')' && parenDepth > 0) {
                parenDepth--;
                current.append(ch);
            } else if (parenDepth == 0 && (ch == ',' || ch == ';')) {
                boolean numericComma = ch == ','
                        && i > 0 && i + 1 < text.length()
                        && Character.isDigit(text.charAt(i - 1))
                        && Character.isDigit(text.charAt(i + 1));
                if (numericComma) {
                    current.append(ch);
                } else {
                    String piece = current.toString().trim();
                    if (!piece.isEmpty()) {
                        segments.add(piece);
                    }
                    current.setLength(0);
                }
            } else {
                current.append(ch);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            segments.add(tail);
        }
        return segments;
    }

    private static List<String> splitTopLevelConjunctions(String segment) {
        if (!hasText(segment) || segment.contains("(")) {
            return List.of(segment);
        }
        String[] parts = segment.split("\\s+(?:and|&|\\+)\\s+");
        if (parts.length < 2) {
            return List.of(segment);
        }

        // Guard against over-splitting paired modifiers like "Desktop and mobile", "Search and filters", or "Clean and modern"
        for (String part : parts) {
            String clean = cleanPart(part);
            if (clean.isEmpty() || PAIRED_MODIFIER_CONNECTOR_PATTERN.matcher(clean).matches()) {
                return List.of(segment);
            }
            String[] words = clean.split("\\s+");
            if (words.length < 2 && !STANDALONE_FEATURE_NOUN_PATTERN.matcher(clean).find()) {
                return List.of(segment);
            }
        }
        return List.of(parts);
    }

    private static boolean isActionableSegment(String part) {
        String[] words = part.trim().split("\\s+");
        if (words.length >= 2) {
            return true;
        }
        return STANDALONE_FEATURE_NOUN_PATTERN.matcher(part).find();
    }

    private static String cleanPart(String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = raw.trim();
        stripped = LEADING_FILLER_PATTERN.matcher(stripped).replaceAll("").trim();
        return stripped.replaceAll("^[.,;:\\-]+|[.,;:\\-]+$", "").trim();
    }

    private static String capitalizeLeading(String text) {
        if (!hasText(text)) {
            return "";
        }
        String trimmed = text.trim();
        return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
