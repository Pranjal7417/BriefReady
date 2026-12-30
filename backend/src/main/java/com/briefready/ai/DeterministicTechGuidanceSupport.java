package com.briefready.ai;

import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.TechGuidanceCategory; 
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechnologyAlternative;
import com.briefready.api.brief.dto.TechnologyExplanation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deterministic advisory recommendation builder covering frontend, backend, database, security,
 * testing, and deployment, calibrated to budget, timeline, complexity, developer experience,
 * preferred languages, and verified project scope while avoiding unnecessary complexity.
 */
public final class DeterministicTechGuidanceSupport {

    public static final String ADVISORY_DISCLAIMER =
            "Advisory technical recommendations only — kept strictly separate from client-confirmed requirements and deliverables.";

    private static final Pattern STATELESS_NO_DB_PATTERN = Pattern.compile(
            "\\b(?:no\\s+database|stateless|without\\s+(?:a\\s+)?database|no\\s+persistence)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AUTH_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:login|auth|authentication|role[-\\s]based|sso|admin|account|portal|checkout|payment)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CONSTRAINED_TECH_PATTERN = Pattern.compile(
            "\\b(?:kubernetes|k8s|microservice(?:s)?|kafka|rabbitmq|elasticsearch|graphql\\s+federation|terraform\\s+multi[-\\s]region|service\\s+mesh|istio)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private DeterministicTechGuidanceSupport() {
    }

    public static TechGuidanceResponse buildFallbackResponse(TechGuidanceRequest request) {
        BriefAnalysisResponse brief = request.briefAnalysis();
        DeveloperPreferences prefs = request.developerPreferences();

        boolean constrained = isConstrainedContext(prefs);
        List<String> confirmedRefs = collectConfirmedReferences(brief);
        List<String> globalAvoided = buildGlobalAvoidedList(brief, prefs, constrained);
        List<String> blockers = collectUnresolvedBlockers(brief);

        List<CategoryRecommendation> recommendations = List.of(
                buildRecommendationForCategory(TechGuidanceCategory.FRONTEND, brief, prefs, confirmedRefs),
                buildRecommendationForCategory(TechGuidanceCategory.BACKEND, brief, prefs, confirmedRefs),
                buildRecommendationForCategory(TechGuidanceCategory.DATABASE, brief, prefs, confirmedRefs),
                buildRecommendationForCategory(TechGuidanceCategory.SECURITY, brief, prefs, confirmedRefs),
                buildRecommendationForCategory(TechGuidanceCategory.TESTING, brief, prefs, confirmedRefs),
                buildRecommendationForCategory(TechGuidanceCategory.DEPLOYMENT, brief, prefs, confirmedRefs)
        );

        String overview = buildArchitectureOverview(brief, prefs, constrained);
        List<TechnologyExplanation> explanations = DeterministicTechnologyExplanationSupport.explainAll(
                brief,
                prefs,
                recommendations
        );
        PaymentGuidance paymentGuidance = DeterministicPaymentGuidanceSupport.isPaymentRelatedProject(brief, prefs)
                ? DeterministicPaymentGuidanceSupport.buildGuidance(brief, prefs)
                : null;

        return new TechGuidanceResponse(
                ADVISORY_DISCLAIMER,
                overview,
                recommendations,
                globalAvoided,
                blockers,
                explanations,
                paymentGuidance
        );
    }

    public static CategoryRecommendation buildRecommendationForCategory(
            TechGuidanceCategory category,
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            List<String> confirmedRefs
    ) {
        boolean constrained = isConstrainedContext(prefs);
        String briefText = collectBriefText(brief);
        List<String> outOfScope = brief.draftBrief() != null && brief.draftBrief().outOfScope() != null
                ? brief.draftBrief().outOfScope()
                : List.of();
        List<String> langs = normalizeLanguages(prefs.preferredLanguages());

        return switch (category) {
            case FRONTEND -> recommendFrontend(prefs, constrained, langs, outOfScope, confirmedRefs);
            case BACKEND -> recommendBackend(prefs, constrained, langs, confirmedRefs);
            case DATABASE -> recommendDatabase(briefText, outOfScope, prefs, constrained, langs, confirmedRefs);
            case SECURITY -> recommendSecurity(briefText, prefs, constrained, confirmedRefs);
            case TESTING -> recommendTesting(prefs, constrained, langs, confirmedRefs);
            case DEPLOYMENT -> recommendDeployment(prefs, constrained, confirmedRefs);
        };
    }

    public static boolean isConstrainedContext(DeveloperPreferences prefs) {
        if (prefs == null) {
            return true;
        }
        return prefs.experienceLevel() == ExperienceLevel.BEGINNER
                || prefs.budgetTier() == BudgetTier.LOW
                || prefs.projectComplexity() == ProjectComplexity.SIMPLE
                || (prefs.developmentTimeline() != null && prefs.developmentTimeline().durationDays() <= 21);
    }

    public static boolean containsUnnecessaryHeavyTech(String text) {
        return text != null && CONSTRAINED_TECH_PATTERN.matcher(text).find();
    }

    public static List<String> buildGlobalAvoidedList(
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            boolean constrained
    ) {
        Set<String> avoided = new LinkedHashSet<>();
        if (constrained) {
            avoided.add("Kubernetes & multi-cluster orchestration (unnecessary ops overhead for "
                    + prefs.developmentTimeline().durationDays() + "-day / "
                    + prefs.projectComplexity().name().toLowerCase(Locale.ROOT) + " scope)");
            avoided.add("Distributed microservices split & event brokers like Kafka (use modular monolith first)");
            avoided.add("Custom hand-rolled authentication crypto or distributed caches like Redis unless load requires it");
        } else {
            avoided.add("Multi-cloud active-active federation and speculative over-engineering prior to validated load");
        }

        if (brief.draftBrief() != null && brief.draftBrief().outOfScope() != null) {
            for (String excluded : brief.draftBrief().outOfScope()) {
                if (excluded != null && !excluded.isBlank()) {
                    String lower = excluded.toLowerCase(Locale.ROOT);
                    if (lower.contains("mobile") || lower.contains("ios") || lower.contains("android")) {
                        avoided.add("Native mobile frameworks (React Native / Flutter / Swift / Kotlin) excluded by project outOfScope");
                    }
                    if (lower.contains("payment") || lower.contains("e-commerce")) {
                        avoided.add("Payment gateway SDKs and checkout processors excluded by project outOfScope");
                    }
                }
            }
        }
        return List.copyOf(avoided);
    }

    public static List<String> collectUnresolvedBlockers(BriefAnalysisResponse brief) {
        Set<String> blockers = new LinkedHashSet<>();
        for (Contradiction conflict : safeList(brief.contradictions())) {
            if (conflict != null && conflict.description() != null) {
                blockers.add("Active conflict: " + conflict.description());
            }
        }
        ReadinessAssessment readiness = brief.readinessAssessment();
        if (readiness != null) {
            if (readiness.scope() != ReadinessStatus.READY) {
                blockers.add("Scope readiness (" + readiness.scope() + "): " + safeReason(readiness.reasonFor("scope"), "unresolved scope details"));
            }
            if (readiness.timeline() != ReadinessStatus.READY) {
                blockers.add("Timeline readiness (" + readiness.timeline() + "): " + safeReason(readiness.reasonFor("timeline"), "calendar dates pending"));
            }
            if (readiness.responsibilities() != ReadinessStatus.READY) {
                blockers.add("Responsibilities readiness (" + readiness.responsibilities() + "): " + safeReason(readiness.reasonFor("responsibilities"), "ownership pending"));
            }
            if (readiness.constraints() != ReadinessStatus.READY) {
                blockers.add("Constraints readiness (" + readiness.constraints() + "): " + safeReason(readiness.reasonFor("constraints"), "limits pending"));
            }
            if (readiness.acceptanceCriteria() != ReadinessStatus.READY) {
                blockers.add("Acceptance Criteria readiness (" + readiness.acceptanceCriteria() + "): " + safeReason(readiness.reasonFor("acceptanceCriteria"), "sign-off criteria pending"));
            }
        }
        return List.copyOf(blockers);
    }

    public static List<String> collectConfirmedReferences(BriefAnalysisResponse brief) {
        List<String> refs = new ArrayList<>();
        for (Requirement req : safeList(brief.confirmedRequirements())) {
            if (req != null && req.id() != null && req.description() != null) {
                refs.add(req.id() + ": " + req.description());
            }
        }
        for (Deliverable del : safeList(brief.deliverables())) {
            if (del != null && del.confirmed() && del.description() != null) {
                refs.add(del.id() + ": " + del.description());
            }
        }
        if (refs.isEmpty()) {
            refs.add("Advisory baseline derived from submitted project brief context");
        }
        return refs.stream().limit(6).toList();
    }

    private static CategoryRecommendation recommendFrontend(
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> langs,
            List<String> outOfScope,
            List<String> confirmedRefs
    ) {
        boolean prefersTypeScript = langs.contains("typescript") || langs.contains("javascript");
        boolean prefersPythonOnly = langs.contains("python") && !prefersTypeScript;

        String choice;
        String rationale;
        List<TechnologyAlternative> alternatives;
        List<String> avoided = new ArrayList<>(List.of("Micro-frontends / Module Federation"));

        if (prefersPythonOnly && prefs.experienceLevel() == ExperienceLevel.BEGINNER) {
            choice = "FastAPI + Jinja2 / HTMX server-rendered UI";
            rationale = "Matches Python preference and BEGINNER experience while keeping a single codebase for a "
                    + prefs.developmentTimeline().durationDays() + "-day timeline.";
            alternatives = List.of(
                    new TechnologyAlternative("React + TypeScript + Vite", "Choose if richer interactive client state is needed later."),
                    new TechnologyAlternative("Tailwind CSS + Alpine.js", "Lightweight enhancement when minimal JS interactivity suffices.")
            );
            avoided.add("Separate SPA build pipeline + GraphQL client state");
        } else {
            choice = "React + TypeScript + Vite + Tailwind CSS";
            rationale = (constrained
                    ? "Fast single-SPA setup with predictable styling that minimizes build complexity for a "
                            + prefs.developmentTimeline().durationDays() + "-day / " + prefs.budgetTier() + " budget build."
                    : "Component-typed UI stack supporting modular scaling across " + prefs.projectComplexity() + " project workflows.");
            alternatives = List.of(
                    new TechnologyAlternative("Next.js (App Router)", "Use when SEO, SSR, or unified full-stack Node routing is prioritized."),
                    new TechnologyAlternative("Vue 3 + TypeScript + Vite", "Simpler template ergonomics if team prefers Vue over React.")
            );
            if (constrained) {
                avoided.add("Redux Toolkit / enterprise state machines & custom design-system monorepos");
            }
        }

        if (outOfScope.stream().anyMatch(s -> s.toLowerCase(Locale.ROOT).contains("mobile"))) {
            avoided.add("React Native / Flutter mobile apps (explicitly out of scope)");
        }

        return new CategoryRecommendation(
                TechGuidanceCategory.FRONTEND,
                choice,
                rationale,
                alternatives,
                List.copyOf(avoided),
                confirmedRefs
        );
    }

    private static CategoryRecommendation recommendBackend(
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> langs,
            List<String> confirmedRefs
    ) {
        String choice;
        String rationale;
        List<TechnologyAlternative> alternatives;
        List<String> avoided = constrained
                ? List.of("Distributed microservices", "Kubernetes service mesh", "Apache Kafka event streaming")
                : List.of("Premature multi-service split before domain boundaries stabilize");

        if (langs.contains("java")) {
            choice = "Java 21 + Spring Boot (Modular Monolith REST API)";
            rationale = "Aligns directly with preferred language Java, provides validation/OpenAPI out of the box, and fits "
                    + prefs.experienceLevel() + " delivery cleanly in one deployable service.";
            alternatives = List.of(
                    new TechnologyAlternative("Node.js + TypeScript (Fastify / Express)", "Simpler single-language option if team wants JS end-to-end."),
                    new TechnologyAlternative("Python + FastAPI", "Rapid typed REST API option for lightweight JSON services.")
            );
        } else if (langs.contains("python")) {
            choice = "Python + FastAPI (Modular Monolith API)";
            rationale = "Matches preferred language Python with automatic OpenAPI schemas and low boilerplate for a "
                    + prefs.developmentTimeline().durationDays() + "-day schedule.";
            alternatives = List.of(
                    new TechnologyAlternative("Django + Django REST Framework", "Batteries-included admin and ORM when rapid CRUD backoffice matters."),
                    new TechnologyAlternative("Node.js + TypeScript (Express / NestJS)", "Shared TypeScript types across frontend and backend.")
            );
        } else if (langs.contains("go")) {
            choice = "Go + Standard net/http (or Chi) Modular Service";
            rationale = "Matches preferred Go stack with single-binary deployment and minimal runtime cost under " + prefs.budgetTier() + " budget.";
            alternatives = List.of(
                    new TechnologyAlternative("Node.js + TypeScript (Fastify)", "Faster iteration if UI engineers also write API routes."),
                    new TechnologyAlternative("Java 21 + Spring Boot", "Richer enterprise middleware ecosystem if needed later.")
            );
        } else {
            choice = "Node.js + TypeScript + Express (or Fastify) Modular Monolith";
            rationale = "Shares TypeScript across frontend and backend, reducing context switching for a "
                    + prefs.developmentTimeline().durationDays() + "-day " + prefs.experienceLevel() + " build.";
            alternatives = List.of(
                    new TechnologyAlternative("Java 21 + Spring Boot", "Stronger static architecture and Bean Validation for complex domains."),
                    new TechnologyAlternative("Python + FastAPI", "Concise backend if team prefers Python.")
            );
        }

        return new CategoryRecommendation(
                TechGuidanceCategory.BACKEND,
                choice,
                rationale,
                alternatives,
                avoided,
                confirmedRefs
        );
    }

    private static CategoryRecommendation recommendDatabase(
            String briefText,
            List<String> outOfScope,
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> langs,
            List<String> confirmedRefs
    ) {
        boolean explicitlyStateless = STATELESS_NO_DB_PATTERN.matcher(briefText).find()
                || outOfScope.stream().anyMatch(s -> STATELESS_NO_DB_PATTERN.matcher(s).find());

        if (explicitlyStateless) {
            return new CategoryRecommendation(
                    TechGuidanceCategory.DATABASE,
                    "Stateless in-memory request processing (no database required for MVP)",
                    "Client scope/constraints specify stateless operation with no database needed, avoiding provisioning and migration overhead.",
                    List.of(
                            new TechnologyAlternative("SQLite", "Drop-in embedded file storage if lightweight persistence is added later."),
                            new TechnologyAlternative("Managed PostgreSQL", "Standard relational DB if multi-instance persistence becomes required.")
                    ),
                    List.of("Redis cluster", "Elasticsearch", "Sharded NoSQL clusters"),
                    confirmedRefs
            );
        }

        if (prefs.budgetTier() == BudgetTier.LOW && prefs.projectComplexity() == ProjectComplexity.SIMPLE) {
            return new CategoryRecommendation(
                    TechGuidanceCategory.DATABASE,
                    "SQLite or Managed PostgreSQL (Free / Starter Tier, e.g. Neon / Supabase)",
                    "Fits LOW budget and SIMPLE complexity without paid cluster management while keeping clean relational data integrity.",
                    List.of(
                            new TechnologyAlternative("Managed PostgreSQL", "Preferred when concurrent writes or cloud scaling exceed single-file SQLite."),
                            new TechnologyAlternative("MySQL 8", "Familiar relational option on traditional shared hosting.")
                    ),
                    List.of("Kafka", "Elasticsearch", "Distributed NoSQL sharding"),
                    confirmedRefs
            );
        }

        return new CategoryRecommendation(
                TechGuidanceCategory.DATABASE,
                "Managed PostgreSQL (Single Primary Instance)",
                "Reliable relational backbone suited for structured project entities without distributed-database operational overhead on a "
                        + prefs.developmentTimeline().durationDays() + "-day timeline.",
                List.of(
                        new TechnologyAlternative("SQLite", "Ultra-low-cost single-node choice for low-traffic prototypes."),
                        new TechnologyAlternative("Managed MySQL", "Viable relational alternative if team already operates MySQL.")
                ),
                constrained
                        ? List.of("Redis caching cluster", "MongoDB/Cassandra sharding", "Separate analytics data warehouse")
                        : List.of("Multi-region active-active database replication unless SLA mandates it"),
                confirmedRefs
        );
    }

    private static CategoryRecommendation recommendSecurity(
            String briefText,
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> confirmedRefs
    ) {
        boolean needsUserAuth = AUTH_SIGNAL_PATTERN.matcher(briefText).find();

        if (!needsUserAuth) {
            return new CategoryRecommendation(
                    TechGuidanceCategory.SECURITY,
                    "HTTPS/TLS, strict DTO input validation, CORS allowlist, and environment-only secrets",
                    "Protects public/stateless workflows immediately without adding premature identity-provider complexity.",
                    List.of(
                            new TechnologyAlternative("Managed Auth (Auth0 / Clerk / Supabase Auth)", "Add later only if user accounts or gated dashboards are introduced."),
                            new TechnologyAlternative("API key / HMAC request signing", "Lightweight protection if exposing server-to-server webhooks.")
                    ),
                    List.of("Custom OAuth server implementation", "Enterprise HashiCorp Vault clusters for small MVP"),
                    confirmedRefs
            );
        }

        String choice = prefs.experienceLevel() == ExperienceLevel.BEGINNER || constrained
                ? "Managed Auth (Clerk / Supabase Auth) + strict server-side input validation & HTTPS"
                : "HTTP-only session / JWT RBAC (or Managed OIDC) + server-side validation, CORS & rate limiting";

        return new CategoryRecommendation(
                TechGuidanceCategory.SECURITY,
                choice,
                "Covers authentication/role protection without hand-rolling cryptography or session internals within "
                        + prefs.developmentTimeline().durationDays() + " days.",
                List.of(
                        new TechnologyAlternative("Framework-native Session Auth (Spring Security / Passport)", "Use when full self-hosted control of user records is required."),
                        new TechnologyAlternative("Auth0 / AWS Cognito", "Enterprise SSO alternative when SAML/OIDC federation is added.")
                ),
                List.of("Hand-rolled password hashing/JWT crypto", "Complex OPA/service-mesh policy engines for MVP"),
                confirmedRefs
        );
    }

    private static CategoryRecommendation recommendTesting(
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> langs,
            List<String> confirmedRefs
    ) {
        boolean hasJava = langs.contains("java");
        String backendTestTool = hasJava ? "JUnit 5 + MockMvc" : "Pytest / Vitest API tests";
        String choice = constrained
                ? "Vitest (Frontend unit/component) + " + backendTestTool + " (API & domain checks)"
                : "Vitest + " + backendTestTool + " + Playwright critical-path E2E tests";

        return new CategoryRecommendation(
                TechGuidanceCategory.TESTING,
                choice,
                "Focuses test effort on validation rules and critical user flows without slow brittle test infrastructure on a "
                        + prefs.developmentTimeline().durationDays() + "-day timeline.",
                List.of(
                        new TechnologyAlternative("Playwright E2E", "Add smoke tests around signup, checkout, or key brief submission flows."),
                        new TechnologyAlternative("Postman / Newman contract checks", "Fast automated HTTP regression suite if UI changes frequently.")
                ),
                constrained
                        ? List.of("Distributed Selenium grid", "Heavy load/chaos test harnesses before launch")
                        : List.of("Speculative 100% mutation testing gates blocking iteration"),
                confirmedRefs
        );
    }

    private static CategoryRecommendation recommendDeployment(
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> confirmedRefs
    ) {
        String choice = constrained || prefs.budgetTier() == BudgetTier.LOW
                ? "Single Dockerized backend + static CDN frontend on managed PaaS (Render / Railway / Fly.io + Vercel)"
                : "Managed container hosting (Render / Cloud Run / ECS Fargate) + CI/CD GitHub Actions + Vercel/Cloudflare";

        return new CategoryRecommendation(
                TechGuidanceCategory.DEPLOYMENT,
                choice,
                "Delivers automatic HTTPS, environment-variable secret injection, and push-to-deploy within "
                        + prefs.budgetTier() + " budget without dedicated DevOps maintenance.",
                List.of(
                        new TechnologyAlternative("Docker Compose on single VPS (DigitalOcean / Hetzner)", "Predictable flat monthly pricing if managed PaaS limits are hit."),
                        new TechnologyAlternative("Cloudflare Pages + Workers", "Edge deployment option for lightweight JS/TS stacks.")
                ),
                List.of("Kubernetes (EKS/GKE/AKS)", "Multi-region Terraform mesh", "Self-managed Jenkins infrastructure"),
                confirmedRefs
        );
    }

    private static String buildArchitectureOverview(
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            boolean constrained
    ) {
        String archShape = constrained ? "stateless or single-service modular monolith" : "clean modular monolith with clear API boundaries";
        String budgetPart = prefs.maxBudgetUsd() != null
                ? prefs.budgetTier() + " budget (cap $" + prefs.maxBudgetUsd().stripTrailingZeros().toPlainString() + ")"
                : prefs.budgetTier() + " budget";
        return "Advisory architecture tailored for an " + prefs.experienceLevel().name().toLowerCase(Locale.ROOT)
                + " developer targeting a " + prefs.projectComplexity().name().toLowerCase(Locale.ROOT)
                + " build within " + prefs.developmentTimeline().durationDays() + " days (" + budgetPart
                + "): use a " + archShape + " favoring " + String.join(", ", prefs.preferredLanguages())
                + " and avoiding speculative infrastructure. Original request context: "
                + brief.draftBrief().title() + ".";
    }

    private static List<String> normalizeLanguages(List<String> langs) {
        return safeList(langs).stream()
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .toList();
    }

    private static String collectBriefText(BriefAnalysisResponse brief) {
        StringBuilder sb = new StringBuilder();
        if (brief.originalRequest() != null) {
            sb.append(brief.originalRequest()).append(' ');
        }
        if (brief.draftBrief() != null) {
            sb.append(brief.draftBrief().overview()).append(' ');
            sb.append(String.join(" ", safeList(brief.draftBrief().constraints()))).append(' ');
        }
        for (Requirement r : safeList(brief.confirmedRequirements())) {
            sb.append(r.description()).append(' ');
        }
        return sb.toString();
    }
                                                                                          
    private static String safeReason(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
