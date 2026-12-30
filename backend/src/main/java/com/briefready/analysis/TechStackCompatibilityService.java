package com.briefready.analysis;

import com.briefready.ai.DeterministicTechGuidanceSupport;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.CompatibilitySeverity;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechCompatibilityIssue;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
import com.briefready.api.brief.dto.TechnologyAlternative;
import com.briefready.api.brief.dto.UserApprovedTechDecision;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validates developer stack selections (recommended, alternative, or custom) for technical
 * compatibility, scope/outOfScope alignment, and constraint fit while keeping AI advisory
 * recommendations strictly separated from user-approved technical decisions.
 */
@Service
public class TechStackCompatibilityService {

    public static final String BOUNDARY_NOTICE =
            "AI advisory recommendations, user-approved technical decisions, and client-confirmed project requirements remain strictly separated.";

    private static final Pattern JAVA_BACKEND_PATTERN = Pattern.compile("\\b(?:java|spring\\s+boot|micronaut|quarkus)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PYTHON_BACKEND_PATTERN = Pattern.compile("\\b(?:python|fastapi|django|flask)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern NODE_BACKEND_PATTERN = Pattern.compile("\\b(?:node\\.js|node|express|fastify|nestjs|next\\.js)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern GO_BACKEND_PATTERN = Pattern.compile("\\b(?:go|golang|chi|gin|fiber)\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern SQLITE_PATTERN = Pattern.compile("\\bsqlite\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATELESS_DB_PATTERN = Pattern.compile("\\b(?:stateless|no\\s+database)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EDGE_WORKERS_PATTERN = Pattern.compile("\\b(?:cloudflare\\s+workers|deno\\s+deploy|edge\\s+workers)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DISTRIBUTED_HOST_PATTERN = Pattern.compile("\\b(?:kubernetes|k8s|eks|gke|aks|multi[-\\s]instance|multi[-\\s]region|auto[-\\s]scal(?:e|ing)|serverless)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATIC_ONLY_DEPLOY_PATTERN = Pattern.compile("\\b(?:static\\s+only|github\\s+pages|s3\\s+static)\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern JUNIT_PATTERN = Pattern.compile("\\b(?:junit|mockmvc)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PYTEST_PATTERN = Pattern.compile("\\bpytest\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern PYTHON_HTML_FRONTEND_PATTERN = Pattern.compile("\\b(?:jinja2|htmx)\\b", Pattern.CASE_INSENSITIVE);

    public TechStackValidationResponse validate(TechStackSelectionRequest request) {
        if (request == null || request.briefAnalysis() == null || request.developerPreferences() == null
                || request.aiGuidance() == null || request.selections() == null) {
            throw new IllegalArgumentException("TechStackSelectionRequest and its required sections must not be null");
        }

        BriefAnalysisResponse brief = request.briefAnalysis();
        TimelineConsistencySupport.TimelineResolution timelineResolution =
                TimelineConsistencySupport.resolve(brief, request.developerPreferences());
        DeveloperPreferences prefs = timelineResolution.effectivePreferences();
        TechGuidanceResponse aiGuidance = request.aiGuidance();

        Map<TechGuidanceCategory, CategoryRecommendation> aiByCategory = indexAiGuidance(aiGuidance.recommendations());
        Map<TechGuidanceCategory, SelectedCategoryTech> selectedByCategory = new EnumMap<>(TechGuidanceCategory.class);
        List<TechCompatibilityIssue> issues = new ArrayList<>();

        for (SelectedCategoryTech sel : request.selections()) {
            if (sel == null || sel.category() == null) {
                continue;
            }
            if (selectedByCategory.containsKey(sel.category())) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "DUPLICATE_CATEGORY_SELECTION",
                        List.of(sel.category()),
                        "Multiple technologies were submitted for " + sel.category() + "; choose one primary stack per layer.",
                        "Keep only one selection for " + sel.category() + "."
                ));
                continue;
            }
            selectedByCategory.put(sel.category(), sel);
            validateSourceAlignment(sel, aiByCategory.get(sel.category()), issues);
            validateOutOfScopeSelection(sel, brief, issues);
            validateConstraintFit(sel, prefs, issues);
        }

        validateCrossLayerCompatibility(selectedByCategory, request.selectedPaymentGateway(), brief, issues);

        if (timelineResolution.conflictingUserSelection()) {
            issues.add(new TechCompatibilityIssue(
                    CompatibilitySeverity.WARNING,
                    TimelineConsistencySupport.TIMELINE_CONFLICT_ISSUE_CODE,
                    List.of(TechGuidanceCategory.DEPLOYMENT),
                    timelineResolution.conflictMessage(),
                    timelineResolution.approvalRequirementNote()
            ));
        }

        List<TechGuidanceCategory> missingCategories = new ArrayList<>();
        for (TechGuidanceCategory cat : TechGuidanceCategory.values()) {
            if (!selectedByCategory.containsKey(cat)) {
                missingCategories.add(cat);
            }
        }

        boolean compatible = issues.stream().noneMatch(i -> i.severity() == CompatibilitySeverity.ERROR);

        List<UserApprovedTechDecision> approvedDecisions = new ArrayList<>();
        List<UserApprovedTechDecision> unapprovedProposals = new ArrayList<>();

        for (TechGuidanceCategory cat : TechGuidanceCategory.values()) {
            SelectedCategoryTech sel = selectedByCategory.get(cat);
            if (sel == null) {
                continue;
            }
            if (sel.userApproved()) {
                approvedDecisions.add(new UserApprovedTechDecision(
                        sel.category(),
                        sel.selectionSource(),
                        sel.technologyName().trim(),
                        "User-Approved Technical Decision (" + sel.selectionSource() + ")",
                        true
                ));
            } else {
                unapprovedProposals.add(new UserApprovedTechDecision(
                        sel.category(),
                        sel.selectionSource(),
                        sel.technologyName().trim(),
                        "Unapproved Technical Draft (" + sel.selectionSource() + " — awaiting developer confirmation)",
                        false
                ));
            }
        }

        return new TechStackValidationResponse(
                compatible,
                missingCategories.isEmpty(),
                List.copyOf(issues),
                safeList(aiGuidance.recommendations()),
                List.copyOf(approvedDecisions),
                List.copyOf(unapprovedProposals),
                List.copyOf(missingCategories),
                BOUNDARY_NOTICE
        );
    }

    private void validateSourceAlignment(
            SelectedCategoryTech sel,
            CategoryRecommendation aiRec,
            List<TechCompatibilityIssue> issues
    ) {
        if (aiRec == null || sel.selectionSource() == TechSelectionSource.CUSTOM
                || sel.selectionSource() == TechSelectionSource.NOT_REQUIRED) {
            return;
        }
        String normSel = normalizeForMatch(sel.technologyName());
        if (sel.selectionSource() == TechSelectionSource.RECOMMENDED) {
            String normRec = normalizeForMatch(aiRec.recommendedChoice());
            if (!normRec.contains(normSel) && !normSel.contains(normRec)) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.WARNING,
                        "SOURCE_MISMATCH_RECOMMENDED",
                        List.of(sel.category()),
                        "\"" + sel.technologyName() + "\" was marked as RECOMMENDED, but AI guidance recommended \""
                                + aiRec.recommendedChoice() + "\".",
                        "Mark custom or alternative selections as CUSTOM or ALTERNATIVE so provenance stays accurate."
                ));
            }
        } else if (sel.selectionSource() == TechSelectionSource.ALTERNATIVE) {
            boolean matchesAlt = safeList(aiRec.alternatives()).stream()
                    .map(TechnologyAlternative::name)
                    .anyMatch(alt -> {
                        String normAlt = normalizeForMatch(alt);
                        return normAlt.contains(normSel) || normSel.contains(normAlt);
                    });
            if (!matchesAlt) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.WARNING,
                        "SOURCE_MISMATCH_ALTERNATIVE",
                        List.of(sel.category()),
                        "\"" + sel.technologyName() + "\" was marked as ALTERNATIVE, which is not in the listed alternatives for "
                                + sel.category() + ".",
                        "Select one of the listed alternatives or mark this entry as CUSTOM."
                ));
            }
        }
    }

    private void validateOutOfScopeSelection(
            SelectedCategoryTech sel,
            BriefAnalysisResponse brief,
            List<TechCompatibilityIssue> issues
    ) {
        if (sel.selectionSource() == TechSelectionSource.NOT_REQUIRED) {
            return;
        }
        if (brief.draftBrief() == null || brief.draftBrief().outOfScope() == null) {
            return;
        }
        String lowerTech = sel.technologyName().toLowerCase(Locale.ROOT);
        for (String excluded : brief.draftBrief().outOfScope()) {
            if (excluded == null || excluded.isBlank()) {
                continue;
            }
            String lowerExcl = excluded.toLowerCase(Locale.ROOT);
            if ((lowerExcl.contains("mobile") || lowerExcl.contains("ios") || lowerExcl.contains("android"))
                    && (lowerTech.contains("react native") || lowerTech.contains("flutter")
                    || lowerTech.contains("swift") || lowerTech.contains("kotlin"))) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "OUT_OF_SCOPE_TECH_CONFLICT",
                        List.of(sel.category()),
                        "\"" + sel.technologyName() + "\" targets mobile apps, which conflicts with the client's out-of-scope exclusion (\""
                                + excluded + "\").",
                        "Choose a web-only frontend option such as React + TypeScript + Vite."
                ));
            }
            if ((lowerExcl.contains("no database") || lowerExcl.contains("stateless"))
                    && sel.category() == TechGuidanceCategory.DATABASE
                    && !STATELESS_DB_PATTERN.matcher(lowerTech).find()) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.WARNING,
                        "DATABASE_EXCEEDS_STATELESS_SCOPE",
                        List.of(TechGuidanceCategory.DATABASE),
                        "\"" + sel.technologyName() + "\" introduces database infrastructure even though the project specifies stateless / no database.",
                        "Confirm whether persistence is truly needed or keep Stateless In-Memory Processing for MVP."
                ));
            }
        }
    }

    private void validateConstraintFit(
            SelectedCategoryTech sel,
            DeveloperPreferences prefs,
            List<TechCompatibilityIssue> issues
    ) {
        if (sel.selectionSource() == TechSelectionSource.NOT_REQUIRED) {
            return;
        }
        if (DeterministicTechGuidanceSupport.isConstrainedContext(prefs)
                && DeterministicTechGuidanceSupport.containsUnnecessaryHeavyTech(sel.technologyName())) {
            issues.add(new TechCompatibilityIssue(
                    CompatibilitySeverity.WARNING,
                    "OVER_ENGINEERED_FOR_CONSTRAINTS",
                    List.of(sel.category()),
                    "\"" + sel.technologyName() + "\" adds high infrastructure complexity for a "
                            + prefs.experienceLevel() + " / " + prefs.budgetTier() + " budget / "
                            + prefs.developmentTimeline().durationDays() + "-day timeline.",
                    "Prefer a single modular monolith and managed PaaS deployment to avoid schedule overrun."
            ));
        }
    }

    private void validateCrossLayerCompatibility(
            Map<TechGuidanceCategory, SelectedCategoryTech> selected,
            String selectedPaymentGateway,
            BriefAnalysisResponse brief,
            List<TechCompatibilityIssue> issues
    ) {
        SelectedCategoryTech frontend = activeLayer(selected.get(TechGuidanceCategory.FRONTEND));
        SelectedCategoryTech backend = activeLayer(selected.get(TechGuidanceCategory.BACKEND));
        SelectedCategoryTech database = activeLayer(selected.get(TechGuidanceCategory.DATABASE));
        SelectedCategoryTech testing = activeLayer(selected.get(TechGuidanceCategory.TESTING));
        SelectedCategoryTech deployment = activeLayer(selected.get(TechGuidanceCategory.DEPLOYMENT));

        if (backend != null && deployment != null) {
            String backendName = backend.technologyName();
            String deployName = deployment.technologyName();

            if (EDGE_WORKERS_PATTERN.matcher(deployName).find()
                    && (JAVA_BACKEND_PATTERN.matcher(backendName).find()
                    || PYTHON_BACKEND_PATTERN.matcher(backendName).find()
                    || GO_BACKEND_PATTERN.matcher(backendName).find())) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "WORKERS_RUNTIME_INCOMPATIBLE",
                        List.of(TechGuidanceCategory.BACKEND, TechGuidanceCategory.DEPLOYMENT),
                        "Deployment option \"" + deployName + "\" runs lightweight JS/TS edge isolates and cannot host \""
                                + backendName + "\".",
                        "Use Docker on Managed PaaS (Render / Railway / Cloud Run) for Java, Python, or Go backends, or switch backend to TypeScript/Node.js."
                ));
            }

            if (STATIC_ONLY_DEPLOY_PATTERN.matcher(deployName).find()
                    && !STATELESS_DB_PATTERN.matcher(backendName).find()) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "STATIC_HOST_CANNOT_RUN_BACKEND",
                        List.of(TechGuidanceCategory.BACKEND, TechGuidanceCategory.DEPLOYMENT),
                        "\"" + deployName + "\" only serves static files and cannot execute server code for \"" + backendName + "\".",
                        "Pair static hosting with a managed backend runtime (Render / Railway / Cloud Run)."
                ));
            }
        }

        if (database != null && deployment != null) {
            String dbName = database.technologyName();
            String deployName = deployment.technologyName();

            if (SQLITE_PATTERN.matcher(dbName).find() && DISTRIBUTED_HOST_PATTERN.matcher(deployName).find()) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "SQLITE_DISTRIBUTED_HOST_CONFLICT",
                        List.of(TechGuidanceCategory.DATABASE, TechGuidanceCategory.DEPLOYMENT),
                        "SQLite stores data in a single local file and is incompatible with distributed or multi-instance \""
                                + deployName + "\" deployments where instances do not share disk state.",
                        "Switch DATABASE to Managed PostgreSQL, or deploy on a single persistent container/VPS."
                ));
            }
        }

        if (backend != null && testing != null) {
            String backendName = backend.technologyName();
            String testingName = testing.technologyName();

            boolean javaBackend = JAVA_BACKEND_PATTERN.matcher(backendName).find();
            boolean pythonBackend = PYTHON_BACKEND_PATTERN.matcher(backendName).find();
            boolean nodeBackend = NODE_BACKEND_PATTERN.matcher(backendName).find();

            if (javaBackend && PYTEST_PATTERN.matcher(testingName).find() && !JUNIT_PATTERN.matcher(testingName).find()) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "BACKEND_TESTING_LANGUAGE_MISMATCH",
                        List.of(TechGuidanceCategory.BACKEND, TechGuidanceCategory.TESTING),
                        "Selected testing tool \"" + testingName + "\" targets Python, which does not match \"" + backendName + "\".",
                        "Select JUnit 5 + MockMvc for Java/Spring Boot backend tests."
                ));
            } else if ((pythonBackend || nodeBackend) && JUNIT_PATTERN.matcher(testingName).find()
                    && !javaBackend) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "BACKEND_TESTING_LANGUAGE_MISMATCH",
                        List.of(TechGuidanceCategory.BACKEND, TechGuidanceCategory.TESTING),
                        "Selected testing tool \"" + testingName + "\" is a Java/JVM test runner and cannot run against \"" + backendName + "\".",
                        pythonBackend
                                ? "Use Pytest for Python FastAPI/Django testing."
                                : "Use Vitest or Jest for Node.js/TypeScript backend testing."
                ));
            }
        }

        if (frontend != null && backend != null
                && PYTHON_HTML_FRONTEND_PATTERN.matcher(frontend.technologyName()).find()
                && !PYTHON_BACKEND_PATTERN.matcher(backend.technologyName()).find()) {
            issues.add(new TechCompatibilityIssue(
                    CompatibilitySeverity.ERROR,
                    "TEMPLATE_ENGINE_BACKEND_MISMATCH",
                    List.of(TechGuidanceCategory.FRONTEND, TechGuidanceCategory.BACKEND),
                    "Server template frontend \"" + frontend.technologyName() + "\" requires a Python backend (FastAPI/Django), but backend is \""
                            + backend.technologyName() + "\".",
                    "Switch frontend to React + TypeScript + Vite or switch backend to Python + FastAPI."
            ));
        }

        if (selectedPaymentGateway != null && !selectedPaymentGateway.isBlank()
                && brief.draftBrief() != null && brief.draftBrief().outOfScope() != null) {
            boolean paymentsExcluded = brief.draftBrief().outOfScope().stream()
                    .anyMatch(s -> s.toLowerCase(Locale.ROOT).contains("payment")
                            || s.toLowerCase(Locale.ROOT).contains("e-commerce"));
            if (paymentsExcluded) {
                issues.add(new TechCompatibilityIssue(
                        CompatibilitySeverity.ERROR,
                        "OUT_OF_SCOPE_PAYMENT_CONFLICT",
                        List.of(TechGuidanceCategory.BACKEND, TechGuidanceCategory.SECURITY),
                        "Selected payment gateway \"" + selectedPaymentGateway + "\" conflicts with the client's out-of-scope payment exclusion.",
                        "Remove the payment gateway selection unless the client approves adding payments to scope."
                ));
            }
        }
    }

    private Map<TechGuidanceCategory, CategoryRecommendation> indexAiGuidance(List<CategoryRecommendation> recs) {
        Map<TechGuidanceCategory, CategoryRecommendation> map = new EnumMap<>(TechGuidanceCategory.class);
        for (CategoryRecommendation rec : safeList(recs)) {
            if (rec != null && rec.category() != null) {
                map.putIfAbsent(rec.category(), rec);
            }
        }
        return map;
    }

    private static SelectedCategoryTech activeLayer(SelectedCategoryTech selection) {
        if (selection == null || selection.selectionSource() == TechSelectionSource.NOT_REQUIRED) {
            return null;
        }
        return selection;
    }

    private static String normalizeForMatch(String text) {
        if (text == null) {
            return "";
        }
        String withoutParens = text.replaceAll("\\([^)]*\\)", " ");
        return withoutParens.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
