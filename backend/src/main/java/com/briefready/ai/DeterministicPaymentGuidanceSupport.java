package com.briefready.ai;

import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.IntegrationComplexity;
import com.briefready.api.brief.dto.PaymentGatewayOption;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.Requirement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Builds context-aware payment gateway guidance strictly for payment-related projects.
 * Covers Razorpay, Cashfree, Stripe, PayPal, and relevant Merchant-of-Record / omnichannel options,
 * comparing use cases, integration complexity, and geographic fit using official docs only —
 * never inventing current pricing or availability guarantees.
 */
public final class DeterministicPaymentGuidanceSupport {

    private static final String PRICING_AVAILABILITY_NOTE =
            "Refer to the official provider documentation and onboarding portal for current transaction fees, settlement timelines, KYC requirements, and live country availability.";

    private static final String ADVISORY_NOTE =
            "Advisory payment comparison only (not a client requirement). Never invent live fee percentages or assume regional eligibility without checking official provider docs; always verify payment webhooks server-side before fulfilling orders.";

    private static final Pattern PAYMENT_INCLUSION_PATTERN = Pattern.compile(
            "\\b(?:e[-\\s]?commerce|online\\s+store|web\\s+store|shopping\\s+cart|checkout"
                    + "|payment(?:s)?|gateway|stripe|razorpay|cashfree|paypal|upi|rupay|netbanking"
                    + "|subscription|recurring\\s+billing|paid\\s+(?:plan|booking|order)|marketplace"
                    + "|donation(?:s)?|digital\\s+sales|sell\\s+(?:products|courses|tickets))\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_EXCLUSION_PATTERN = Pattern.compile(
            "\\b(?:no\\s+payments?|without\\s+payments?|exclude\\s+(?:online\\s+)?payments?|no\\s+checkout"
                    + "|free\\s+only|informational\\s+only|brochure\\s+only|no\\s+e[-\\s]?commerce"
                    + "|internal\\s+(?:analytics|admin|reporting)\\s+only)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern INDIA_CONTEXT_PATTERN = Pattern.compile(
            "\\b(?:india|indian|inr|₹|upi|rupay|netbanking|razorpay|cashfree|paytm|phonepe|gst)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SAAS_CONTEXT_PATTERN = Pattern.compile(
            "\\b(?:saas|subscription|recurring|b2b\\s+portal|seat[-\\s]based|tier(?:ed)?\\s+plan|global\\s+digital)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private DeterministicPaymentGuidanceSupport() {
    }

    public static boolean isPaymentRelatedProject(BriefAnalysisResponse brief, DeveloperPreferences prefs) {
        if (brief == null) {
            return false;
        }
        String scopeAndExclusions = collectOutOfScopeAndConstraints(brief);
        if (PAYMENT_EXCLUSION_PATTERN.matcher(scopeAndExclusions).find()
                || PAYMENT_EXCLUSION_PATTERN.matcher(safeText(brief.originalRequest())).find()) {
            return false;
        }

        String context = collectPositiveProjectContext(brief, prefs);
        return PAYMENT_INCLUSION_PATTERN.matcher(context).find();
    }

    public static PaymentGuidance buildGuidance(BriefAnalysisResponse brief, DeveloperPreferences prefs) {
        if (!isPaymentRelatedProject(brief, prefs)) {
            return new PaymentGuidance(
                    false,
                    "No payment processing, checkout, or paid billing scope was requested (or payments were explicitly excluded).",
                    ADVISORY_NOTE,
                    List.of(),
                    List.of()
            );
        }

        String fullContext = collectPositiveProjectContext(brief, prefs);
        boolean indiaFocus = INDIA_CONTEXT_PATTERN.matcher(fullContext).find();
        boolean saasFocus = SAAS_CONTEXT_PATTERN.matcher(fullContext).find();
        boolean beginnerOrFastMvp = prefs == null
                || prefs.experienceLevel() == ExperienceLevel.BEGINNER
                || (prefs.developmentTimeline() != null && prefs.developmentTimeline().durationDays() <= 21);

        List<PaymentGatewayOption> options = buildOrderedOptions(indiaFocus, saasFocus, beginnerOrFastMvp);
        List<String> comparisons = buildComparisonSummary(indiaFocus, saasFocus, beginnerOrFastMvp);

        String reason = indiaFocus
                ? "Payment guidance shown because the project requires checkout/payments with India/INR/UPI or regional signals."
                : (saasFocus
                ? "Payment guidance shown because the project involves SaaS billing, subscriptions, or paid plans."
                : "Payment guidance shown because the project involves e-commerce or online payment processing.");

        return new PaymentGuidance(
                true,
                reason,
                ADVISORY_NOTE,
                options,
                comparisons
        );
    }

    public static PaymentGuidance buildGuidanceForQuestionnaire(
            QuestionnaireGenerationRequest request,
            String resolvedProjectType
    ) {
        if (request == null || !ConditionalFollowUpSupport.isPaymentRelevant(request, resolvedProjectType)) {
            return null;
        }
        StringBuilder context = new StringBuilder();
        context.append(safeText(request.originalRequest())).append(' ');
        context.append(safeText(resolvedProjectType)).append(' ');
        for (Requirement req : safeList(request.confirmedRequirements())) {
            context.append(safeText(req.description())).append(' ');
        }
        for (Requirement req : safeList(request.unclearRequirements())) {
            context.append(safeText(req.description())).append(' ');
        }
        if (request.previousAnswers() != null) {
            for (QuestionnaireAnswer ans : request.previousAnswers()) {
                if (ans != null) {
                    if (ans.customAnswer() != null) {
                        context.append(ans.customAnswer()).append(' ');
                    }
                    if (ans.textValue() != null) {
                        context.append(ans.textValue()).append(' ');
                    }
                }
            }
        }
        String fullContext = context.toString();
        boolean indiaFocus = INDIA_CONTEXT_PATTERN.matcher(fullContext).find();
        boolean saasFocus = SAAS_CONTEXT_PATTERN.matcher(fullContext).find();

        List<PaymentGatewayOption> options = buildOrderedOptions(indiaFocus, saasFocus, true);
        List<String> comparisons = buildComparisonSummary(indiaFocus, saasFocus, true);

        String reason = indiaFocus
                ? "Payment guidance shown because this project involves online payments with India/INR/UPI or regional signals."
                : (saasFocus
                ? "Payment guidance shown because this project involves SaaS billing, subscriptions, or paid plans."
                : "Payment guidance shown because this project handles online payments or checkout.");

        return new PaymentGuidance(true, reason, ADVISORY_NOTE, options, comparisons);
    }

    private static List<PaymentGatewayOption> buildOrderedOptions(
            boolean indiaFocus,
            boolean saasFocus,
            boolean beginnerOrFastMvp
    ) {
        PaymentGatewayOption razorpay = new PaymentGatewayOption(
                "PG-RAZORPAY",
                "Razorpay",
                "Popular Indian payment gateway supporting hosted checkout, payment links, UPI, cards, netbanking, and recurring subscriptions.",
                List.of(
                        "Indian e-commerce storefronts and local D2C checkout",
                        "Apps needing UPI, RuPay, domestic cards, and netbanking",
                        "Quick hosted checkout or payment links for tight MVP schedules"
                ),
                IntegrationComplexity.LOW,
                beginnerOrFastMvp
                        ? "Low effort using Razorpay Standard Hosted Checkout plus one backend webhook endpoint for signature verification."
                        : "Low-to-medium effort using Checkout JS, Orders API, and signed webhooks for order reconciliation.",
                "Designed primarily around Indian businesses (INR settlement and UPI-first flows); international currency support depends on business KYC and provider approval.",
                PRICING_AVAILABILITY_NOTE,
                "https://razorpay.com/docs/"
        );

        PaymentGatewayOption cashfree = new PaymentGatewayOption(
                "PG-CASHFREE",
                "Cashfree Payments",
                "India-focused payment and payouts platform offering Drop-in / hosted checkout, UPI, cards, netbanking, and automated marketplace settlements.",
                List.of(
                        "Indian marketplaces requiring vendor payouts and split settlements",
                        "Web apps wanting fast UPI-first checkout and bank transfers",
                        "Secondary fallback or multi-gateway redundancy in India"
                ),
                IntegrationComplexity.LOW,
                beginnerOrFastMvp
                        ? "Low effort with Cashfree hosted/drop-in checkout and server-side order status verification."
                        : "Low-to-medium effort combining Payment Gateway APIs with Payouts / Easy Split when marketplace routing is needed.",
                "Strong coverage for Indian domestic merchants and INR/UPI rails; verify supported business entity types and cross-border eligibility in official docs.",
                PRICING_AVAILABILITY_NOTE,
                "https://www.cashfree.com/docs/"
        );

        PaymentGatewayOption stripe = new PaymentGatewayOption(
                "PG-STRIPE",
                "Stripe",
                "Developer-centric global payment infrastructure offering Stripe Checkout, Payment Links, Billing subscriptions, and Connect marketplaces.",
                List.of(
                        "Global card, Apple Pay / Google Pay, and multi-currency checkouts",
                        "SaaS recurring subscriptions and metered billing portals",
                        "Two-sided marketplaces requiring Stripe Connect"
                ),
                beginnerOrFastMvp ? IntegrationComplexity.LOW : IntegrationComplexity.MEDIUM,
                beginnerOrFastMvp
                        ? "Start with prebuilt Stripe Checkout / Payment Links to minimize PCI scope and finish quickly without custom card forms."
                        : "Medium flexibility via PaymentIntents, Customer Portal, and signed webhook lifecycle handlers.",
                "Broad support across North America, Europe, APAC, and select emerging markets, subject to local business entity rules; check Stripe Global Availability docs for exact country onboarding.",
                PRICING_AVAILABILITY_NOTE,
                "https://docs.stripe.com/"
        );

        PaymentGatewayOption paypal = new PaymentGatewayOption(
                "PG-PAYPAL",
                "PayPal",
                "Widely recognized digital wallet and card checkout provider enabling PayPal button payments across global consumer markets.",
                List.of(
                        "Cross-border consumer e-commerce where buyers prefer wallet checkout over entering card numbers",
                        "Secondary wallet option alongside Stripe or regional gateways",
                        "Quick PayPal Checkout buttons for standard web orders"
                ),
                IntegrationComplexity.MEDIUM,
                "Moderate setup using PayPal Orders v2 REST API + JS Checkout SDK plus webhook verification for capture events.",
                "Available in many countries globally for buyer wallets and cross-border transfers, though domestic feature sets and Indian domestic INR rules vary by account type.",
                PRICING_AVAILABILITY_NOTE,
                "https://developer.paypal.com/docs/"
        );

        PaymentGatewayOption paddle = new PaymentGatewayOption(
                "PG-PADDLE",
                "Paddle (Merchant of Record Alternative)",
                "Merchant-of-Record billing platform for digital software and SaaS that handles global checkout, VAT/sales tax compliance, and subscriptions.",
                List.of(
                        "Global SaaS products wanting tax/VAT remittance handled off-plate",
                        "Small teams avoiding multi-region tax compliance setup",
                        "Software license & subscription checkouts worldwide"
                ),
                IntegrationComplexity.LOW,
                "Low integration effort using Paddle.js overlay checkout and subscription lifecycle webhooks.",
                "Strong option for international SaaS founders selling to global customers across regions without local tax entities; verify prohibited-product policies in official docs.",
                PRICING_AVAILABILITY_NOTE,
                "https://developer.paddle.com/"
        );

        PaymentGatewayOption square = new PaymentGatewayOption(
                "PG-SQUARE",
                "Square (Omnichannel / Retail Alternative)",
                "Unified online and in-person point-of-sale payment platform tailored for retail stores, local bookings, and hospitality.",
                List.of(
                        "Local shops syncing online orders with in-person POS inventory",
                        "Appointments, food pickup, or physical retail storefronts"
                ),
                IntegrationComplexity.MEDIUM,
                "Moderate setup with Square Web Payments SDK and Catalog/Orders APIs.",
                "Primarily available in supported markets such as US, Canada, UK, Australia, Japan, and select European countries; check official docs before selecting outside those regions.",
                PRICING_AVAILABILITY_NOTE,
                "https://developer.squareup.com/docs"
        );

        List<PaymentGatewayOption> ordered = new ArrayList<>();
        if (indiaFocus) {
            ordered.add(razorpay);
            ordered.add(cashfree);
            ordered.add(stripe);
            ordered.add(paypal);
            ordered.add(saasFocus ? paddle : square);
            ordered.add(saasFocus ? square : paddle);
        } else if (saasFocus) {
            ordered.add(stripe);
            ordered.add(paddle);
            ordered.add(paypal);
            ordered.add(razorpay);
            ordered.add(cashfree);
            ordered.add(square);
        } else {
            ordered.add(stripe);
            ordered.add(paypal);
            ordered.add(razorpay);
            ordered.add(cashfree);
            ordered.add(square);
            ordered.add(paddle);
        }
        return List.copyOf(ordered);
    }

    private static List<String> buildComparisonSummary(
            boolean indiaFocus,
            boolean saasFocus,
            boolean beginnerOrFastMvp
    ) {
        List<String> summary = new ArrayList<>();
        if (indiaFocus) {
            summary.add("India / INR / UPI focus: Razorpay and Cashfree offer the lowest friction for UPI, RuPay, and domestic cards; choose Cashfree especially if automated vendor payouts are needed.");
        } else {
            summary.add("Regional fit: Stripe and PayPal fit broad international card/wallet checkout, while Razorpay and Cashfree lead for India/INR and UPI-centric commerce.");
        }
        summary.add(beginnerOrFastMvp
                ? "Integration complexity tip: Use prebuilt hosted checkouts (Stripe Checkout, Razorpay Standard Checkout, or Cashfree Drop-in) to launch safely on a short timeline without handling raw card data."
                : "Integration complexity tip: Hosted checkouts cover MVP fast, while custom PaymentIntents / Orders APIs give deeper branding control if timeline permits.");
        summary.add(saasFocus
                ? "SaaS / subscriptions note: Compare Stripe Billing for developer flexibility vs. Paddle (Merchant of Record) when you want global VAT/sales tax handled automatically."
                : "Geographic & wallet note: Pair a primary card/UPI gateway with PayPal when selling cross-border to buyers who prefer digital wallets.");
        summary.add("Verification reminder: Consult each provider's official documentation before finalizing selection—pricing and supported countries change over time.");
        return List.copyOf(summary);
    }

    private static String collectOutOfScopeAndConstraints(BriefAnalysisResponse brief) {
        StringBuilder sb = new StringBuilder();
        if (brief.draftBrief() != null && brief.draftBrief().outOfScope() != null) {
            sb.append(String.join(" ", brief.draftBrief().outOfScope())).append(' ');
        }
        if (brief.draftBrief() != null && brief.draftBrief().constraints() != null) {
            sb.append(String.join(" ", brief.draftBrief().constraints())).append(' ');
        }
        for (Requirement req : safeList(brief.confirmedRequirements())) {
            if ("Constraints".equalsIgnoreCase(req.category())) {
                sb.append(safeText(req.description())).append(' ');
            }
        }
        return sb.toString();
    }

    private static String collectPositiveProjectContext(BriefAnalysisResponse brief, DeveloperPreferences prefs) {
        StringBuilder sb = new StringBuilder();
        sb.append(safeText(brief.originalRequest())).append(' ');
        for (Requirement req : safeList(brief.confirmedRequirements())) {
            sb.append(safeText(req.description())).append(' ');
        }
        for (Requirement req : safeList(brief.unclearRequirements())) {
            sb.append(safeText(req.description())).append(' ');
        }
        for (Deliverable del : safeList(brief.deliverables())) {
            sb.append(safeText(del.description())).append(' ');
        }
        if (brief.draftBrief() != null) {
            sb.append(safeText(brief.draftBrief().title())).append(' ');
            sb.append(safeText(brief.draftBrief().overview())).append(' ');
            if (brief.draftBrief().inScope() != null) {
                sb.append(String.join(" ", brief.draftBrief().inScope())).append(' ');
            }
        }
        if (prefs != null && prefs.additionalNotes() != null) {
            sb.append(prefs.additionalNotes()).append(' ');
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
