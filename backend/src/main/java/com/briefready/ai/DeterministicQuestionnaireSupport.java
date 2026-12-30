package com.briefready.ai;

import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic helper constructing project-specific interactive questions, options, input types,
 * and plain-language explanations strictly from supplied unresolved items without touching confirmed facts.
 */
public final class DeterministicQuestionnaireSupport {

    private static final Pattern NON_BLOCKING_PATTERN = Pattern.compile(
            "\\b(?:nice[-\\s]to[-\\s]have|optional|prefer|if\\s+possible|future\\s+phase|phase\\s+2|wishlist|cosmetic)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NUMERIC_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:budget|cost|price|users|accounts|traffic|limit|capacity|count|volume|quota|months|weeks|days)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DATE_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:date|deadline|timeline|launch|start\\s+date|schedule|milestone|release|kickoff)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DESIGN_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:design|modern|clean|sleek|ui|ux|brand|logo|layout|visual|style|theme|aesthetic)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_GATEWAY_GAP_PATTERN = Pattern.compile(
            "\\b(?:payment\\s+(?:gateway|provider|method|methods|options?)|checkout\\s+provider)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private DeterministicQuestionnaireSupport() {
    }

    public static QuestionnaireQuestion buildForContradiction(int index, Contradiction contradiction) {
        List<String> statements = contradiction.conflictingStatements() == null
                ? List.of()
                : contradiction.conflictingStatements();
        String first = statements.size() > 0 ? statements.get(0).trim() : "First option";
        String second = statements.size() > 1 ? statements.get(1).trim() : "Second option";

        String prompt = "You mentioned both \"" + first + "\" and \"" + second + "\". Which direction should we follow?";
        String reason = cleanSimpleSentence(contradiction.description(), "Two statements in the request conflict with each other.")
                + " Resolving this keeps the plan consistent.";

        return new QuestionnaireQuestion(
                "Q-" + index,
                truncate(prompt, 500),
                truncate(reason, 1000),
                QuestionPriority.HIGH,
                inferDimension(contradiction.description(), "scope"),
                QuestionInputType.SINGLE_CHOICE,
                List.of(
                        new QuestionOption("OPT-1", truncate(first, 200), "Use the first statement as the plan baseline."),
                        new QuestionOption("OPT-2", truncate(second, 200), "Use the second statement as the plan baseline.")
                ),
                List.of(contradiction.id()),
                true,
                true,
                false,
                "Or specify a compromise between both options...",
                null
        );
    }

    public static QuestionnaireQuestion buildForGap(int index, Requirement item, boolean unclear) {
        String combined = safeText(item.category()) + " " + safeText(item.description()) + " " + safeText(item.evidence());
        String lower = combined.toLowerCase(Locale.ROOT);
        QuestionPriority priority = inferPriority(item, unclear);
        String dimension = inferDimension(combined, unclear ? "scope" : "deliverables");
        String evidenceNote = buildSimpleReason(item, unclear);

        if (isDateGap(lower)) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    buildDateQuestionText(item),
                    evidenceNote,
                    priority,
                    "timeline",
                    QuestionInputType.DATE,
                    List.of(),
                    List.of(item.id()),
                    true,
                    true,
                    false,
                    "YYYY-MM-DD",
                    null
            );
        }

        if (isDesignGap(lower)) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    buildDesignQuestionText(item),
                    evidenceNote,
                    priority,
                    "design",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-MINIMAL", "Clean minimal layout", "Simple light interface focused on clarity."),
                            new QuestionOption("OPT-BRAND", "Match existing brand style", "Follow your existing logo, colors, and typography."),
                            new QuestionOption("OPT-BOLD", "High-contrast product UI", "Polished dark or rich-accent visual style.")
                    ),
                    List.of(item.id()),
                    true,
                    true,
                    true,
                    "Share reference links or brand colors...",
                    null
            );
        }

        if (lower.contains("responsib") || lower.contains("owner") || lower.contains("hosting") || lower.contains("maintenance")) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    buildResponsibilityQuestionText(item),
                    evidenceNote,
                    priority,
                    "responsibilities",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-CLIENT", "Your team manages this", "Handled internally on the client side."),
                            new QuestionOption("OPT-VENDOR", "Build team handles setup", "Included as part of our delivery handoff."),
                            new QuestionOption("OPT-SHARED", "Shared responsibility", "Split setup and ongoing ownership together.")
                    ),
                    List.of(item.id()),
                    true,
                    true,
                    true,
                    "Clarify any team split...",
                    null
            );
        }

        if (lower.contains("acceptance") || lower.contains("sign-off") || lower.contains("sign off") || lower.contains("testing")) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    "What checks must pass before you approve the finished work?",
                    evidenceNote,
                    priority,
                    "acceptanceCriteria",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-STAGING", "Staging walkthrough", "Review and approve flows on a live staging link."),
                            new QuestionOption("OPT-TESTS", "Automated tests pass", "Core user journeys verified by test suites."),
                            new QuestionOption("OPT-MOBILE", "Desktop and mobile check", "Responsive layout verified on both screen sizes.")
                    ),
                    List.of(item.id()),
                    true,
                    true,
                    false,
                    "Add any required approval steps...",
                    null
            );
        }

        if (NUMERIC_SIGNAL_PATTERN.matcher(lower).find() && lower.contains("constraint")) {
            String unit = lower.contains("budget") || lower.contains("cost") ? "USD" : "users";
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    "Are there specific capacity or budget numbers we should plan around for " + cleanTopic(item.description()) + "?",
                    evidenceNote,
                    priority,
                    "constraints",
                    QuestionInputType.NUMBER,
                    List.of(),
                    List.of(item.id()),
                    true,
                    true,
                    true,
                    "Enter target number",
                    unit
            );
        }

        if (lower.contains("constraint") || lower.contains("compliance") || lower.contains("security")) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    "Which limits or rules should apply to " + cleanTopic(item.description()) + "?",
                    evidenceNote,
                    priority,
                    "constraints",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-HOSTING", "Specific cloud or hosting", "Must deploy on preferred infrastructure."),
                            new QuestionOption("OPT-COMPLIANCE", "Privacy or compliance rules", "Must satisfy regional data or industry rules."),
                            new QuestionOption("OPT-NONE", "No special constraints", "Standard modern web defaults are fine.")
                    ),
                    List.of(item.id()),
                    true,
                    true,
                    true,
                    "Add budget, technical, or policy limits...",
                    null
            );
        }

        if (PAYMENT_GATEWAY_GAP_PATTERN.matcher(lower).find()) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    "Which payment gateway or checkout provider should we support?",
                    evidenceNote,
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-RAZORPAY", "Razorpay (India / INR / UPI)", "Low integration complexity; strong for Indian UPI, RuPay, cards, and netbanking."),
                            new QuestionOption("OPT-CASHFREE", "Cashfree Payments (India / Payouts)", "Low integration complexity; suited for Indian UPI and marketplace vendor payouts."),
                            new QuestionOption("OPT-STRIPE", "Stripe (Global Cards & Subscriptions)", "Developer-friendly global cards, wallets, and recurring SaaS billing."),
                            new QuestionOption("OPT-PAYPAL", "PayPal (Global Digital Wallet)", "Medium complexity; widely trusted cross-border buyer wallet alongside cards."),
                            new QuestionOption("OPT-PADDLE", "Paddle (Merchant-of-Record Alternative)", "Handles global SaaS VAT/sales tax compliance and recurring billing."),
                            new QuestionOption("OPT-SQUARE", "Square (Omnichannel Retail Alternative)", "Synchronizes online checkout with in-person retail POS where supported."),
                            new QuestionOption("OPT-INVOICE", "Offline invoice / bank transfer only", "No live card gateway integration required at MVP launch.")
                    ),
                    List.of(item.id()),
                    true,
                    true,
                    true,
                    "Or enter custom provider (e.g. Adyen, Braintree, PayU)...",
                    null
            );
        }

        List<QuestionOption> featureOptions = buildFeatureOrDeliverableOptions(item, unclear);
        if (!featureOptions.isEmpty()) {
            return new QuestionnaireQuestion(
                    "Q-" + index,
                    buildFeatureQuestionText(item, unclear),
                    evidenceNote,
                    priority,
                    dimension,
                    QuestionInputType.SINGLE_CHOICE,
                    featureOptions,
                    List.of(item.id()),
                    true,
                    true,
                    priority != QuestionPriority.HIGH,
                    "Describe exact requirements in your own words...",
                    null
            );
        }

        return new QuestionnaireQuestion(
                "Q-" + index,
                buildFeatureQuestionText(item, unclear),
                evidenceNote,
                priority,
                dimension,
                QuestionInputType.TEXT,
                List.of(),
                List.of(item.id()),
                true,
                true,
                priority != QuestionPriority.HIGH,
                "Share concrete details or examples...",
                null
        );
    }

    public static QuestionPriority inferPriority(Requirement item, boolean unclear) {
        String combined = (safeText(item.category()) + " " + safeText(item.description()) + " " + safeText(item.evidence()))
                .toLowerCase(Locale.ROOT);
        if (!combined.contains("date") && !combined.contains("deliverable") && !combined.contains("acceptance")
                && NON_BLOCKING_PATTERN.matcher(combined).find()) {
            return QuestionPriority.LOW;
        }
        if (isDesignGap(combined)) {
            return QuestionPriority.MEDIUM;
        }
        if (combined.contains("project type") || combined.contains("deliverable") || combined.contains("feature")
                || isDateGap(combined) || (!unclear && combined.contains("acceptance"))) {
            return QuestionPriority.HIGH;
        }
        return QuestionPriority.MEDIUM;
    }

    public static String inferDimension(String text, String fallback) {
        String lower = safeText(text).toLowerCase(Locale.ROOT);
        if (lower.contains("date") || lower.contains("deadline") || lower.contains("timeline") || lower.contains("schedule")) {
            return "timeline";
        }
        if (lower.contains("deliverable")) {
            return "deliverables";
        }
        if (lower.contains("responsib") || lower.contains("owner") || lower.contains("hosting")) {
            return "responsibilities";
        }
        if (lower.contains("constraint") || lower.contains("budget") || lower.contains("compliance") || lower.contains("security")) {
            return "constraints";
        }
        if (lower.contains("acceptance") || lower.contains("sign-off") || lower.contains("sign off")) {
            return "acceptanceCriteria";
        }
        if (isDesignGap(lower)) {
            return "design";
        }
        if (lower.contains("scope") || lower.contains("feature") || lower.contains("project type") || lower.contains("content")) {
            return "scope";
        }
        return fallback;
    }

    public static String buildSimpleReason(Requirement item, boolean unclear) {
        String quote = item.evidence() != null && !item.evidence().isBlank() ? item.evidence().trim() : null;
        String base = cleanSimpleSentence(
                item.explanation(),
                unclear ? "More detail is needed before work begins." : "This decision was not mentioned in the original request."
        );
        if (quote != null && !base.toLowerCase(Locale.ROOT).contains(quote.toLowerCase(Locale.ROOT))) {
            return truncate("From your note (\"" + quote + "\"): " + base, 1000);
        }
        return truncate(base, 1000);
    }

    private static List<QuestionOption> buildFeatureOrDeliverableOptions(Requirement item, boolean unclear) {
        String topic = cleanTopic(item.description());
        if (topic.isBlank()) {
            return List.of();
        }
        List<QuestionOption> options = new ArrayList<>();
        if (unclear) {
            options.add(new QuestionOption(
                    "OPT-CORE",
                    "Include essential scope now",
                    truncate("Implement standard " + topic + " capabilities in this release.", 500)
            ));
            options.add(new QuestionOption(
                    "OPT-PHASE2",
                    "Keep minimal and defer extras",
                    "Cover the basics now and leave advanced behavior for a follow-up phase."
            ));
        } else {
            options.add(new QuestionOption(
                    "OPT-INCLUDE",
                    "Include in this release",
                    truncate("Add " + topic + " to the confirmed delivery plan.", 500)
            ));
            options.add(new QuestionOption(
                    "OPT-EXCLUDE",
                    "Keep out of scope for now",
                    "Treat this as excluded unless added in a later phase."
            ));
        }
        return List.copyOf(options);
    }

    private static String buildDateQuestionText(Requirement item) {
        String lower = safeText(item.description()).toLowerCase(Locale.ROOT);
        if (lower.contains("start")) {
            return "What exact start date should kickoff and the schedule begin on?";
        }
        return "What target launch date should we plan around?";
    }

    private static String buildDesignQuestionText(Requirement item) {
        String quote = item.evidence() != null && !item.evidence().isBlank() ? item.evidence().trim() : null;
        if (quote != null) {
            return truncate("You asked for \"" + quote + "\" — which visual direction best fits your expectations?", 500);
        }
        return "Which visual style or design direction should we follow?";
    }

    private static String buildResponsibilityQuestionText(Requirement item) {
        String topic = cleanTopic(item.description());
        if (topic.contains("hosting")) {
            return "Who will own hosting setup and ongoing operations?";
        }
        return truncate("Who should own " + topic + "?", 500);
    }

    private static String buildFeatureQuestionText(Requirement item, boolean unclear) {
        String topic = cleanTopic(item.description());
        if (unclear && item.evidence() != null && !item.evidence().isBlank()) {
            return truncate("Regarding \"" + item.evidence().trim() + "\", how should " + topic + " work?", 500);
        }
        if (unclear) {
            return truncate("Could you clarify what is needed for " + topic + "?", 500);
        }
        return truncate("Should we plan for " + topic + ", and what does it need to cover?", 500);
    }

    private static boolean isDateGap(String lower) {
        return DATE_SIGNAL_PATTERN.matcher(lower).find();
    }

    private static boolean isDesignGap(String lower) {
        return DESIGN_SIGNAL_PATTERN.matcher(lower).find() && !lower.contains("date");
    }

    private static String cleanTopic(String raw) {
        String text = safeText(raw)
                .replaceAll("^(?:please\\s+)?(?:clarify|define|specify|confirm|determine|decide)\\s+", "")
                .replaceAll("(?:\\s+(?:is|are))?\\s*(?:not\\s+(?:mentioned|specified|provided|defined|stated)|unspecified|missing(?:\\s+from\\s+(?:the\\s+)?request)?)$", "")
                .replaceAll("[.?]+$", "")
                .trim();
        if (text.isEmpty()) {
            return "this item";
        }
        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static String cleanSimpleSentence(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 3).trim() + "...";
    }
}
