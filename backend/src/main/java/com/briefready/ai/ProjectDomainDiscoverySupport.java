package com.briefready.ai;

import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireQuestion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Dynamically discovers project-specific missing decisions and optional-feature confirmation
 * prompts across e-commerce and other project domains without ever promoting unrequested
 * features to confirmed scope or duplicating already-covered/excluded topics.
 */
final class ProjectDomainDiscoverySupport {

    enum ProjectDomain {
        ECOMMERCE,
        PORTFOLIO,
        HEALTHCARE,
        LEARNING,
        BOOKING,
        SAAS_PORTAL,
        GENERAL
    }

    private record DiscoverySpec(
            String ctxId,
            String topicKey,
            String question,
            String reasonTemplate,
            QuestionPriority priority,
            String dimension,
            QuestionInputType inputType,
            List<QuestionOption> options,
            String placeholder,
            Pattern alreadyCoveredPattern,
            Pattern excludedPattern
    ) {
    }

    private static final Pattern ECOMMERCE_EXCLUDE_PATTERN = Pattern.compile(
            "\\b(?:no|without|exclude|excluding|skip|do\\s+not\\s+include|don't\\s+include|not\\s+an?)\\s+(?:online\\s+store|e[-\\s]?commerce)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern ECOMMERCE_SIGNAL = Pattern.compile(
            "\\b(?:e[-\\s]?commerce|online\\s+store|web\\s+store|online\\s+shop|marketplace|storefront|sell\\s+products|merchandise)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PORTFOLIO_SIGNAL = Pattern.compile(
            "\\b(?:portfolio|showcase|personal\\s+website|marketing\\s+site|marketing\\s+website|brochure\\s+site|agency\\s+site|photography\\s+site)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern HEALTHCARE_SIGNAL = Pattern.compile(
            "\\b(?:hospital|clinic|patient|healthcare|medical|telehealth|ehr|doctor|pharmacy)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern LEARNING_SIGNAL = Pattern.compile(
            "\\b(?:learning\\s+platform|lms|course\\s+portal|online\\s+courses?|curriculum|e-learning|elearning|training\\s+portal|edtech|academy)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern BOOKING_SIGNAL = Pattern.compile(
            "\\b(?:booking|appointment|reservation|scheduler|ticketing|event\\s+registration|salon)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SAAS_SIGNAL = Pattern.compile(
            "\\b(?:saas|portal|dashboard|crm|erp|invoice|management\\s+system|internal\\s+tool|backoffice)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMERCE_ONLY_TOPIC_TEXT = Pattern.compile(
            "\\b(?:shopping\\s+cart|add\\s+to\\s+cart|product\\s+catalog|inventory|stock\\s+tracking|out-of-stock|order\\s+tracking|returns\\s+workflow|wishlist)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AUTH_EXCLUSION_PATTERN = Pattern.compile(
            "\\b(?:no\\s+login|without\\s+login|no\\s+auth(?:entication)?|public\\s+only|guest\\s+only|no\\s+user\\s+accounts?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ADMIN_EXCLUSION_PATTERN = Pattern.compile(
            "\\b(?:no\\s+admin(?:\\s+panel|\\s+dashboard)?|without\\s+admin)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_GATEWAY_ALREADY_STATED_PATTERN = Pattern.compile(
            "\\b(?:stripe|paypal|razorpay|square|adyen|cashfree)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<DiscoverySpec> ECOMMERCE_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-ECOM-CATALOG",
                    "ecom_catalog",
                    "How should the product catalog be structured — basic product list, category filters & search, or product variants (size/color)?",
                    "Helps scope catalog structure and optional filtering features for this {type} without assuming unrequested complexity.",
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-CAT-BASIC", "Simple product grid (optional categories skipped)", "Basic product cards with title, image, and price."),
                            new QuestionOption("OPT-CAT-FILTER", "Categories, search, and price filters", "Allows shoppers to browse and filter by product type."),
                            new QuestionOption("OPT-CAT-VARIANTS", "Full catalog with variants (size, color, SKU options)", "Supports configurable product options and search.")
                    ),
                    "Describe product types, variants, or catalog size...",
                    Pattern.compile("\\b(?:product\\s+catalog|catalog|product\\s+listing|categories|variants|product\\s+search|sku\\s+attributes|single\\s+product\\s+only)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+catalog|single\\s+product\\s+only|landing\\s+page\\s+only)\\b", Pattern.CASE_INSENSITIVE)
            ),
            new DiscoverySpec(
                    "CTX-ECOM-CART",
                    "ecom_cart",
                    "Do shoppers need a full shopping cart with optional promo codes/wishlist, or only direct single-item checkout?",
                    "Confirms cart capabilities and whether optional features like coupons or wishlists are needed.",
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-CART-FULL", "Standard multi-item shopping cart", "Add, update quantities, and remove items before checkout."),
                            new QuestionOption("OPT-CART-PROMO", "Shopping cart + optional promo codes / wishlist", "Includes discount codes or saved wishlist items."),
                            new QuestionOption("OPT-DIRECT-BUY", "Direct Buy Now checkout (no full cart)", "Streamlined single-product purchase flow.")
                    ),
                    "Specify cart, wishlist, or coupon needs...",
                    Pattern.compile("\\b(?:shopping\\s+cart|cart|add\\s+to\\s+cart|wishlist|promo\\s+codes?|direct\\s+buy)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+cart|without\\s+cart)\\b", Pattern.CASE_INSENSITIVE)
            ),
            new DiscoverySpec(
                    "CTX-ECOM-AUTH",
                    "user_roles",
                    "Should shoppers check out as guests, or are customer accounts and login required (plus admin access)?",
                    "Clarifies authentication and account scope for this {type} before assuming login workflows.",
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-GUEST-OPT", "Guest checkout + optional customer accounts", "Fast guest checkout with optional sign-in for order history."),
                            new QuestionOption("OPT-AUTH-REQ", "Customer login required to purchase", "All buyers register and sign in before checkout."),
                            new QuestionOption("OPT-GUEST-ONLY", "Guest checkout only (no customer accounts)", "Minimal storefront with admin-only login.")
                    ),
                    "Specify login or social sign-in rules...",
                    Pattern.compile("\\b(?:guest\\s+checkout|customer\\s+accounts?|login|sign\\s+up|authentication|sso|oauth|roles)\\b", Pattern.CASE_INSENSITIVE),
                    AUTH_EXCLUSION_PATTERN
            ),
            new DiscoverySpec(
                    "CTX-ECOM-ADMIN",
                    "admin_panel",
                    "Is a built-in admin panel needed to manage products and store settings, or will updates be handled externally?",
                    "Confirms whether optional store management tools belong in MVP scope or should stay excluded.",
                    QuestionPriority.MEDIUM,
                    "deliverables",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-ADMIN-FULL", "Full product, price, and order admin panel", "Staff can create/edit products and view orders in-app."),
                            new QuestionOption("OPT-ADMIN-LITE", "Lightweight order & status view only", "Manage catalog via seed/import and handle orders in dashboard."),
                            new QuestionOption("OPT-EXCLUDE", "Not needed — manage externally / exclude admin UI", "Do not include an admin dashboard in MVP.")
                    ),
                    "Describe required admin capabilities...",
                    Pattern.compile("\\b(?:admin\\s+panel|admin\\s+dashboard|merchant\\s+dashboard|backoffice|manage\\s+products|store\\s+cms)\\b", Pattern.CASE_INSENSITIVE),
                    ADMIN_EXCLUSION_PATTERN
            ),
            new DiscoverySpec(
                    "CTX-ECOM-INVENTORY",
                    "ecom_inventory",
                    "Are optional inventory tracking and low-stock / out-of-stock controls needed for MVP?",
                    "Asks whether inventory management should be included without automatically adding stock workflows to confirmed scope.",
                    QuestionPriority.LOW,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-INV-TRACK", "Track SKU stock quantities & auto-mark sold out", "Deduct stock automatically on completed orders."),
                            new QuestionOption("OPT-INV-TOGGLE", "Simple in-stock / out-of-stock toggle only", "Manual availability flag without quantity counters."),
                            new QuestionOption("OPT-EXCLUDE", "Not needed for MVP (exclude inventory tracking)", "Skip stock tracking for initial launch.")
                    ),
                    "Specify SKU stock or warehouse rules...",
                    Pattern.compile("\\b(?:inventory|stock\\s+tracking|stock\\s+count|low\\s+stock|out\\s+of\\s+stock|in-stock)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+inventory|without\\s+inventory|unlimited\\s+stock)\\b", Pattern.CASE_INSENSITIVE)
            ),
                    new DiscoverySpec(
                    "CTX-ECOM-ORDERS",
                    "ecom_orders",
                    "Which order management features are needed — customer order tracking, email receipts, or returns/refunds?",
                    "Defines post-checkout order workflows and keeps optional returns/notifications out of scope unless confirmed.",
                    QuestionPriority.MEDIUM,
                    "deliverables",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-ORD-RECEIPT", "Order confirmation emails & order status", "Send basic confirmation and pending/shipped/completed status."),
                            new QuestionOption("OPT-ORD-HIST", "Customer order history & invoices", "Allow customers to view past purchases."),
                            new QuestionOption("OPT-ORD-RETURNS", "Returns, cancellations, or refund requests", "Optional post-purchase return workflow."),
                            new QuestionOption("OPT-EXCLUDE", "Minimal order record only (no customer tracking portal)", "Keep order handling minimal for MVP.")
                    ),
                    "Describe order status stages or return policy...",
                    Pattern.compile("\\b(?:order\\s+tracking|order\\s+history|order\\s+management|order\\s+status|returns?|refunds?|invoices?)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+order\\s+tracking|no\\s+returns)\\b", Pattern.CASE_INSENSITIVE)
            ),
            new DiscoverySpec(
                    "CTX-ECOM-SHIPPING",
                    "shipping_rules",
                    "How should shipping rates and delivery zones be calculated for physical orders?",
                    "Clarifies whether checkout needs flat-rate shipping, carrier rate calculations, local pickup, or free shipping thresholds.",
                    QuestionPriority.HIGH,
                    "deliverables",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-SHIP-FLAT", "Flat-rate shipping + free shipping threshold", "Simple fixed delivery fee with optional free-shipping minimum."),
                            new QuestionOption("OPT-SHIP-CARRIER", "Live carrier-calculated rates (FedEx / UPS / DHL / Shiprocket)", "Real-time rate quotes by weight and destination."),
                            new QuestionOption("OPT-SHIP-PICKUP", "Local delivery zones or store pickup only", "Fixed service radius without third-party carrier APIs."),
                            new QuestionOption("OPT-EXCLUDE", "No shipping rate calculation needed (digital only / handled offline)", "Exclude automated shipping calculation from MVP.")
                    ),
                    "Specify shipping regions, carriers, or delivery rules...",
                    Pattern.compile("\\b(?:flat[-\\s]?rate\\s+shipping|carrier\\s+rates?|fedex|ups|dhl|shiprocket|delhivery|shipping\\s+zones?|shipping\\s+fee|free\\s+shipping|local\\s+pickup)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:digital\\s+only|downloads?\\s+only|virtual\\s+only|no\\s+shipping|no\\s+physical)\\b", Pattern.CASE_INSENSITIVE)
            )
    );

    private static final List<DiscoverySpec> PORTFOLIO_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-PORTFOLIO-SHOWCASE",
                    "portfolio_showcase",
                    "Should portfolio projects use a simple visual gallery or dedicated case-study pages with filters?",
                    "Clarifies showcase depth and optional filtering for your {type} without adding unrequested pages.",
                    QuestionPriority.MEDIUM,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-PORT-GRID", "Clean project showcase grid", "Simple cards with summary and external links."),
                            new QuestionOption("OPT-PORT-CASE", "Dedicated case-study pages + category filters", "Detailed write-ups, galleries, and tags per project.")
                    ),
                    "Specify number of projects or categories...",
                    Pattern.compile("\\b(?:case\\s+stud|project\\s+gallery|showcase\\s+grid|portfolio\\s+items|category\\s+filters)\\b", Pattern.CASE_INSENSITIVE),
                    null
            ),
            new DiscoverySpec(
                    "CTX-PORTFOLIO-CMS",
                    "cms_editing",
                    "Do you want an optional admin/CMS editor to add projects yourself, or is static content fine for MVP?",
                    "Confirms whether content editing tools are required or should be excluded to stay lightweight.",
                    QuestionPriority.MEDIUM,
                    "deliverables",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-CMS-YES", "Lightweight CMS / admin editor", "Update portfolio projects and text without editing code."),
                            new QuestionOption("OPT-EXCLUDE", "Static content only (no CMS/admin needed)", "Keep MVP fast and database-free.")
                    ),
                    "Note preferred CMS if applicable...",
                    Pattern.compile("\\b(?:cms|headless|content\\s+editor|self-edit|admin\\s+panel|static\\s+content)\\b", Pattern.CASE_INSENSITIVE),
                    ADMIN_EXCLUSION_PATTERN
            ),
            new DiscoverySpec(
                    "CTX-PORTFOLIO-CONTACT",
                    "contact_capture",
                    "Is an interactive contact / inquiry form needed, or just direct email and social links?",
                    "Checks whether optional lead-capture and spam protection need to be built.",
                    QuestionPriority.LOW,
                    "scope",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-CONTACT-FORM", "Contact form with email notification", "Capture visitor inquiries safely."),
                            new QuestionOption("OPT-EXCLUDE", "Direct email & social links only (no form backend)", "Simple clickable links without form backend.")
                    ),
                    "Specify form fields or booking link...",
                    Pattern.compile("\\b(?:contact\\s+form|inquiry\\s+form|lead\\s+form|email\\s+links)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+contact\\s+form|without\\s+form)\\b", Pattern.CASE_INSENSITIVE)
            )
    );

    private static final List<DiscoverySpec> HEALTHCARE_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-HEALTH-WORKFLOWS",
                    "health_workflows",
                    "Which clinical workflows belong in MVP — appointment scheduling, patient check-in, or optional lab/prescription records?",
                    "Clarifies essential vs optional modules for this {type} so clinical scope stays tightly bounded.",
                    QuestionPriority.HIGH,
                    "deliverables",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-HLTH-APPT", "Appointment booking & doctor schedule", "Manage visit slots and calendar conflicts."),
                            new QuestionOption("OPT-HLTH-RECORDS", "Patient profiles & visit notes", "Core patient history and encounter records."),
                            new QuestionOption("OPT-HLTH-OPT", "Optional prescriptions / lab report uploads", "Include only if required in Phase 1."),
                            new QuestionOption("OPT-EXCLUDE", "Keep strictly to confirmed workflow (no extras)", "Exclude optional clinical add-ons for MVP.")
                    ),
                    "List exact workflows needed at launch...",
                    Pattern.compile("\\b(?:patient\\s+records|check-in|appointment|prescription|lab\\s+report|visit\\s+notes|telehealth)\\b", Pattern.CASE_INSENSITIVE),
                    null
            ),
            new DiscoverySpec(
                    "CTX-HEALTH-COMPLIANCE",
                    "health_compliance",
                    "What patient data privacy, audit-logging, or healthcare compliance rules must the system satisfy?",
                    "Healthcare systems often need strict access audit logs and privacy guarantees before architecture is locked.",
                    QuestionPriority.HIGH,
                    "constraints",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-HIPAA", "Strict HIPAA / healthcare compliance + audit logs", "Full encrypted storage and access auditing."),
                            new QuestionOption("OPT-PRIV-STD", "Standard role-based privacy & HTTPS", "Internal clinic use without formal external certification."),
                            new QuestionOption("OPT-MOCK-DATA", "Synthetic / non-PHI demo data for prototype", "No live patient data handled initially.")
                    ),
                    "Name applicable regional health standards...",
                    Pattern.compile("\\b(?:hipaa|phi|gdpr|compliance|audit\\s+log|medical\\s+privacy|data\\s+residency)\\b", Pattern.CASE_INSENSITIVE),
                    null
            )
    );

    private static final List<DiscoverySpec> LEARNING_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-LMS-CONTENT",
                    "lms_content",
                    "Which learning formats and optional features are needed — video/reading lessons, quizzes, or completion certificates?",
                    "Defines core course structure and asks whether optional assessments or certificates belong in MVP.",
                    QuestionPriority.HIGH,
                    "deliverables",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-LMS-LESSONS", "Structured modules with video / reading lessons", "Core course catalog and lesson viewer."),
                            new QuestionOption("OPT-LMS-QUIZ", "Optional quizzes & progress tracking", "Check student comprehension and completion %."),
                            new QuestionOption("OPT-LMS-CERT", "Optional PDF completion certificates", "Auto-generate certificates upon finishing."),
                            new QuestionOption("OPT-EXCLUDE", "Lessons only — skip quizzes/certificates for MVP", "Keep initial LMS scope minimal.")
                    ),
                    "Describe lesson format or assessment rules...",
                    Pattern.compile("\\b(?:video\\s+lessons?|curriculum|quiz(?:zes)?|assessment|certificate|progress\\s+tracking|assignments?)\\b", Pattern.CASE_INSENSITIVE),
                    null
            )
    );

    private static final List<DiscoverySpec> BOOKING_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-BOOKING-RULES",
                    "booking_rules",
                    "What booking rules and optional reminders are needed — live slot calendar, cancellations/rescheduling, or automated notifications?",
                    "Clarifies reservation constraints and optional reminder automation before building scheduling logic.",
                    QuestionPriority.HIGH,
                    "scope",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-BOOK-SLOTS", "Real-time availability calendar & conflict prevention", "Prevent double-bookings across slots."),
                            new QuestionOption("OPT-BOOK-CANCEL", "Customer self-service cancel / reschedule rules", "Allow updates within an allowed window."),
                            new QuestionOption("OPT-BOOK-REMIND", "Optional automated email/SMS reminders", "Reduce no-shows before appointments."),
                            new QuestionOption("OPT-EXCLUDE", "Simple request-a-slot form only (manual confirmation)", "Defer calendar automation.")
                    ),
                    "Specify buffer times or cancellation window...",
                    Pattern.compile("\\b(?:availability|time\\s+slots?|cancel(?:lation)?|reschedul|double[-\\s]booking|reminders?)\\b", Pattern.CASE_INSENSITIVE),
                    null
            )
    );

    private static final List<DiscoverySpec> GENERAL_APP_SPECS = List.of(
            new DiscoverySpec(
                    "CTX-DOMAIN-ADMIN",
                    "admin_panel",
                    "Does this {type} need an internal admin / operator dashboard, or can configuration be managed outside the UI?",
                    "Confirms whether optional administration screens are needed without assuming unrequested backoffice scope.",
                    QuestionPriority.MEDIUM,
                    "deliverables",
                    QuestionInputType.SINGLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-ADMIN-YES", "Yes — include basic admin management screen", "View/manage core records and users in-app."),
                            new QuestionOption("OPT-EXCLUDE", "Not needed — exclude admin UI for MVP", "Keep build strictly focused on primary user workflow.")
                    ),
                    "List any admin actions required...",
                    Pattern.compile("\\b(?:admin\\s+panel|admin\\s+dashboard|backoffice|admin\\s+view|manage\\s+users)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:no\\s+admin|without\\s+admin|stateless|single\\s+page)\\b", Pattern.CASE_INSENSITIVE)
            ),
            new DiscoverySpec(
                    "CTX-DOMAIN-OPTIONAL",
                    "optional_features",
                    "Should optional workflow helpers like CSV/PDF export or automated notifications be included for MVP, or left out of scope?",
                    "Checks common optional capabilities explicitly so nothing is added to confirmed scope without client approval.",
                    QuestionPriority.LOW,
                    "scope",
                    QuestionInputType.MULTIPLE_CHOICE,
                    List.of(
                            new QuestionOption("OPT-OPT-NOTIFY", "Email or in-app status notifications", "Notify users when key events happen."),
                            new QuestionOption("OPT-OPT-EXPORT", "CSV or PDF report export", "Allow downloading records for offline sharing."),
                            new QuestionOption("OPT-EXCLUDE", "None needed — keep MVP strictly to confirmed core scope", "Do not include optional export or notification extras.")
                    ),
                    "Name any optional enhancement to include or exclude...",
                    Pattern.compile("\\b(?:export|csv|pdf\\s+export|notifications?|alerts?|email\\s+updates?|optional\\s+features?)\\b", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("\\b(?:mvp\\s+only|core\\s+only|no\\s+extras)\\b", Pattern.CASE_INSENSITIVE)
            )
    );

    private static final Pattern BUDGET_COVERED_PATTERN = Pattern.compile(
            "\\b(?:budget|cost\\s+cap|price\\s+cap|pricing\\s+limit|free\\s+tier|\\$\\s?\\d+|usd|eur|inr|no\\s+budget\\s+limit)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final DiscoverySpec BUDGET_SPEC = new DiscoverySpec(
            "CTX-PROJECT-BUDGET",
            "project_budget",
            "Is there a target budget or hosting cost tier we should design this {type} around?",
            "Identifies missing budget constraints so scope, third-party tools, and hosting stay realistic for your {type}.",
            QuestionPriority.MEDIUM,
            "constraints",
            QuestionInputType.SINGLE_CHOICE,
            List.of(
                    new QuestionOption("OPT-BUDGET-LOW", "Low-cost / free-tier infrastructure ($0–$2,000 MVP)", "Prefer free-tier managed hosting and minimal paid APIs."),
                    new QuestionOption("OPT-BUDGET-MOD", "Moderate MVP budget ($2,000–$10,000)", "Supports standard managed DB and third-party SaaS APIs."),
                    new QuestionOption("OPT-BUDGET-FLEX", "Flexible / enterprise budget ($10,000+)", "Prioritize reliability, SLAs, and compliance."),
                    new QuestionOption("OPT-EXCLUDE", "No fixed budget limit yet (keep recommendations lean)", "Leave open while still avoiding unnecessary bloat.")
            ),
            "Or enter an exact target budget (e.g. $3,500)...",
            BUDGET_COVERED_PATTERN,
            null
    );

    private ProjectDomainDiscoverySupport() {
    }

    static ProjectDomain detectDomain(String resolvedProjectType, String fullContext) {
        String primary = (safeText(resolvedProjectType) + " " + safeText(fullContext)).toLowerCase(Locale.ROOT);
        boolean commerceExcluded = ECOMMERCE_EXCLUDE_PATTERN.matcher(primary).find();

        if (!commerceExcluded && (ECOMMERCE_SIGNAL.matcher(safeText(resolvedProjectType)).find()
                || ECOMMERCE_SIGNAL.matcher(primary).find())) {
            return ProjectDomain.ECOMMERCE;
        }
        if (HEALTHCARE_SIGNAL.matcher(primary).find()) {
            return ProjectDomain.HEALTHCARE;
        }
        if (LEARNING_SIGNAL.matcher(primary).find()) {
            return ProjectDomain.LEARNING;
        }
        if (BOOKING_SIGNAL.matcher(primary).find()) {
            return ProjectDomain.BOOKING;
        }
        if (PORTFOLIO_SIGNAL.matcher(primary).find()) {
            return ProjectDomain.PORTFOLIO;
        }
        if (SAAS_SIGNAL.matcher(primary).find()) {
            return ProjectDomain.SAAS_PORTAL;
        }
        return ProjectDomain.GENERAL;
    }

    static boolean isIrrelevantForDomain(String combinedQuestionText, ProjectDomain domain, String fullContext) {
        if (domain != ProjectDomain.ECOMMERCE
                && COMMERCE_ONLY_TOPIC_TEXT.matcher(combinedQuestionText).find()
                && !ECOMMERCE_SIGNAL.matcher(fullContext).find()) {
            return true;
        }
        if (AUTH_EXCLUSION_PATTERN.matcher(fullContext).find()
                && Pattern.compile("\\b(?:login|authentication|customer\\s+accounts?|sign\\s+up)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(combinedQuestionText).find()) {
            return true;
        }
        if (ADMIN_EXCLUSION_PATTERN.matcher(fullContext).find()
                && Pattern.compile("\\b(?:admin\\s+panel|admin\\s+dashboard|backoffice)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(combinedQuestionText).find()) {
            return true;
        }
        return false;
    }

    static boolean isAlreadyDecidedAndUncontested(
            String combinedQuestionText,
            String confirmedAndRequestContext,
            String unresolvedItemsText
    ) {
        Set<String> questionTopics = ConditionalFollowUpSupport.extractSemanticTopics(combinedQuestionText);
        if (questionTopics.contains("payment_methods")
                && PAYMENT_GATEWAY_ALREADY_STATED_PATTERN.matcher(confirmedAndRequestContext).find()
                && !PAYMENT_GATEWAY_ALREADY_STATED_PATTERN.matcher(unresolvedItemsText).find()) {
            return true;
        }
        if (questionTopics.contains("project_budget")
                && BUDGET_COVERED_PATTERN.matcher(confirmedAndRequestContext).find()
                && !BUDGET_COVERED_PATTERN.matcher(unresolvedItemsText).find()) {
            return true;
        }
        if (questionTopics.contains("ecom_inventory")
                && Pattern.compile("\\b(?:no\\s+inventory|without\\s+inventory|unlimited\\s+stock|inventory\\s+tracking)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(confirmedAndRequestContext).find()
                && !unresolvedItemsText.toLowerCase(Locale.ROOT).contains("inventory")) {
            return true;
        }
        return false;
    }

    static List<QuestionnaireQuestion> buildMissingDomainQuestions(
            QuestionnaireGenerationRequest request,
            ProjectDomain domain,
            String resolvedProjectType,
            String fullContext,
            String allPreviousHints,
            Set<String> coveredTopics,
            Set<String> coveredTargetIds,
            int startingIndex
    ) {
        List<DiscoverySpec> specs = new ArrayList<>();
        switch (domain) {
            case ECOMMERCE -> specs.addAll(ECOMMERCE_SPECS);
            case PORTFOLIO -> specs.addAll(PORTFOLIO_SPECS);
            case HEALTHCARE -> {
                specs.addAll(HEALTHCARE_SPECS);
                specs.add(GENERAL_APP_SPECS.get(0));
            }
            case LEARNING -> {
                specs.addAll(LEARNING_SPECS);
                specs.add(GENERAL_APP_SPECS.get(0));
            }
            case BOOKING -> {
                specs.addAll(BOOKING_SPECS);
                specs.add(GENERAL_APP_SPECS.get(0));
            }
            case SAAS_PORTAL, GENERAL -> specs.addAll(GENERAL_APP_SPECS);
        }
        specs.add(BUDGET_SPEC);

        List<QuestionnaireQuestion> result = new ArrayList<>();
        int index = startingIndex;
        String displayDomain = (resolvedProjectType == null || resolvedProjectType.isBlank())
                ? defaultLabel(domain)
                : resolvedProjectType.trim();

        for (DiscoverySpec spec : specs) {
            if (isAlreadyHandled(spec, request.previousAnswers(), fullContext, allPreviousHints, coveredTopics, coveredTargetIds)) {
                continue;
            }
            String reason = spec.reasonTemplate().replace("{type}", displayDomain);
            String question = spec.question().replace("{type}", displayDomain);
            result.add(new QuestionnaireQuestion(
                    "Q-" + index++,
                    question,
                    reason,
                    spec.priority(),
                    spec.dimension(),
                    spec.inputType(),
                    spec.options(),
                    List.of(spec.ctxId()),
                    true,
                    true,
                    true,
                    spec.placeholder(),
                    null
            ));
            coveredTopics.add(spec.topicKey());
            coveredTargetIds.add(spec.ctxId());
        }

        return result;
    }

    private static boolean isAlreadyHandled(
            DiscoverySpec spec,
            List<QuestionnaireAnswer> previousAnswers,
            String fullContext,
            String allPreviousHints,
            Set<String> coveredTopics,
            Set<String> coveredTargetIds
    ) {
        if (coveredTargetIds.contains(spec.ctxId()) || coveredTopics.contains(spec.topicKey())) {
            return true;
        }
        if (hasAnswerId(previousAnswers, spec.ctxId())) {
            return true;
        }
        if (ConditionalFollowUpSupport.extractSemanticTopics(allPreviousHints).contains(spec.topicKey())) {
            return true;
        }
        if (spec.excludedPattern() != null && spec.excludedPattern().matcher(fullContext).find()) {
            return true;
        }
        return spec.alreadyCoveredPattern() != null && spec.alreadyCoveredPattern().matcher(fullContext).find();
    }

    private static boolean hasAnswerId(List<QuestionnaireAnswer> answers, String targetId) {
        if (answers == null) {
            return false;
        }
        for (QuestionnaireAnswer answer : answers) {
            if (answer != null && answer.questionId() != null
                    && targetId.equalsIgnoreCase(answer.questionId().trim())) {
                return true;
            }
        }
        return false;
    }

    private static String defaultLabel(ProjectDomain domain) {
        return switch (domain) {
            case ECOMMERCE -> "e-commerce project";
            case PORTFOLIO -> "portfolio website";
            case HEALTHCARE -> "healthcare system";
            case LEARNING -> "learning platform";
            case BOOKING -> "booking platform";
            case SAAS_PORTAL -> "web portal";
            case GENERAL -> "project";
        };
    }

    private static String safeText(String value) {
        return value == null ? "" : value.trim();
    }
}
