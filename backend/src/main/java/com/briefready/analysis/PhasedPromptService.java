package com.briefready.analysis;

import com.briefready.api.brief.dto.BlueprintModule;
import com.briefready.api.brief.dto.BlueprintTestPlanItem;
import com.briefready.api.brief.dto.BlueprintWorkflow;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
import com.briefready.api.brief.dto.PromptReadinessStatus;
import com.briefready.api.brief.dto.SequentialDevelopmentPrompt;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Splits a verified {@link DevelopmentBlueprintResponse} into small, sequential,
 * dependency-ordered development prompts. Each prompt contains a phase objective,
 * strictly limited scope, phase-specific required technologies, verification steps,
 * and an explicit stopping instruction while avoiding repeated context and oversized payloads.
 */
@Service
public class PhasedPromptService {

    public PhasedPromptResponse generate(PhasedPromptRequest request) {
        if (request == null || request.briefAnalysis() == null
                || request.developerPreferences() == null || request.blueprint() == null) {
            throw new IllegalArgumentException("PhasedPromptRequest fields must not be null");
        }

        BriefAnalysisResponse brief = request.briefAnalysis();
        TimelineConsistencySupport.TimelineResolution timelineResolution =
                TimelineConsistencySupport.resolve(brief, request.developerPreferences());
        DeveloperPreferences prefs = timelineResolution.effectivePreferences();
        DevelopmentBlueprintResponse blueprint = request.blueprint();
        int maxChars = request.effectiveMaxCharsPerPrompt();

        Map<TechGuidanceCategory, String> layers = blueprint.architecture().layerTechnologies();
        String frontendTech = layerOrFallback(layers, TechGuidanceCategory.FRONTEND, "React + TypeScript + Vite");
        String backendTech = layerOrFallback(layers, TechGuidanceCategory.BACKEND, "Java 21 + Spring Boot");
        String dbTech = layerOrFallback(layers, TechGuidanceCategory.DATABASE, blueprint.dataRequirements().storageMode());
        String securityTech = layerOrFallback(layers, TechGuidanceCategory.SECURITY, blueprint.security().selectedSecurityApproach());
        String testingTech = layerOrFallback(layers, TechGuidanceCategory.TESTING, blueprint.testing().selectedTestingApproach());
        String deployTech = layerOrFallback(layers, TechGuidanceCategory.DEPLOYMENT, "Containerized Cloud Hosting");

        PromptReadinessAssessor.PromptReadinessEvaluation readinessEval =
                PromptReadinessAssessor.assess(brief, blueprint, timelineResolution);
        String sharedContextDigest = buildSharedContextDigest(brief, blueprint, prefs, timelineResolution, readinessEval);
        List<String> excludedUnapproved = collectExcludedUnapproved(brief, blueprint);
        List<String> unresolvedList = collectUnresolvedSummaries(blueprint, timelineResolution);

        List<SequentialDevelopmentPrompt> phases = new ArrayList<>();

        // PHASE-1: Foundation Skeleton (no dependencies)
        phases.add(buildPhase(
                1,
                "PHASE-1",
                "Project Skeleton & Configuration Foundation",
                List.of(),
                "Initialize clean project structure, environment-variable config, and health baseline without implementing business features.",
                List.of(
                        "Create repository skeleton aligned to " + blueprint.architecture().style() + ".",
                        "Configure environment-only secrets (no hardcoded keys) and GET /api/v1/health.",
                        "Exclude all business modules, unconfirmed features, and out-of-scope items."
                ),
                List.of(backendTech, frontendTech),
                List.of(
                        "Verify backend boots cleanly and GET /api/v1/health returns HTTP 200.",
                        "Verify frontend starter builds cleanly with zero TypeScript errors."
                ),
                "STOP after Phase 1 verification passes. Do not implement API contracts or UI workflows until Phase 1 is reviewed.",
                maxChars,
                readinessEval
        ));

        // PHASE-2: Contracts, Data Boundaries & Security Baseline (depends on PHASE-1)
        List<String> dataScope = new ArrayList<>();
        blueprint.dataRequirements().confirmedDataEntities().stream().limit(3).forEach(e ->
                dataScope.add("Model DTO/entity for " + shorten(e, 95)));
        if (dataScope.isEmpty()) {
            dataScope.add("Define validated request/response DTO contracts and shared API error responses.");
        }
        dataScope.add("Apply strict server-side input validation, CORS allowlist, and TLS/secret checks.");
        dataScope.add("Do NOT add columns or workflows for unresolved or unapproved items.");

        phases.add(buildPhase(
                2,
                "PHASE-2",
                "Contracts, Data Boundaries & Security",
                List.of("PHASE-1"),
                "Establish validated data contracts, storage boundaries, and baseline security controls.",
                dataScope,
                List.of(backendTech, dbTech, securityTech),
                List.of(
                        "Run DTO validation tests verifying required bounds and invalid payload rejection (HTTP 400).",
                        "Confirm storage/persistence mode (" + shorten(dbTech, 50) + ") and zero hardcoded secrets."
                ),
                "STOP after Phase 2 validation and security checks pass. Do not start feature services yet.",
                maxChars,
                readinessEval
        ));

        // PHASE-3: Confirmed Backend Services & Core Workflows (depends on PHASE-2)
        List<String> backendScope = new ArrayList<>();
        List<BlueprintModule> confirmedModules = blueprint.modules();
        int moduleLimit = Math.min(3, confirmedModules.size());
        for (int i = 0; i < moduleLimit; i++) {
            BlueprintModule mod = confirmedModules.get(i);
            backendScope.add("Implement API/service logic for " + mod.id() + " (" + mod.name() + ").");
        }
        if (!blueprint.workflows().isEmpty()) {
            BlueprintWorkflow firstWf = blueprint.workflows().get(0);
            backendScope.add("Support confirmed workflow steps for " + firstWf.name() + ".");
        }
        backendScope.add("Keep any open decision gates explicitly flagged rather than guessing defaults.");

        List<String> phase3Tech = new ArrayList<>(List.of(backendTech, dbTech));
        if (!phase3Tech.contains(securityTech)) {
            phase3Tech.add(securityTech);
        }

        phases.add(buildPhase(
                3,
                "PHASE-3",
                "Confirmed Backend Features & Workflows",
                List.of("PHASE-2"),
                "Implement server logic strictly for confirmed deliverables and core workflows using Phase 2 contracts.",
                backendScope,
                phase3Tech,
                List.of(
                        "Run service unit tests and controller integration checks for implemented endpoints.",
                        "Verify excluded out-of-scope features remain unreachable and unimplemented."
                ),
                "STOP after Phase 3 backend integration tests pass. Proceed to UI only after API contracts verify cleanly.",
                maxChars,
                readinessEval
        ));

        // PHASE-4: Frontend Workspace & User Workflows (depends on PHASE-2 & PHASE-3)
        List<String> uiScope = new ArrayList<>();
        for (int i = 0; i < moduleLimit; i++) {
            uiScope.add("Build accessible UI views and typed API calls for " + confirmedModules.get(i).name() + ".");
        }
        uiScope.add("Render clear loading, validation error, and editable output states.");
        uiScope.add("Do NOT invent unconfirmed UI features or lock open visual preferences.");

        phases.add(buildPhase(
                4,
                "PHASE-4",
                "Frontend Screens & API Integration",
                List.of("PHASE-2", "PHASE-3"),
                "Connect responsive frontend components to Phase 3 endpoints for confirmed user journeys.",
                uiScope,
                List.of(frontendTech),
                List.of(
                        "Run frontend unit/component tests covering happy path, loading, and API error handling.",
                        "Run TypeScript check and production bundle build with zero errors."
                ),
                "STOP after Phase 4 UI tests and production build pass. Do not move to release hardening yet.",
                maxChars,
                readinessEval
        ));

        // PHASE-5: End-to-End Testing, Guardrail Audit & Deployment Prep (depends on PHASE-3 & PHASE-4)
        List<String> qaScope = new ArrayList<>();
        for (BlueprintTestPlanItem plan : blueprint.testing().testPlans()) {
            qaScope.add("Execute " + plan.suiteName() + " (" + plan.targetLayer() + ").");
        }
        qaScope.add("Audit final build against excluded out-of-scope items and deployment env config.");

        phases.add(buildPhase(
                5,
                "PHASE-5",
                "Verification, Guardrail Audit & Deployment Prep",
                List.of("PHASE-3", "PHASE-4"),
                "Verify full system integration, enforce scope/security guardrails, and prepare deployment configuration.",
                qaScope,
                List.of(testingTech, deployTech),
                List.of(
                        "Run full backend and frontend test suites plus production package build with zero failures.",
                        "Verify health check, CORS origin config, and all confirmed acceptance checks pass."
                ),
                "STOP after Phase 5 passes. Surface remaining unresolved decisions for client sign-off before release.",
                maxChars,
                readinessEval
        ));

        String responseTitle = (readinessEval.draftPreview() ? "[Draft Preview] " : "")
                + blueprint.projectTitle() + " — Sequential Build Prompts";

        return new PhasedPromptResponse(
                responseTitle,
                prefs.preferredAiTool(),
                sharedContextDigest,
                List.copyOf(phases),
                excludedUnapproved,
                unresolvedList,
                readinessEval.status(),
                readinessEval.draftPreview(),
                readinessEval.criticalBlockers(),
                readinessEval.pendingStackApprovals(),
                readinessEval.summary()
        );
    }

    private SequentialDevelopmentPrompt buildPhase(
            int sequenceNumber,
            String phaseId,
            String phaseTitle,
            List<String> dependsOn,
            String objective,
            List<String> scope,
            List<String> requiredTech,
            List<String> verificationSteps,
            String stopInstruction,
            int maxChars,
            PromptReadinessAssessor.PromptReadinessEvaluation readinessEval
    ) {
        List<String> cleanTech = requiredTech.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(t -> shorten(GeneratedPromptSafetySupport.sanitizeInlineFragment(t), 90))
                .distinct()
                .toList();

        List<String> cleanScope = scope.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> shorten(GeneratedPromptSafetySupport.sanitizeInlineFragment(s), 140))
                .limit(5)
                .toList();

        List<String> cleanVerify = verificationSteps.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(v -> shorten(GeneratedPromptSafetySupport.sanitizeInlineFragment(v), 130))
                .limit(4)
                .toList();

        List<String> blockingReasons = readinessEval.blockersForPhase(phaseId).stream()
                .map(GeneratedPromptSafetySupport::sanitizeInlineFragment)
                .filter(s -> s != null && !s.isBlank())
                .toList();
        boolean blocked = !blockingReasons.isEmpty();

        String depsLine = dependsOn.isEmpty() ? "None (Initial Phase)" : String.join(", ", dependsOn);
        String statusLine = blocked
                ? "BLOCKED (DRAFT PREVIEW ONLY — resolve before implementation): "
                + shorten(String.join("; ", blockingReasons), 180)
                : (readinessEval.draftPreview()
                ? "UNBLOCKED SCAFFOLDING (Draft Mode — other phases have open blockers)"
                : "DEVELOPMENT-READY");

        String promptText = GeneratedPromptSafetySupport.validateGeneratedPromptOutput(formatBoundedPromptText(
                phaseId,
                GeneratedPromptSafetySupport.sanitizeInlineFragment(phaseTitle),
                depsLine,
                statusLine,
                GeneratedPromptSafetySupport.sanitizeInlineFragment(objective),
                cleanScope,
                cleanTech,
                cleanVerify,
                GeneratedPromptSafetySupport.sanitizeInlineFragment(stopInstruction),
                maxChars
        ));

        return new SequentialDevelopmentPrompt(
                sequenceNumber,
                phaseId,
                phaseTitle,
                dependsOn,
                objective,
                cleanScope,
                cleanTech,
                cleanVerify,
                stopInstruction,
                promptText,
                blocked,
                blockingReasons
        );
    }

    private String formatBoundedPromptText(
            String phaseId,
            String phaseTitle,
            String depsLine,
            String statusLine,
            String objective,
            List<String> scope,
            List<String> tech,
            List<String> verify,
            String stopInstruction,
            int maxChars
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("### ").append(phaseId).append(": ").append(phaseTitle).append("\n");
        sb.append("Depends On: ").append(depsLine).append("\n");
        sb.append("Status: ").append(statusLine).append("\n");
        sb.append("Objective: ").append(objective).append("\n\n");

        sb.append("Limited Scope (ONLY this phase):\n");
        for (String item : scope) {
            sb.append("- ").append(item).append("\n");
        }
        sb.append("\nRequired Technologies:\n");
        for (String t : tech) {
            sb.append("- ").append(t).append("\n");
        }
        sb.append("\nVerification Steps:\n");
        for (String v : verify) {
            sb.append("- ").append(v).append("\n");
        }
        sb.append("\nSTOP RULE: ").append(stopInstruction);

        String full = sb.toString().trim();
        if (full.length() <= maxChars) {
            return full;
        }
        String suffix = "\n\nSTOP RULE: " + stopInstruction;
        int allowedBody = Math.max(120, maxChars - suffix.length() - 3);
        return full.substring(0, Math.min(full.length(), allowedBody)).trim() + "..." + suffix;
    }

    private String buildSharedContextDigest(
            BriefAnalysisResponse brief,
            DevelopmentBlueprintResponse blueprint,
            DeveloperPreferences prefs,
            TimelineConsistencySupport.TimelineResolution timelineResolution,
            PromptReadinessAssessor.PromptReadinessEvaluation readinessEval
    ) {
        String exclusions = blueprint.architecture().outOfScopeGuardrails().isEmpty()
                ? "None"
                : GeneratedPromptSafetySupport.sanitizeInlineFragment(
                        String.join(", ", blueprint.architecture().outOfScopeGuardrails())
                );
        List<String> clientResps = safeList(brief.confirmedRequirements()).stream()
                .filter(req -> req != null
                        && req.description() != null
                        && !req.description().isBlank()
                        && BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description()))
                .map(req -> GeneratedPromptSafetySupport.sanitizeInlineFragment(req.description()))
                .distinct()
                .toList();
        String responsibilityTag = clientResps.isEmpty()
                ? ""
                : " | Client Responsibilities (Non-Software): " + String.join(", ", clientResps);
        String conflictTag = timelineResolution.conflictingUserSelection()
                ? " [CONFLICT: User selected " + timelineResolution.userSelectedDays() + "d — REQUIRES APPROVAL]"
                : "";
        String readinessTag = readinessEval.status() == PromptReadinessStatus.DRAFT_PREVIEW
                ? "DRAFT PREVIEW (" + readinessEval.criticalBlockers().size() + " critical blocker(s), "
                + readinessEval.pendingStackApprovals().size() + " pending stack approval(s))"
                : "DEVELOPMENT-READY";
        return "Project: " + GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.projectTitle())
                + " | Architecture: " + GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.architecture().style())
                + " | Experience: " + prefs.experienceLevel()
                + " | Timeline: " + prefs.developmentTimeline().durationDays() + "d" + conflictTag
                + responsibilityTag
                + " | Excluded Out-of-Scope: " + exclusions
                + " | Readiness: " + readinessTag
                + " | " + GeneratedPromptSafetySupport.sanitizeInlineFragment(ToolPromptCustomizationSupport.compactToolHint(prefs));
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    private List<String> collectExcludedUnapproved(BriefAnalysisResponse brief, DevelopmentBlueprintResponse blueprint) {
        Set<String> items = new LinkedHashSet<>();
        Set<String> seenDeliverableKeys = new LinkedHashSet<>();
        for (String oos : blueprint.architecture().outOfScopeGuardrails()) {
            if (oos != null && !oos.isBlank()) {
                items.add("[OUT OF SCOPE] " + oos.trim());
            }
        }
        if (brief.deliverables() != null) {
            for (Deliverable d : brief.deliverables()) {
                if (d != null && !d.confirmed() && d.description() != null && !d.description().isBlank()) {
                    String semanticKey = SemanticDeduplicationSupport.semanticKey(d.description());
                    String key = semanticKey.isEmpty() ? EvidenceMatcher.normalizeText(d.description()) : semanticKey;
                    if (seenDeliverableKeys.add(key)) {
                        items.add("[UNCONFIRMED DELIVERABLE] " + d.description().trim());
                    }
                }
            }
        }
        return List.copyOf(items);
    }

    private List<String> collectUnresolvedSummaries(
            DevelopmentBlueprintResponse blueprint,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        List<String> list = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        boolean hasTimelineConflict = false;
        for (UnresolvedBlueprintDecision u : blueprint.unresolvedDecisions()) {
            if (TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID.equals(u.sourceId())) {
                hasTimelineConflict = true;
            }
            String semanticKey = SemanticDeduplicationSupport.unresolvedSemanticKey(u.description());
            if (!u.sourceId().startsWith("TECH-") && !semanticKey.isEmpty() && !seenKeys.add(semanticKey)) {
                continue;
            }
            list.add("[" + u.priority() + " | " + u.sourceId() + "] " + u.description());
        }
        if (timelineResolution.conflictingUserSelection() && !hasTimelineConflict) {
            list.add(0, "[HIGH | " + TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID + "] "
                    + timelineResolution.conflictMessage() + " (" + timelineResolution.approvalRequirementNote() + ")");
        }
        return List.copyOf(list);
    }

    private String layerOrFallback(Map<TechGuidanceCategory, String> layers, TechGuidanceCategory cat, String fallback) {
        String val = layers.get(cat);
        if (val == null || val.isBlank() || val.toLowerCase(Locale.ROOT).startsWith("unselected")) {
            return fallback;
        }
        return val.trim();
    }

    private String shorten(String text, int maxLen) {
        String clean = text.trim().replaceAll("\\s+", " ");
        return clean.length() <= maxLen ? clean : clean.substring(0, maxLen - 3).trim() + "...";
    }
}
