package com.briefready.ai;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic conditional follow-up rules based on project type and previous answers
 * (including custom answers and skipped/not-sure decisions). Keeps payment questions strictly
 * scoped to relevant domains and suppresses duplicate or out-of-context prompts.
 */
public final class ConditionalFollowUpSupport {

    public static final String CTX_PAYMENT_METHODS = "CTX-PAYMENT-METHODS";
    public static final String CTX_PAYMENT_MODEL = "CTX-PAYMENT-MODEL";
    public static final String CTX_ROLES = "CTX-USER-ROLES";
    public static final String CTX_INTEGRATION = "CTX-INTEGRATION-SYNC";
    public static final String CTX_FULFILLMENT = "CTX-FULFILLMENT";

    private static final Pattern PAYMENT_TOPIC_PATTERN = Pattern.compile(
            "\\b(?:payment|payments|checkout|stripe|paypal|razorpay|gateway|billing|credit\\s+card|debit\\s+card|wallet|refund|currency|invoic(?:e|ing)\\s+checkout|monetiz(?:e|ation)|paid\\s+plan|pricing\\s+tier)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMERCE_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:e[-\\s]?commerce|online\\s+store|web\\s+store|shopping\\s+cart|cart|checkout|marketplace|subscription|booking|ticketing|paid\\s+order|saas\\s+billing|stripe|paypal|razorpay|payment|payments|sell\\s+products|merchandise)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_EXCLUSION_PATTERN = Pattern.compile(
            "\\b(?:no\\s+payments?|without\\s+payments?|exclude\\s+(?:online\\s+)?payments?|no\\s+checkout|free\\s+only|informational\\s+only|brochure\\s+only|no\\s+e[-\\s]?commerce|internal\\s+(?:use\\s+)?only)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern INTEGRATION_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:crm|erp|hubspot|salesforce|shopify|zapier|webhook|webhooks|api\\s+sync|third[-\\s]party\\s+sync|external\\s+api|quickbooks|xero|slack)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ROLE_AUTH_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:role[-\\s]based|roles|permissions|sso|saml|oidc|multi[-\\s]tenant|admin\\s+and\\s+client|portal\\s+users|user\\s+tiers|login|authentication)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DIGITAL_ONLY_PATTERN = Pattern.compile(
            "\\b(?:digital\\s+only|downloads?\\s+only|virtual\\s+only|saas\\s+only|no\\s+shipping|no\\s+physical)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MOBILE_EXCLUSION_PATTERN = Pattern.compile(
            "\\b(?:no\\s+mobile\\s+apps?|without\\s+mobile\\s+apps?|exclude\\s+mobile|web\\s+only|desktop\\s+web\\s+only)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MOBILE_QUESTION_PATTERN = Pattern.compile(
            "\\b(?:ios|android|mobile\\s+app|react\\s+native|flutter|app\\s+store|play\\s+store)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PHYSICAL_FULFILLMENT_SKIP_PATTERN = Pattern.compile(
            "\\b(?:shipping|fulfillment|delivery\\s+address|courier|physical\\s+products?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private ConditionalFollowUpSupport() {
    }

    public static boolean isConditionalRound(QuestionnaireGenerationRequest request) {
        if (request == null) {
            return false;
        }
        return (request.projectType() != null && !request.projectType().isBlank())
                || (request.previousAnswers() != null && !request.previousAnswers().isEmpty());
    }

    public static String resolveProjectType(QuestionnaireGenerationRequest request) {
        if (request == null) {
            return "";
        }
        if (request.projectType() != null && !request.projectType().isBlank()) {
            return request.projectType().trim();
        }
        for (Requirement req : safeList(request.confirmedRequirements())) {
            if (req != null && req.category() != null
                    && req.category().trim().equalsIgnoreCase("Project Type")
                    && req.description() != null && !req.description().isBlank()) {
                return req.description().trim();
            }
        }
        return "";
    }

    public static boolean isFollowUpContextId(String id) {
        if (id == null) {
            return false;
        }
        String trimmed = id.trim();
        return trimmed.startsWith("CTX-") || trimmed.startsWith("ANS-");
    }

    public static boolean isPaymentRelevant(QuestionnaireGenerationRequest request, String resolvedProjectType) {
        String combinedAnswers = collectAnsweredText(request.previousAnswers());
        String fullContext = (safeText(request.originalRequest()) + " " + safeText(resolvedProjectType) + " "
                + collectRequirementText(request.confirmedRequirements()) + " "
                + collectRequirementText(request.unclearRequirements()) + " "
                + collectRequirementText(request.missingDecisions()) + " "
                + combinedAnswers).toLowerCase(Locale.ROOT);

        if (PAYMENT_EXCLUSION_PATTERN.matcher(fullContext).find()) {
            return false;
        }

        return COMMERCE_SIGNAL_PATTERN.matcher(safeText(resolvedProjectType)).find()
                || COMMERCE_SIGNAL_PATTERN.matcher(combinedAnswers).find()
                || COMMERCE_SIGNAL_PATTERN.matcher(safeText(request.originalRequest())).find()
                || PAYMENT_TOPIC_PATTERN.matcher(collectRequirementText(request.unclearRequirements())).find()
                || PAYMENT_TOPIC_PATTERN.matcher(collectRequirementText(request.missingDecisions())).find();
    }

    public static boolean isExcludedIrrelevantQuestion(
            QuestionnaireQuestion question,
            QuestionnaireGenerationRequest request,
            String resolvedProjectType
    ) {
        if (question == null || question.question() == null) {
            return true;
        }
        String qText = question.question() + " " + safeText(question.reason());
        if (PAYMENT_TOPIC_PATTERN.matcher(qText).find() && !isPaymentRelevant(request, resolvedProjectType)) {
            return true;
        }
        String context = (safeText(request.originalRequest()) + " " + safeText(resolvedProjectType) + " "
                + collectRequirementText(request.confirmedRequirements()) + " "
                + collectAnsweredText(request.previousAnswers())).toLowerCase(Locale.ROOT);
        ProjectDomainDiscoverySupport.ProjectDomain domain =
                ProjectDomainDiscoverySupport.detectDomain(resolvedProjectType, context);
        if (ProjectDomainDiscoverySupport.isIrrelevantForDomain(qText, domain, context)) {
            return true;
        }
        String unresolvedText = (collectRequirementText(request.unclearRequirements()) + " "
                + collectRequirementText(request.missingDecisions())).toLowerCase(Locale.ROOT);
        if (ProjectDomainDiscoverySupport.isAlreadyDecidedAndUncontested(
                qText + " " + String.join(" ", safeList(question.relatedRequirementIds())),
                context,
                unresolvedText
        )) {
            return true;
        }
        if (MOBILE_EXCLUSION_PATTERN.matcher(context).find() && MOBILE_QUESTION_PATTERN.matcher(qText).find()) {
            return true;
        }
        if (PHYSICAL_FULFILLMENT_SKIP_PATTERN.matcher(qText).find() && DIGITAL_ONLY_PATTERN.matcher(context).find()) {
            return true;
        }
        return false;
    }

    public static boolean isAddressedOrSkipped(
            QuestionnaireQuestion candidate,
            QuestionnaireGenerationRequest request
    ) {
        if (candidate == null || request == null || safeList(request.previousAnswers()).isEmpty()) {
            return false;
        }
        Set<String> candidateTopics = extractSemanticTopics(
                candidate.question() + " " + safeText(candidate.reason()) + " " + safeText(candidate.dimension())
        );

        for (QuestionnaireAnswer answer : request.previousAnswers()) {
            if (answer == null) {
                continue;
            }
            if (answer.questionId() != null && answer.questionId().trim().equalsIgnoreCase(candidate.id())) {
                return true;
            }
            if (candidate.relatedRequirementIds() != null && answer.questionId() != null
                    && candidate.relatedRequirementIds().contains(answer.questionId())) {
                return true;
            }
            if (answer.status() == AnswerStatus.SKIPPED || answer.status() == AnswerStatus.NOT_SURE) {
                if (matchesAnswerReferencesQuestion(answer, candidate, candidateTopics)) {
                    return true;
                }
            } else if (answer.status() == AnswerStatus.ANSWERED) {
                if (matchesAnswerReferencesQuestion(answer, candidate, candidateTopics)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesAnswerReferencesQuestion(
            QuestionnaireAnswer answer,
            QuestionnaireQuestion candidate,
            Set<String> candidateTopics
    ) {
        Set<String> answerTopics = extractAnswerTopics(answer);
        for (String topic : candidateTopics) {
            if (answerTopics.contains(topic)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRequirementAddressedOrSkipped(
            Requirement gap,
            List<QuestionnaireAnswer> previousAnswers
    ) {
        if (gap == null || safeList(previousAnswers).isEmpty()) {
            return false;
        }
        Set<String> gapTopics = extractSemanticTopics(
                safeText(gap.category()) + " " + safeText(gap.description()) + " " + safeText(gap.evidence())
        );
        for (QuestionnaireAnswer answer : previousAnswers) {
            if (answer == null) {
                continue;
            }
            if (gap.id() != null && answer.questionId() != null && gap.id().equalsIgnoreCase(answer.questionId())) {
                return true;
            }
            if (!gapTopics.isEmpty()) {
                Set<String> answerTopics = extractAnswerTopics(answer);
                for (String topic : gapTopics) {
                    if (answerTopics.contains(topic)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Set<String> extractAnswerTopics(QuestionnaireAnswer answer) {
        Set<String> topics = new LinkedHashSet<>(extractSemanticTopics(
                safeText(answer.questionId()) + " " + formatAnswerSummary(answer)
        ));
        if (answer.inputType() == QuestionInputType.DATE) {
            topics.add("timeline_dates");
        }
        for (String optionId : safeList(answer.selectedOptionIds())) {
            String upper = safeText(optionId).toUpperCase(Locale.ROOT);
            switch (upper) {
                case "OPT-CARDS", "OPT-WALLETS", "OPT-PAYPAL", "OPT-INVOICE",
                        "OPT-RAZORPAY", "OPT-CASHFREE", "OPT-STRIPE", "OPT-PADDLE", "OPT-SQUARE" ->
                        topics.add("payment_methods");
                case "OPT-ONETIME", "OPT-SUB", "OPT-BOTH" -> topics.add("payment_model");
                case "OPT-MINIMAL", "OPT-BRAND", "OPT-BOLD" -> topics.add("design_style");
                case "OPT-PHYS", "OPT-DIG", "OPT-HYB" -> topics.add("fulfillment");
                case "OPT-ADMIN", "OPT-STAFF", "OPT-CLIENT", "OPT-GUEST-OPT", "OPT-AUTH-REQ", "OPT-GUEST-ONLY" -> topics.add("user_roles");
                case "OPT-OUT", "OPT-TWOWAY", "OPT-MANUAL" -> topics.add("integration_sync");
                case "OPT-VENDOR", "OPT-SHARED" -> topics.add("responsibilities");
                case "OPT-STAGING", "OPT-TESTS", "OPT-MOBILE" -> topics.add("acceptance_criteria");
                case "OPT-CAT-BASIC", "OPT-CAT-FILTER", "OPT-CAT-VARIANTS" -> topics.add("ecom_catalog");
                case "OPT-CART-FULL", "OPT-CART-PROMO", "OPT-DIRECT-BUY" -> topics.add("ecom_cart");
                case "OPT-ADMIN-FULL", "OPT-ADMIN-LITE", "OPT-ADMIN-YES" -> topics.add("admin_panel");
                case "OPT-INV-TRACK", "OPT-INV-TOGGLE" -> topics.add("ecom_inventory");
                case "OPT-ORD-RECEIPT", "OPT-ORD-HIST", "OPT-ORD-RETURNS" -> topics.add("ecom_orders");
                case "OPT-SHIP-FLAT", "OPT-SHIP-CARRIER", "OPT-SHIP-PICKUP" -> topics.add("shipping_rules");
                case "OPT-BUDGET-LOW", "OPT-BUDGET-MOD", "OPT-BUDGET-FLEX" -> topics.add("project_budget");
                case "OPT-PORT-GRID", "OPT-PORT-CASE" -> topics.add("portfolio_showcase");
                case "OPT-CMS-YES" -> topics.add("cms_editing");
                case "OPT-CONTACT-FORM" -> topics.add("contact_capture");
                case "OPT-HLTH-APPT", "OPT-HLTH-RECORDS", "OPT-HLTH-OPT" -> topics.add("health_workflows");
                case "OPT-HIPAA", "OPT-PRIV-STD", "OPT-MOCK-DATA" -> topics.add("health_compliance");
                case "OPT-LMS-LESSONS", "OPT-LMS-QUIZ", "OPT-LMS-CERT" -> topics.add("lms_content");
                case "OPT-BOOK-SLOTS", "OPT-BOOK-CANCEL", "OPT-BOOK-REMIND" -> topics.add("booking_rules");
                case "OPT-OPT-NOTIFY", "OPT-OPT-EXPORT" -> topics.add("optional_features");
                default -> { }
            }
        }
        return topics;
    }

    public static String topicKey(QuestionnaireQuestion question) {
        if (question == null) {
            return "";
        }
        Set<String> topics = extractSemanticTopics(question.question() + " " + safeText(question.dimension()));
        if (topics.isEmpty()) {
            return "";
        }
        return String.join("|", topics.stream().sorted().toList());
    }

    public static List<QuestionnaireQuestion> buildConditionalFollowUps(
            QuestionnaireGenerationRequest request,
            String resolvedProjectType,
            Set<String> coveredTopics,
            Set<String> coveredTargetIds,
            int startingIndex
    ) {
        if (!isConditionalRound(request)) {
            return List.of();
        }

        List<QuestionnaireQuestion> followUps = new ArrayList<>();
        int index = startingIndex;

        String answeredText = collectAnsweredText(request.previousAnswers());
        String allPreviousNotesAndIds = collectAllAnswerHints(request.previousAnswers());
        String fullContext = safeText(request.originalRequest()) + " " + safeText(resolvedProjectType) + " "
                + collectRequirementText(request.confirmedRequirements()) + " "
                + collectRequirementText(request.unclearRequirements()) + " "
                + collectRequirementText(request.missingDecisions()) + " "
                + answeredText;

        ProjectDomainDiscoverySupport.ProjectDomain domain =
                ProjectDomainDiscoverySupport.detectDomain(resolvedProjectType, fullContext);

        boolean paymentRelevant = isPaymentRelevant(request, resolvedProjectType);
        boolean paymentGatewayMentioned = Pattern.compile(
                        "\\b(?:stripe|paypal|razorpay|cashfree|paddle|square|adyen|braintree|payu|mollie|phonepe|upi|worldpay|klarna|card|wallet|invoice)\\b",
                        Pattern.CASE_INSENSITIVE
                )
                .matcher(safeText(request.originalRequest()) + " " + answeredText).find();
        boolean paymentModelMentioned = Pattern.compile("\\b(?:one[-\\s]?time|subscription|recurring|split\\s+payout|escrow)\\b", Pattern.CASE_INSENSITIVE)
                .matcher(safeText(request.originalRequest()) + " " + answeredText).find();
        boolean paymentSkipped = containsTopic(allPreviousNotesAndIds, "payment_methods")
                || containsTopic(allPreviousNotesAndIds, "payment_model")
                || hasAnsweredOrSkippedId(request.previousAnswers(), CTX_PAYMENT_METHODS);

        if (paymentRelevant && !paymentGatewayMentioned && !paymentSkipped
                && !coveredTargetIds.contains(CTX_PAYMENT_METHODS)
                && !coveredTopics.contains("payment_methods")) {
            followUps.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    "Which payment gateway or checkout provider should we support?",
                    "Triggered because this " + displayType(resolvedProjectType) + " handles online payments. Compare Razorpay, Cashfree, Stripe, PayPal, and alternatives below, enter a custom provider, or choose Not Sure if undecided.",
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
                    List.of(CTX_PAYMENT_METHODS),
                    true,
                    true,
                    true,
                    "Or enter custom provider (e.g. Adyen, Braintree, PayU)...",
                    null,
                    DeterministicPaymentGuidanceSupport.buildGuidanceForQuestionnaire(request, resolvedProjectType)
            ));
            coveredTopics.add("payment_methods");
            coveredTargetIds.add(CTX_PAYMENT_METHODS);
        } else if (paymentRelevant && paymentGatewayMentioned && !paymentModelMentioned
                && !hasAnsweredOrSkippedId(request.previousAnswers(), CTX_PAYMENT_MODEL)
                && !coveredTargetIds.contains(CTX_PAYMENT_MODEL)
                && !coveredTopics.contains("payment_model")) {
            followUps.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    "Should checkout support one-time purchases, recurring subscriptions, or both?",
                    "Payment provider details are set, so confirming billing cadence ensures invoice and webhook flows match.",
                    QuestionPriority.MEDIUM,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-ONETIME", "One-time payments only", "Single checkout per order."),
                            new QuestionOption("OPT-SUB", "Recurring subscriptions", "Automated periodic billing cycles."),
                            new QuestionOption("OPT-BOTH", "Both one-time and subscriptions", "Combined catalog and subscription billing.")
                    ),
                    List.of(CTX_PAYMENT_MODEL),
                    true,
                    true,
                    true,
                    "Describe custom billing rules...",
                    null
            ));
            coveredTopics.add("payment_model");
        }

        // Integration sync follow-up triggered by custom answers or free-text answers naming an external system
        String integrationTrigger = findCustomOrTextMatch(request.previousAnswers(), INTEGRATION_SIGNAL_PATTERN);
        if (integrationTrigger != null
                && !Pattern.compile("\\b(?:one[-\\s]?way|two[-\\s]?way|bi[-\\s]?directional|read[-\\s]?only)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(answeredText).find()
                && !hasAnsweredOrSkippedId(request.previousAnswers(), CTX_INTEGRATION)
                && !coveredTargetIds.contains(CTX_INTEGRATION)
                && !coveredTopics.contains("integration_sync")) {
            followUps.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    "You added \"" + integrationTrigger + "\" — should data sync one-way or two-way with it?",
                    "Follow-up based on your previous custom answer mentioning an external integration.",
                    QuestionPriority.MEDIUM,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-OUT", "One-way export only", "Send events or records out from this app."),
                            new QuestionOption("OPT-TWOWAY", "Two-way live sync", "Keep records updated across both systems."),
                            new QuestionOption("OPT-MANUAL", "Manual CSV sync for MVP", "Defer automated API sync to Phase 2.")
                    ),
                    List.of(CTX_INTEGRATION),
                    true,
                    true,
                    true,
                    "Specify sync direction or frequency...",
                    null
            ));
            coveredTopics.add("integration_sync");
        }

        // User roles follow-up when project type is portal/SaaS/dashboard or auth/roles triggered without defined roles
        boolean rolesRelevant = ROLE_AUTH_SIGNAL_PATTERN.matcher(fullContext).find()
                || Pattern.compile("\\b(?:saas|portal|internal\\s+dashboard|crm|admin)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(safeText(resolvedProjectType)).find();
        boolean rolesDefined = Pattern.compile("\\b(?:admin|viewer|editor|customer|staff|manager|read[-\\s]?only|member)\\b", Pattern.CASE_INSENSITIVE)
                .matcher(answeredText).find();
        if (rolesRelevant && !rolesDefined
                && !hasAnsweredOrSkippedId(request.previousAnswers(), CTX_ROLES)
                && !containsTopic(allPreviousNotesAndIds, "user_roles")
                && !coveredTargetIds.contains(CTX_ROLES)
                && !coveredTopics.contains("user_roles")) {
            followUps.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    "Which user roles need distinct permissions in this " + displayType(resolvedProjectType) + "?",
                    "Triggered because multi-user access or portal capabilities require clear role boundaries.",
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-ADMIN", "Administrator", "Full configuration, billing, and user management access."),
                            new QuestionOption("OPT-STAFF", "Staff / Operator", "Manage day-to-day records without system settings access."),
                            new QuestionOption("OPT-CLIENT", "Customer / Client", "Self-service access scoped to their own data.")
                    ),
                    List.of(CTX_ROLES),
                    true,
                    true,
                    true,
                    "List any additional custom roles...",
                    null
            ));
            coveredTopics.add("user_roles");
        }

        // E-commerce fulfillment follow-up when domain is E-commerce and digital/physical wasn't specified or skipped
        boolean ecommerceFulfillmentRelevant = domain == ProjectDomainDiscoverySupport.ProjectDomain.ECOMMERCE
                && !DIGITAL_ONLY_PATTERN.matcher(fullContext).find()
                && !Pattern.compile("\\b(?:physical\\s+shipping|shipping|carrier|courier|digital\\s+delivery|digital\\s+downloads?)\\b", Pattern.CASE_INSENSITIVE).matcher(fullContext).find();
        if (ecommerceFulfillmentRelevant
                && !hasAnsweredOrSkippedId(request.previousAnswers(), CTX_FULFILLMENT)
                && !containsTopic(allPreviousNotesAndIds, "fulfillment")
                && !coveredTargetIds.contains(CTX_FULFILLMENT)
                && !coveredTopics.contains("fulfillment")) {
            followUps.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    "Will orders involve physical shipping, digital delivery, or both?",
                    "Determines whether checkout needs shipping addresses, carrier rates, or download delivery.",
                    QuestionPriority.MEDIUM,
                    "deliverables",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-PHYS", "Physical shipping", "Requires delivery addresses and shipping calculation."),
                            new QuestionOption("OPT-DIG", "Digital products / downloads", "No shipping fields or carrier integration needed."),
                            new QuestionOption("OPT-HYB", "Both physical and digital", "Supports mixed carts.")
                    ),
                    List.of(CTX_FULFILLMENT),
                    true,
                    true,
                    true,
                    "Describe delivery or pickup flow...",
                    null
            ));
            coveredTopics.add("fulfillment");
            coveredTargetIds.add(CTX_FULFILLMENT);
        }

        // Dynamic project-specific missing decision discovery across e-commerce and other domains
        List<QuestionnaireQuestion> domainQuestions = ProjectDomainDiscoverySupport.buildMissingDomainQuestions(
                request,
                domain,
                resolvedProjectType,
                fullContext,
                allPreviousNotesAndIds,
                coveredTopics,
                coveredTargetIds,
                index
        );
        followUps.addAll(domainQuestions);

        return List.copyOf(followUps);
    }

    private static boolean hasAnsweredOrSkippedId(List<QuestionnaireAnswer> answers, String targetId) {
        for (QuestionnaireAnswer answer : safeList(answers)) {
            if (answer != null && targetId.equalsIgnoreCase(safeText(answer.questionId()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsTopic(String text, String expectedTopic) {
        return extractSemanticTopics(text).contains(expectedTopic);
    }

    static Set<String> extractSemanticTopics(String text) {
        Set<String> topics = new LinkedHashSet<>();
        String lower = safeText(text).toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) {
            return topics;
        }
        if (Pattern.compile("\\b(?:payment\\s+method|payment\\s+gateway|gateway|stripe|paypal|razorpay|cashfree|paddle|square|checkout\\s+provider)\\b").matcher(lower).find()
                || lower.contains("ctx-payment-methods")) {
            topics.add("payment_methods");
        }
        if (Pattern.compile("\\b(?:one[-\\s]?time|subscription|recurring\\s+billing|billing\\s+cadence|payment\\s+model)\\b").matcher(lower).find()
                || lower.contains("ctx-payment-model")) {
            topics.add("payment_model");
        }
        if (lower.contains("start date") || lower.contains("kickoff") || lower.contains("deadline")
                || (lower.contains("launch") && lower.contains("date"))) {
            topics.add("timeline_dates");
        }
        if (lower.contains("modern") || lower.contains("visual") || lower.contains("design") || lower.contains("brand")) {
            topics.add("design_style");
        }
        if (INTEGRATION_SIGNAL_PATTERN.matcher(lower).find() || lower.contains("sync") || lower.contains("ctx-integration-sync")) {
            topics.add("integration_sync");
        }
        if (Pattern.compile("\\b(?:role|roles|permissions|user\\s+tiers|access\\s+levels|guest\\s+checkout|customer\\s+accounts?|login|authentication)\\b").matcher(lower).find()
                || lower.contains("ctx-user-roles") || lower.contains("ctx-ecom-auth")) {
            topics.add("user_roles");
        }
        if (PHYSICAL_FULFILLMENT_SKIP_PATTERN.matcher(lower).find() || lower.contains("digital delivery")
                || lower.contains("ctx-fulfillment")) {
            topics.add("fulfillment");
        }
        if (lower.contains("shipping rate") || lower.contains("delivery zone") || lower.contains("carrier")
                || lower.contains("flat-rate") || lower.contains("flat rate") || lower.contains("ctx-ecom-shipping")) {
            topics.add("shipping_rules");
        }
        if (lower.contains("catalog") || lower.contains("product variants") || lower.contains("ctx-ecom-catalog")) {
            topics.add("ecom_catalog");
        }
        if (lower.contains("shopping cart") || lower.contains("single-item checkout") || lower.contains("ctx-ecom-cart")) {
            topics.add("ecom_cart");
        }
        if (lower.contains("admin panel") || lower.contains("admin dashboard") || lower.contains("operator dashboard")
                || lower.contains("ctx-ecom-admin") || lower.contains("ctx-domain-admin")) {
            topics.add("admin_panel");
        }
        if (lower.contains("inventory") || lower.contains("low-stock") || lower.contains("out-of-stock") || lower.contains("ctx-ecom-inventory")) {
            topics.add("ecom_inventory");
        }
        if (lower.contains("order management") || lower.contains("order tracking") || lower.contains("order history")
                || lower.contains("ctx-ecom-orders")) {
            topics.add("ecom_orders");
        }
        if (lower.contains("budget") || lower.contains("hosting cost") || lower.contains("ctx-project-budget")) {
            topics.add("project_budget");
        }
        if (lower.contains("showcase") || lower.contains("case-study") || lower.contains("case study") || lower.contains("ctx-portfolio-showcase")) {
            topics.add("portfolio_showcase");
        }
        if (lower.contains("cms") || lower.contains("static content") || lower.contains("ctx-portfolio-cms")) {
            topics.add("cms_editing");
        }
        if (lower.contains("contact") || lower.contains("inquiry form") || lower.contains("ctx-portfolio-contact")) {
            topics.add("contact_capture");
        }
        if (lower.contains("clinical workflows") || lower.contains("ctx-health-workflows")) {
            topics.add("health_workflows");
        }
        if (lower.contains("hipaa") || lower.contains("medical privacy") || lower.contains("healthcare compliance") || lower.contains("ctx-health-compliance")) {
            topics.add("health_compliance");
        }
        if (lower.contains("learning formats") || lower.contains("quizzes") || lower.contains("certificates") || lower.contains("ctx-lms-content")) {
            topics.add("lms_content");
        }
        if (lower.contains("booking rules") || lower.contains("availability calendar") || lower.contains("ctx-booking-rules")) {
            topics.add("booking_rules");
        }
        if (lower.contains("optional workflow helpers") || lower.contains("csv/pdf export") || lower.contains("ctx-domain-optional")) {
            topics.add("optional_features");
        }
        if (lower.contains("hosting") || lower.contains("ownership") || lower.contains("responsib")) {
            topics.add("responsibilities");
        }
        if (lower.contains("acceptance") || lower.contains("sign-off") || lower.contains("sign off")) {
            topics.add("acceptance_criteria");
        }
        return topics;
    }

    private static String findCustomOrTextMatch(List<QuestionnaireAnswer> answers, Pattern pattern) {
        for (QuestionnaireAnswer answer : safeList(answers)) {
            if (answer == null || answer.status() != AnswerStatus.ANSWERED) {
                continue;
            }
            String candidate = safeText(answer.customAnswer());
            if (candidate.isEmpty()) {
                candidate = safeText(answer.textValue());
            }
            if (!candidate.isEmpty()) {
                Matcher matcher = pattern.matcher(candidate);
                if (matcher.find()) {
                    return truncateSnippet(candidate, 80);
                }
            }
        }
        return null;
    }

    private static String collectAnsweredText(List<QuestionnaireAnswer> answers) {
        StringBuilder sb = new StringBuilder();
        for (QuestionnaireAnswer answer : safeList(answers)) {
            if (answer != null && answer.status() == AnswerStatus.ANSWERED) {
                sb.append(' ').append(formatAnswerSummary(answer));
            }
        }
        return sb.toString().trim();
    }

    private static String collectAllAnswerHints(List<QuestionnaireAnswer> answers) {
        StringBuilder sb = new StringBuilder();
        for (QuestionnaireAnswer answer : safeList(answers)) {
            if (answer != null) {
                sb.append(' ').append(safeText(answer.questionId()))
                        .append(' ').append(safeText(answer.note()))
                        .append(' ').append(formatAnswerSummary(answer));
            }
        }
        return sb.toString().trim();
    }

    private static String formatAnswerSummary(QuestionnaireAnswer answer) {
        List<String> parts = new ArrayList<>();
        if (answer.selectedOptionIds() != null && !answer.selectedOptionIds().isEmpty()) {
            parts.add(String.join(" ", answer.selectedOptionIds()));
        }
        if (answer.textValue() != null && !answer.textValue().isBlank()) {
            parts.add(answer.textValue().trim());
        }
        if (answer.numberValue() != null) {
            parts.add(answer.numberValue().toPlainString());
        }
        if (answer.dateValue() != null) {
            parts.add(answer.dateValue().toString());
        }
        if (answer.customAnswer() != null && !answer.customAnswer().isBlank()) {
            parts.add(answer.customAnswer().trim());
        }
        if (answer.note() != null && !answer.note().isBlank()) {
            parts.add(answer.note().trim());
        }
        return String.join(" ", parts);
    }

    private static String collectRequirementText(List<Requirement> requirements) {
        StringBuilder sb = new StringBuilder();
        for (Requirement req : safeList(requirements)) {
            if (req != null) {
                sb.append(' ').append(safeText(req.category()))
                        .append(' ').append(safeText(req.description()))
                        .append(' ').append(safeText(req.evidence()));
            }
        }
        return sb.toString().trim();
    }

    private static String displayType(String resolvedProjectType) {
        return (resolvedProjectType == null || resolvedProjectType.isBlank()) ? "project" : resolvedProjectType.trim();
    }

    private static String truncateSnippet(String value, int maxLen) {
        String cleaned = value.trim().replaceAll("\\s+", " ");
        return cleaned.length() <= maxLen ? cleaned : cleaned.substring(0, maxLen - 3).trim() + "...";
    }

    private static String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
