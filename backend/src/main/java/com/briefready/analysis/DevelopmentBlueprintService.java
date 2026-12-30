package com.briefready.analysis;

import com.briefready.api.brief.dto.BlueprintArchitecture;
import com.briefready.api.brief.dto.BlueprintDataRequirements;
import com.briefready.api.brief.dto.BlueprintModule;
import com.briefready.api.brief.dto.BlueprintSecuritySpec;
import com.briefready.api.brief.dto.BlueprintTestPlanItem;
import com.briefready.api.brief.dto.BlueprintTestingSpec;
import com.briefready.api.brief.dto.BlueprintWorkflow;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import com.briefready.api.brief.dto.UserApprovedTechDecision;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deterministically builds a structured {@link DevelopmentBlueprintResponse} strictly from
 * confirmed/refined requirements, confirmed deliverables, and selected technologies.
 * Preserves every unresolved decision, conflict, and unapproved technology selection explicitly
 * without inventing or approving missing features.
 */
@Service
public class DevelopmentBlueprintService {

    public static final String PROVENANCE_BOUNDARY_NOTE =
            "Blueprint derived strictly from verified/refined requirements and developer stack selections. Unresolved, conflicting, and unapproved items are preserved explicitly and MUST NOT be invented or assumed.";

    private static final Pattern STATELESS_PATTERN = Pattern.compile(
            "\\b(?:stateless|in-memory|no\\s+database)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AUTH_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:login|auth|authentication|role[-\\s]based|sso|rbac|account|portal)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PAYMENT_SIGNAL_PATTERN = Pattern.compile(
            "\\b(?:payment|checkout|stripe|razorpay|cashfree|paypal|paddle|billing|e-commerce|subscription)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public DevelopmentBlueprintResponse generate(DevelopmentBlueprintRequest request) {
        if (request == null || request.briefAnalysis() == null
                || request.developerPreferences() == null || request.selectedTechnologies() == null) {
            throw new IllegalArgumentException("DevelopmentBlueprintRequest fields must not be null");
        }

        BriefAnalysisResponse brief = request.briefAnalysis();
        TimelineConsistencySupport.TimelineResolution timelineResolution =
                TimelineConsistencySupport.resolve(brief, request.developerPreferences());
        DeveloperPreferences prefs = timelineResolution.effectivePreferences();
        DraftBrief draftBrief = brief.draftBrief();

        List<Requirement> dedupedPositiveConfirmed = deduplicateRequirements(positiveConfirmedRequirements(brief));
        List<Deliverable> dedupedDeliverables = SemanticDeduplicationSupport.deduplicateDeliverables(
                brief.originalRequest(),
                safeList(brief.deliverables())
        );

        Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory = indexSelectedTech(request.selectedTechnologies());
        List<UnresolvedBlueprintDecision> unresolvedDecisions = collectUnresolvedDecisions(
                brief,
                dedupedDeliverables,
                techByCategory,
                timelineResolution
        );

        BlueprintArchitecture architecture = buildArchitecture(brief, prefs, techByCategory, request.selectedPaymentGateway());
        List<BlueprintModule> modules = buildModules(dedupedPositiveConfirmed, dedupedDeliverables, draftBrief, unresolvedDecisions);
        List<BlueprintWorkflow> workflows = buildWorkflows(brief, draftBrief, modules, unresolvedDecisions, request.selectedPaymentGateway());
        BlueprintDataRequirements dataRequirements = buildDataRequirements(
                brief,
                modules,
                techByCategory,
                unresolvedDecisions,
                timelineResolution
        );
        BlueprintSecuritySpec security = buildSecuritySpec(brief, techByCategory, unresolvedDecisions, request.selectedPaymentGateway());
        BlueprintTestingSpec testing = buildTestingSpec(brief, draftBrief, modules, workflows, techByCategory, unresolvedDecisions);

        String title = (draftBrief != null && hasText(draftBrief.title()))
                ? draftBrief.title().trim()
                : "Project Development Blueprint";

        int confirmedCount = dedupedPositiveConfirmed.size();
        long confirmedDeliverablesCount = dedupedDeliverables.stream().filter(Deliverable::confirmed).count();
        String summary = "Structured engineering blueprint grounded in " + confirmedCount
                + " confirmed requirement(s) and " + confirmedDeliverablesCount
                + " confirmed deliverable(s) targeting " + prefs.developmentTimeline().durationDays()
                + " days (" + prefs.projectComplexity() + " complexity). Preserves "
                + unresolvedDecisions.size() + " unresolved item(s) without assuming defaults.";

        return new DevelopmentBlueprintResponse(
                title,
                summary,
                architecture,
                modules,
                workflows,
                dataRequirements,
                security,
                testing,
                unresolvedDecisions,
                PROVENANCE_BOUNDARY_NOTE
        );
    }

    private BlueprintArchitecture buildArchitecture(
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory,
            String selectedPaymentGateway
    ) {
        Map<TechGuidanceCategory, String> layerTechnologies = new LinkedHashMap<>();
        List<UserApprovedTechDecision> approved = new ArrayList<>();
        List<UserApprovedTechDecision> unapproved = new ArrayList<>();

        for (TechGuidanceCategory category : TechGuidanceCategory.values()) {
            SelectedCategoryTech sel = techByCategory.get(category);
            if (sel == null) {
                layerTechnologies.put(category, "Unselected — to be confirmed");
                continue;
            }
            String techLabel = sel.technologyName().trim();
            layerTechnologies.put(
                    category,
                    sel.userApproved() ? techLabel : techLabel + " (Unapproved selection — pending confirmation)"
            );
            UserApprovedTechDecision decision = new UserApprovedTechDecision(
                    sel.category(),
                    sel.selectionSource(),
                    techLabel,
                    sel.userApproved()
                            ? "User-Approved Technical Decision (" + sel.selectionSource() + ")"
                            : "Unapproved Technical Selection (" + sel.selectionSource() + " — pending approval)",
                    sel.userApproved()
            );
            if (sel.userApproved()) {
                approved.add(decision);
            } else {
                unapproved.add(decision);
            }
        }

        String dbSelection = layerTechnologies.getOrDefault(TechGuidanceCategory.DATABASE, "");
        SelectedCategoryTech dbChoice = techByCategory.get(TechGuidanceCategory.DATABASE);
        boolean dbNotRequired = dbChoice != null && dbChoice.selectionSource() == TechSelectionSource.NOT_REQUIRED;
        boolean stateless = dbNotRequired || STATELESS_PATTERN.matcher(dbSelection).find();
        String style = stateless
                ? "Stateless Modular Monolith"
                : "Modular Monolith with Single-Primary Persistence";

        String paymentNote = hasText(selectedPaymentGateway)
                ? " Payment adapter isolated behind a server-verified gateway boundary (" + selectedPaymentGateway.trim() + ")."
                : "";

        String rationale = "Structured for " + prefs.experienceLevel() + " delivery within "
                + prefs.developmentTimeline().durationDays() + " days on a "
                + prefs.budgetTier() + " budget (" + prefs.projectComplexity() + " complexity), separating UI, domain/API, and integration adapters cleanly."
                + paymentNote;

        List<String> outOfScopeGuardrails = (brief.draftBrief() != null && brief.draftBrief().outOfScope() != null)
                ? safeList(brief.draftBrief().outOfScope()).stream()
                        .filter(this::hasText)
                        .map(String::trim)
                        .toList()
                : List.of();

        return new BlueprintArchitecture(
                style,
                rationale,
                layerTechnologies,
                List.copyOf(approved),
                List.copyOf(unapproved),
                outOfScopeGuardrails
        );
    }

    private List<BlueprintModule> buildModules(
            List<Requirement> positiveConfirmed,
            List<Deliverable> deliverables,
            DraftBrief draftBrief,
            List<UnresolvedBlueprintDecision> unresolvedDecisions
    ) {
        List<BlueprintModule> modules = new ArrayList<>();
        Set<String> seenNames = new LinkedHashSet<>();

        List<String> outOfScope = draftBrief != null ? safeList(draftBrief.outOfScope()) : List.of();

        // 1. Confirmed Deliverables become concrete delivery modules (excluding non-software client responsibilities)
        for (Deliverable del : safeList(deliverables)) {
            if (del == null || !del.confirmed() || !hasText(del.description())
                    || BriefScopeQualitySupport.isClientResponsibility(null, del.description())
                    || conflictsWithOutOfScope(del.description(), outOfScope)) {
                continue;
            }
            String moduleName = toModuleTitle(del.description());
            String moduleKey = SemanticDeduplicationSupport.semanticKey(moduleName);
            String dedupeKey = moduleKey.isEmpty() ? EvidenceMatcher.normalizeText(moduleName) : moduleKey;
            if (!seenNames.add(dedupeKey)) {
                continue;
            }
            String modId = "MOD-" + (modules.size() + 1);
            List<String> sourceIds = collectMatchingSourceIds(del.id(), del.description(), positiveConfirmed);
            List<String> openDeps = findMatchingOpenDecisions(moduleName, del.description(), unresolvedDecisions);
            modules.add(new BlueprintModule(
                    modId,
                    moduleName,
                    "Implements confirmed deliverable: " + del.description().trim(),
                    sourceIds,
                    openDeps
            ));
        }

        // 2. Confirmed functional requirements not yet represented by deliverable modules
        for (Requirement req : positiveConfirmed) {
            String category = ExtractionCategory.normalize(req.category());
            if ((!ExtractionCategory.FEATURES.label().equals(category)
                    && !ExtractionCategory.PROJECT_TYPE.label().equals(category)
                    && !ExtractionCategory.DELIVERABLES.label().equals(category)
                    && !ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category))
                    || BriefScopeQualitySupport.isClientResponsibility(category, req.description())) {
                continue;
            }
            for (String actionablePart : BriefScopeQualitySupport.splitCompoundFeatureDescriptions(req.description())) {
                if (EvidenceMatcher.hasNegativePolarity(actionablePart)
                        || BriefScopeQualitySupport.isClientResponsibility(category, actionablePart)
                        || conflictsWithOutOfScope(actionablePart, outOfScope)) {
                    continue;
                }
                String moduleName = toModuleTitle(actionablePart);
                String moduleKey = SemanticDeduplicationSupport.semanticKey(moduleName);
                String normName = moduleKey.isEmpty() ? EvidenceMatcher.normalizeText(moduleName) : moduleKey;
                boolean covered = seenNames.stream().anyMatch(existing ->
                        existing.equals(normName) || existing.contains(normName) || normName.contains(existing));
                if (covered || !seenNames.add(normName)) {
                    continue;
                }
                String modId = "MOD-" + (modules.size() + 1);
                List<String> openDeps = findMatchingOpenDecisions(moduleName, actionablePart, unresolvedDecisions);
                modules.add(new BlueprintModule(
                        modId,
                        moduleName,
                        "Implements confirmed " + category + " requirement: " + actionablePart.trim(),
                        List.of(req.id()),
                        openDeps
                ));
            }
        }

        if (modules.isEmpty()) {
            modules.add(new BlueprintModule(
                    "MOD-1",
                    "Core Application Shell",
                    "Baseline application skeleton strictly bounded to confirmed scope once open decisions are resolved.",
                    positiveConfirmed.stream().map(Requirement::id).toList(),
                    unresolvedDecisions.stream().map(u -> u.sourceId() + ": " + u.description()).limit(4).toList()
            ));
        }

        return List.copyOf(modules);
    }

    private List<Requirement> deduplicateRequirements(List<Requirement> requirements) {
        List<Requirement> deduped = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (Requirement req : safeList(requirements)) {
            if (req == null || !hasText(req.description())) {
                continue;
            }
            String key = SemanticDeduplicationSupport.semanticKey(req.description());
            String fullKey = key.isEmpty() ? EvidenceMatcher.normalizeText(req.description()) : key;
            if (seenKeys.add(fullKey)) {
                deduped.add(req);
            }
        }
        return deduped;
    }

    private List<BlueprintWorkflow> buildWorkflows(
            BriefAnalysisResponse brief,
            DraftBrief draftBrief,
            List<BlueprintModule> modules,
            List<UnresolvedBlueprintDecision> unresolvedDecisions,
            String selectedPaymentGateway
    ) {
        List<BlueprintWorkflow> workflows = new ArrayList<>();
        List<String> confirmedText = new ArrayList<>();
        for (BlueprintModule m : modules) {
            confirmedText.add(m.name() + " " + m.responsibility());
        }
        if (draftBrief != null) {
            confirmedText.addAll(safeList(draftBrief.inScope()));
        }
        String joinedConfirmed = String.join(" ", confirmedText).toLowerCase(Locale.ROOT);

        List<String> timelineGates = findDecisionsMatching(unresolvedDecisions, "Dates & Deadlines", "timeline", "start date", "deadline");
        List<String> designGates = findDecisionsMatching(unresolvedDecisions, "Design Details", "modern", "visual", "design", "style");
        List<String> performanceGates = findDecisionsMatching(unresolvedDecisions, "Performance", "performance", "speed", "scalable", "latency");
        List<String> roleGates = findDecisionsMatching(unresolvedDecisions, "Responsibilities", "role", "roles", "permission", "hosting");
        List<String> paymentGates = findDecisionsMatching(unresolvedDecisions, "payment", "checkout", "billing", "fulfillment");

        // Primary core user workflow anchored to first confirmed module
        BlueprintModule primaryModule = modules.get(0);
        List<String> primaryOpenGates = new ArrayList<>();
        primaryOpenGates.addAll(designGates);
        primaryOpenGates.addAll(performanceGates);
        primaryOpenGates.addAll(timelineGates);
        workflows.add(new BlueprintWorkflow(
                "WF-1",
                primaryModule.name() + " Primary User Journey",
                "User accesses the confirmed " + primaryModule.name() + " interface",
                List.of(
                        "Render validated UI entry views using confirmed capabilities for " + primaryModule.name() + ".",
                        "Submit validated request payload to backend boundary enforcing schema rules.",
                        "Execute confirmed core business logic without assuming out-of-scope or skipped behaviors.",
                        "Return structured state/response cleanly to the client interface."
                ),
                modules.stream().map(BlueprintModule::id).limit(3).toList(),
                primaryOpenGates.stream().distinct().toList()
        ));

        if (AUTH_SIGNAL_PATTERN.matcher(joinedConfirmed).find()) {
            List<String> authModIds = modules.stream()
                    .filter(m -> AUTH_SIGNAL_PATTERN.matcher(m.name() + " " + m.responsibility()).find())
                    .map(BlueprintModule::id)
                    .toList();
            workflows.add(new BlueprintWorkflow(
                    "WF-" + (workflows.size() + 1),
                    "Authentication & Access Verification Flow",
                    "User signs in or accesses role-protected capability",
                    List.of(
                            "Accept credentials or SSO token via selected security mechanism.",
                            "Verify identity and enforce confirmed access boundaries server-side.",
                            "Block access to unconfirmed permissions until missing role definitions are resolved."
                    ),
                    authModIds.isEmpty() ? List.of(primaryModule.id()) : authModIds,
                    roleGates
            ));
        }

        boolean paymentsConfirmed = PAYMENT_SIGNAL_PATTERN.matcher(joinedConfirmed).find()
                && (draftBrief == null || safeList(draftBrief.outOfScope()).stream()
                        .noneMatch(s -> s.toLowerCase(Locale.ROOT).contains("payment")));
        if (paymentsConfirmed) {
            String gatewayNote = hasText(selectedPaymentGateway) ? selectedPaymentGateway.trim() : "configured payment gateway";
            List<String> payModIds = modules.stream()
                    .filter(m -> PAYMENT_SIGNAL_PATTERN.matcher(m.name() + " " + m.responsibility()).find())
                    .map(BlueprintModule::id)
                    .toList();
            workflows.add(new BlueprintWorkflow(
                    "WF-" + (workflows.size() + 1),
                    "Verified Checkout & Payment Reconciliation Flow",
                    "User initiates checkout for a confirmed order",
                    List.of(
                            "Create server-side order intent before invoking " + gatewayNote + " checkout.",
                            "Redirect or present hosted checkout session cleanly without handling raw card secrets.",
                            "Verify signed payment webhook server-side before marking order state confirmed."
                    ),
                    payModIds.isEmpty() ? List.of(primaryModule.id()) : payModIds,
                    paymentGates
            ));
        }

        return List.copyOf(workflows);
    }

    private BlueprintDataRequirements buildDataRequirements(
            BriefAnalysisResponse brief,
            List<BlueprintModule> modules,
            Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory,
            List<UnresolvedBlueprintDecision> unresolvedDecisions,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        SelectedCategoryTech dbTech = techByCategory.get(TechGuidanceCategory.DATABASE);
        String storageMode = dbTech != null
                ? (dbTech.selectionSource() == TechSelectionSource.NOT_REQUIRED
                        ? "Not required for this project (omitted by developer)"
                        : dbTech.technologyName().trim())
                        + (dbTech.userApproved() ? "" : " (Pending tech approval)")
                : "Database selection unresolved — keep schema design decoupled";

        boolean stateless = dbTech != null && (dbTech.selectionSource() == TechSelectionSource.NOT_REQUIRED
                || STATELESS_PATTERN.matcher(dbTech.technologyName()).find());

        List<String> entities = new ArrayList<>();
        for (BlueprintModule module : modules) {
            entities.add(module.name() + " state / request payload (derived from confirmed " + String.join(", ", module.groundedSourceIds()) + ")");
        }

        List<String> retentionNotes = new ArrayList<>();
        if (stateless) {
            retentionNotes.add("Stateless per-request processing: no long-term database persistence required.");
        } else {
            retentionNotes.add("Store only attributes explicitly needed for confirmed deliverables; avoid speculative tables for unconfirmed features.");
        }

        String timelineText = brief.draftBrief() != null && hasText(brief.draftBrief().timeline())
                ? brief.draftBrief().timeline().trim()
                : timelineResolution.confirmedClientTimeline()
                        .map(TimelineConsistencySupport.ConfirmedClientTimeline::sourceLabel)
                        .orElse("To be confirmed");
        retentionNotes.add("Target schedule reference: " + timelineText);
        if (timelineResolution.conflictingUserSelection()) {
            retentionNotes.add("Timeline override pending approval: " + timelineResolution.conflictMessage());
        }

        List<String> unresolvedData = new ArrayList<>();
        for (UnresolvedBlueprintDecision decision : unresolvedDecisions) {
            String lower = (decision.category() + " " + decision.description()).toLowerCase(Locale.ROOT);
            if (lower.contains("content") || lower.contains("format") || lower.contains("database")
                    || lower.contains("sync") || lower.contains("integration") || lower.contains("export")
                    || lower.contains("fulfillment") || lower.contains("payment")) {
                unresolvedData.add(decision.sourceId() + ": " + decision.description() + " — " + decision.handlingInstruction());
            }
        }

        return new BlueprintDataRequirements(
                storageMode,
                List.copyOf(entities),
                List.copyOf(retentionNotes),
                List.copyOf(unresolvedData)
        );
    }

    private BlueprintSecuritySpec buildSecuritySpec(
            BriefAnalysisResponse brief,
            Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory,
            List<UnresolvedBlueprintDecision> unresolvedDecisions,
            String selectedPaymentGateway
    ) {
        SelectedCategoryTech secTech = techByCategory.get(TechGuidanceCategory.SECURITY);
        String selectedSecurity = secTech != null
                ? secTech.technologyName().trim() + (secTech.userApproved() ? "" : " (Pending tech approval)")
                : "Security stack unselected — apply baseline validation & HTTPS defaults only";

        List<String> controls = new ArrayList<>();
        controls.add("Enforce strict server-side input validation and bounded payload sizes across all endpoints.");
        controls.add("Require HTTPS/TLS transport, strict CORS allowlists, and environment-only secret injection (zero hardcoded keys).");

        String confirmedScopeText = positiveConfirmedRequirements(brief).stream()
                .map(Requirement::description)
                .reduce("", (a, b) -> a + " " + b);
        if (AUTH_SIGNAL_PATTERN.matcher(confirmedScopeText).find()) {
            controls.add("Verify authenticated session/token identity and role authorization server-side on protected routes.");
        }
        if (hasText(selectedPaymentGateway)) {
            controls.add("Verify payment gateway webhook cryptographic signatures server-side (" + selectedPaymentGateway.trim() + ").");
        }
        for (Requirement req : positiveConfirmedRequirements(brief)) {
            if (ExtractionCategory.CONSTRAINTS.label().equals(ExtractionCategory.normalize(req.category()))) {
                controls.add("Enforce confirmed constraint (" + req.id() + "): " + req.description());
            }
        }

        List<String> unresolvedSecurity = new ArrayList<>();
        for (UnresolvedBlueprintDecision decision : unresolvedDecisions) {
            String lower = (decision.category() + " " + decision.description()).toLowerCase(Locale.ROOT);
            if (lower.contains("security") || lower.contains("responsib") || lower.contains("hosting")
                    || lower.contains("role") || lower.contains("compliance") || lower.contains("constraint")) {
                unresolvedSecurity.add(decision.sourceId() + ": " + decision.description() + " — " + decision.handlingInstruction());
            }
        }

        return new BlueprintSecuritySpec(
                selectedSecurity,
                List.copyOf(controls),
                List.copyOf(unresolvedSecurity)
        );
    }

    private BlueprintTestingSpec buildTestingSpec(
            BriefAnalysisResponse brief,
            DraftBrief draftBrief,
            List<BlueprintModule> modules,
            List<BlueprintWorkflow> workflows,
            Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory,
            List<UnresolvedBlueprintDecision> unresolvedDecisions
    ) {
        SelectedCategoryTech testTech = techByCategory.get(TechGuidanceCategory.TESTING);
        String selectedTesting = testTech != null
                ? testTech.technologyName().trim() + (testTech.userApproved() ? "" : " (Pending tech approval)")
                : "Testing stack unselected — add unit and API contract tests matching chosen backend/frontend";

        List<BlueprintTestPlanItem> plans = new ArrayList<>();
        plans.add(new BlueprintTestPlanItem(
                "Domain & Validation Tests",
                "Backend & Contract Layer",
                modules.stream()
                        .map(m -> "Verify validation and boundaries for " + m.name() + " (" + String.join(", ", m.groundedSourceIds()) + ")")
                        .toList()
        ));
        plans.add(new BlueprintTestPlanItem(
                "Workflow & API Integration Tests",
                "API & UI Integration",
                workflows.stream()
                        .map(w -> "Exercise " + w.name() + " end-to-end and assert out-of-scope exclusions remain blocked")
                        .toList()
        ));
        if (!unresolvedDecisions.isEmpty()) {
            plans.add(new BlueprintTestPlanItem(
                    "Unresolved Decision & Regression Guards",
                    "Safety & Boundary Verification",
                    List.of("Assert incomplete/unapproved behaviors remain flagged or guarded rather than silently assumed across "
                            + unresolvedDecisions.size() + " open item(s).")
            ));
        }

        List<String> acceptanceChecks = new ArrayList<>();
        if (draftBrief != null && draftBrief.acceptanceCriteria() != null) {
            for (String ac : draftBrief.acceptanceCriteria()) {
                if (hasText(ac)) {
                    acceptanceChecks.add(ac.trim());
                }
            }
        }
        if (acceptanceChecks.isEmpty()) {
            acceptanceChecks.add("To be confirmed: Client acceptance criteria remain missing and require explicit sign-off.");
        }

        return new BlueprintTestingSpec(
                selectedTesting,
                List.copyOf(plans),
                List.copyOf(acceptanceChecks)
        );
    }

    private List<UnresolvedBlueprintDecision> collectUnresolvedDecisions(
            BriefAnalysisResponse brief,
            List<Deliverable> dedupedDeliverables,
            Map<TechGuidanceCategory, SelectedCategoryTech> techByCategory,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        List<UnresolvedBlueprintDecision> result = new ArrayList<>();
        Set<String> seenSourceKeys = new LinkedHashSet<>();
        Map<String, Integer> unresolvedIndexBySemanticKey = new LinkedHashMap<>();

        if (timelineResolution.conflictingUserSelection()
                && seenSourceKeys.add(TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID)) {
            result.add(new UnresolvedBlueprintDecision(
                    "OPEN-" + (result.size() + 1),
                    TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID,
                    "Timeline",
                    timelineResolution.conflictMessage(),
                    QuestionPriority.HIGH,
                    timelineResolution.approvalRequirementNote()
            ));
        }

        for (Contradiction conflict : safeList(brief.contradictions())) {
            if (conflict == null || !hasText(conflict.description())) {
                continue;
            }
            String sourceId = hasText(conflict.id()) ? conflict.id().trim() : "CON-OPEN";
            if (seenSourceKeys.add(sourceId)) {
                result.add(new UnresolvedBlueprintDecision(
                        "OPEN-" + (result.size() + 1),
                        sourceId,
                        "Conflict",
                        conflict.description().trim() + " [" + String.join(" vs. ", safeList(conflict.conflictingStatements())) + "]",
                        QuestionPriority.HIGH,
                        "Unresolved conflict — do NOT pick a winner automatically; obtain explicit client choice."
                ));
            }
        }

        for (Requirement unclear : safeList(brief.unclearRequirements())) {
            if (unclear == null || !hasText(unclear.description())) {
                continue;
            }
            String sourceId = hasText(unclear.id()) ? unclear.id().trim() : "REQ-UNC";
            if (seenSourceKeys.add(sourceId)) {
                addOrMergeUnresolvedDecision(
                        result,
                        unresolvedIndexBySemanticKey,
                        sourceId,
                        ExtractionCategory.normalize(unclear.category()),
                        unclear.description().trim(),
                        ClarificationQuestionPriority(unclear, true),
                        "Unclear requirement — keep editable/flagged; do not invent missing rules or visual/scope defaults."
                );
            }
        }

        for (Requirement missing : safeList(brief.missingDecisions())) {
            if (missing == null || !hasText(missing.description())) {
                continue;
            }
            String sourceId = hasText(missing.id()) ? missing.id().trim() : "REQ-MISS";
            if (seenSourceKeys.add(sourceId)) {
                addOrMergeUnresolvedDecision(
                        result,
                        unresolvedIndexBySemanticKey,
                        sourceId,
                        ExtractionCategory.normalize(missing.category()),
                        missing.description().trim(),
                        ClarificationQuestionPriority(missing, false),
                        "Missing client decision — leave To Be Confirmed; NEVER invent or pre-approve missing features."
                );
            }
        }

        for (Deliverable del : safeList(dedupedDeliverables)) {
            if (del != null && !del.confirmed() && hasText(del.description())) {
                String sourceId = hasText(del.id()) ? del.id().trim() : "DEL-OPEN";
                if (seenSourceKeys.add(sourceId)) {
                    addOrMergeUnresolvedDecision(
                            result,
                            unresolvedIndexBySemanticKey,
                            sourceId,
                            "Deliverables",
                            del.description().trim(),
                            QuestionPriority.HIGH,
                            "Unconfirmed deliverable — do NOT schedule for build without client confirmation."
                    );
                }
            }
        }

        for (TechGuidanceCategory cat : TechGuidanceCategory.values()) {
            SelectedCategoryTech sel = techByCategory.get(cat);
            if (sel != null && !sel.userApproved()) {
                String sourceId = "TECH-" + cat.name();
                if (seenSourceKeys.add(sourceId)) {
                    result.add(new UnresolvedBlueprintDecision(
                            "OPEN-" + (result.size() + 1),
                            sourceId,
                            "Technical Stack",
                            sel.technologyName().trim() + " (" + cat + ") selected without user approval",
                            QuestionPriority.MEDIUM,
                            "Pending developer approval — verify stack compatibility and confirm before locking architecture."
                    ));
                }
            } else if (sel == null) {
                String sourceId = "TECH-MISSING-" + cat.name();
                if (seenSourceKeys.add(sourceId)) {
                    result.add(new UnresolvedBlueprintDecision(
                            "OPEN-" + (result.size() + 1),
                            sourceId,
                            "Technical Stack",
                            cat + " layer has no selected technology",
                            QuestionPriority.MEDIUM,
                            "Unselected architecture layer — select and approve before implementation."
                    ));
                }
            }
        }

        ReadinessAssessment readiness = brief.readinessAssessment();
        if (readiness != null) {
            addDimensionGapIfMissing(result, seenSourceKeys, "Scope", readiness.scope(), readiness.reasonFor("scope"));
            addDimensionGapIfMissing(result, seenSourceKeys, "Deliverables", readiness.deliverables(), readiness.reasonFor("deliverables"));
            addDimensionGapIfMissing(result, seenSourceKeys, "Timeline", readiness.timeline(), readiness.reasonFor("timeline"));
            addDimensionGapIfMissing(result, seenSourceKeys, "Responsibilities", readiness.responsibilities(), readiness.reasonFor("responsibilities"));
            addDimensionGapIfMissing(result, seenSourceKeys, "Constraints", readiness.constraints(), readiness.reasonFor("constraints"));
            addDimensionGapIfMissing(result, seenSourceKeys, "Acceptance Criteria", readiness.acceptanceCriteria(), readiness.reasonFor("acceptanceCriteria"));
        }

        return List.copyOf(result);
    }

    private void addOrMergeUnresolvedDecision(
            List<UnresolvedBlueprintDecision> result,
            Map<String, Integer> unresolvedIndexBySemanticKey,
            String sourceId,
            String category,
            String description,
            QuestionPriority priority,
            String handlingInstruction
    ) {
        String semanticKey = SemanticDeduplicationSupport.unresolvedSemanticKey(description);
        if (!semanticKey.isEmpty() && unresolvedIndexBySemanticKey.containsKey(semanticKey)) {
            int existingIdx = unresolvedIndexBySemanticKey.get(semanticKey);
            UnresolvedBlueprintDecision existing = result.get(existingIdx);
            QuestionPriority upgraded = higherPriority(existing.priority(), priority);
            String combinedSource = existing.sourceId().contains(sourceId)
                    ? existing.sourceId()
                    : existing.sourceId() + ", " + sourceId;
            result.set(existingIdx, new UnresolvedBlueprintDecision(
                    existing.id(),
                    combinedSource,
                    existing.category(),
                    existing.description(),
                    upgraded,
                    existing.handlingInstruction()
            ));
            return;
        }
        int nextIdx = result.size();
        if (!semanticKey.isEmpty()) {
            unresolvedIndexBySemanticKey.put(semanticKey, nextIdx);
        }
        result.add(new UnresolvedBlueprintDecision(
                "OPEN-" + (nextIdx + 1),
                sourceId,
                category,
                description,
                priority,
                handlingInstruction
        ));
    }

    private static QuestionPriority higherPriority(QuestionPriority first, QuestionPriority second) {
        if (first == QuestionPriority.HIGH || second == QuestionPriority.HIGH) {
            return QuestionPriority.HIGH;
        }
        if (first == QuestionPriority.MEDIUM || second == QuestionPriority.MEDIUM) {
            return QuestionPriority.MEDIUM;
        }
        return QuestionPriority.LOW;
    }

    private void addDimensionGapIfMissing(
            List<UnresolvedBlueprintDecision> result,
            Set<String> seenKeys,
            String dimensionLabel,
            ReadinessStatus status,
            String reason
    ) {
        if (status == null || status == ReadinessStatus.READY) {
            return;
        }
        boolean alreadyCovered = result.stream()
                .anyMatch(item -> item.category().equalsIgnoreCase(dimensionLabel)
                        || (dimensionLabel.equals("Timeline") && item.category().equals("Dates & Deadlines"))
                        || (dimensionLabel.equals("Scope") && (item.category().equals("Features") || item.category().equals("Project Type"))));
        if (alreadyCovered) {
            return;
        }
        String key = "READINESS-" + dimensionLabel.toUpperCase(Locale.ROOT).replace(' ', '_');
        if (seenKeys.add(key)) {
            result.add(new UnresolvedBlueprintDecision(
                    "OPEN-" + (result.size() + 1),
                    key,
                    dimensionLabel,
                    hasText(reason) ? reason.trim() : dimensionLabel + " status is " + status,
                    (dimensionLabel.equals("Responsibilities") || dimensionLabel.equals("Constraints"))
                            ? QuestionPriority.MEDIUM
                            : QuestionPriority.HIGH,
                    "Readiness dimension is " + status + " — resolve before final kickoff."
            ));
        }
    }

    private QuestionPriority ClarificationQuestionPriority(Requirement req, boolean unclear) {
        return com.briefready.ai.DeterministicQuestionnaireSupport.inferPriority(req, unclear);
    }

    private List<Requirement> positiveConfirmedRequirements(BriefAnalysisResponse brief) {
        List<Requirement> positive = new ArrayList<>();
        for (Requirement req : safeList(brief.confirmedRequirements())) {
            if (req != null && hasText(req.description())
                    && !EvidenceMatcher.hasNegativePolarity(req.description())) {
                positive.add(req);
            }
        }
        return positive;
    }

    private boolean conflictsWithOutOfScope(String description, List<String> outOfScope) {
        String normDesc = EvidenceMatcher.normalizeText(description);
        for (String excluded : outOfScope) {
            if (!hasText(excluded)) {
                continue;
            }
            String normExcl = EvidenceMatcher.normalizeText(excluded);
            if ((normExcl.contains("mobile") && (normDesc.contains("mobile") || normDesc.contains("ios") || normDesc.contains("android")))
                    || normDesc.equals(normExcl)) {
                return true;
            }
        }
        return false;
    }

    private List<String> collectMatchingSourceIds(
            String primaryId,
            String description,
            List<Requirement> positiveConfirmed
    ) {
        Set<String> ids = new LinkedHashSet<>();
        if (hasText(primaryId)) {
            ids.add(primaryId.trim());
        }
        String normDesc = EvidenceMatcher.normalizeText(description);
        for (Requirement req : positiveConfirmed) {
            String normReq = EvidenceMatcher.normalizeText(req.description());
            if (!normReq.isEmpty() && (normReq.contains(normDesc) || normDesc.contains(normReq))) {
                ids.add(req.id());
            }
        }
        return List.copyOf(ids);
    }

    private List<String> findMatchingOpenDecisions(
            String moduleName,
            String description,
            List<UnresolvedBlueprintDecision> unresolvedDecisions
    ) {
        List<String> matches = new ArrayList<>();
        String combined = EvidenceMatcher.normalizeText(moduleName + " " + description);
        for (UnresolvedBlueprintDecision open : unresolvedDecisions) {
            String openText = EvidenceMatcher.normalizeText(open.description() + " " + open.category());
            if (open.category().equals("Design Details")
                    || open.category().equals("Performance")
                    || open.category().equals("Dates & Deadlines")
                    || sharesAnyKeyword(combined, openText)) {
                matches.add(open.sourceId() + ": " + open.description());
            }
        }
        return matches.stream().distinct().limit(4).toList();
    }

    private List<String> findDecisionsMatching(List<UnresolvedBlueprintDecision> decisions, String... keywords) {
        List<String> matches = new ArrayList<>();
        for (UnresolvedBlueprintDecision decision : decisions) {
            String text = (decision.category() + " " + decision.description()).toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                    matches.add(decision.sourceId() + ": " + decision.description());
                    break;
                }
            }
        }
        return List.copyOf(matches);
    }

    private boolean sharesAnyKeyword(String a, String b) {
        for (String token : a.split("\\s+")) {
            if (token.length() >= 5 && b.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private Map<TechGuidanceCategory, SelectedCategoryTech> indexSelectedTech(List<SelectedCategoryTech> selections) {
        Map<TechGuidanceCategory, SelectedCategoryTech> map = new EnumMap<>(TechGuidanceCategory.class);
        for (SelectedCategoryTech sel : safeList(selections)) {
            if (sel != null && sel.category() != null) {
                map.putIfAbsent(sel.category(), sel);
            }
        }
        return map;
    }

    private String toModuleTitle(String rawDescription) {
        String clean = rawDescription.trim().replaceAll("[.?]+$", "");
        return clean.length() <= 70 ? clean : clean.substring(0, 67).trim() + "...";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
