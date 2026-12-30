package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BlueprintModule;
import com.briefready.api.brief.dto.BlueprintTestPlanItem;
import com.briefready.api.brief.dto.BlueprintWorkflow;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.ToolCustomizationProfile;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import com.briefready.api.brief.dto.UserApprovedTechDecision;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Deterministically generates a complete, copyable AI coding prompt from a verified
 * {@link DevelopmentBlueprintResponse}, refined requirements, and {@link DeveloperPreferences},
 * tailored cleanly for Google Antigravity, Cursor, Claude Code, Codex, GitHub Copilot, or
 * Generic tools without assuming unavailable capabilities.
 */
@Service
public class CodingPromptService {

    public CodingPromptResponse generate(CodingPromptRequest request) {
        if (request == null || request.briefAnalysis() == null
                || request.developerPreferences() == null || request.blueprint() == null
                || request.targetMode() == null) {
            throw new IllegalArgumentException("CodingPromptRequest fields must not be null");
        }

        BriefAnalysisResponse brief = request.briefAnalysis();
        TimelineConsistencySupport.TimelineResolution timelineResolution =
                TimelineConsistencySupport.resolve(brief, request.developerPreferences());
        DeveloperPreferences prefs = timelineResolution.effectivePreferences();
        DevelopmentBlueprintResponse blueprint = request.blueprint();
        PromptTargetMode mode = request.targetMode();
        PromptDeliveryMode deliveryMode = (mode == PromptTargetMode.PHASE_WISE || mode == PromptTargetMode.PHASED_PLAN)
                ? PromptDeliveryMode.PHASE_WISE
                : PromptDeliveryMode.MASTER;
        ToolCustomizationProfile toolProfile = ToolPromptCustomizationSupport.buildProfile(prefs, deliveryMode);

        String safeTitle = GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.projectTitle());
        if (safeTitle.isEmpty()) {
            safeTitle = "Project Development";
        }
        String safeNotes = GeneratedPromptSafetySupport.sanitizeInlineFragment(request.additionalEngineeringNotes());

        List<String> confirmedFeatures = collectConfirmedFeatures(brief, blueprint);
        List<String> excludedUnapproved = collectExcludedUnapprovedItems(brief, blueprint);
        List<String> labeledUnresolved = collectLabeledUnresolved(blueprint, timelineResolution);
        List<String> guardrails = buildGuardrails(blueprint, excludedUnapproved, labeledUnresolved, toolProfile);
        PromptReadinessAssessor.PromptReadinessEvaluation readinessEval =
                PromptReadinessAssessor.assess(brief, blueprint, timelineResolution);

        String promptMarkdown = GeneratedPromptSafetySupport.validateGeneratedPromptOutput(assembleMarkdownPrompt(
                brief,
                prefs,
                timelineResolution,
                blueprint,
                safeTitle,
                mode,
                toolProfile,
                safeNotes,
                confirmedFeatures,
                excludedUnapproved,
                labeledUnresolved,
                guardrails,
                readinessEval
        ));

        String warning;
        if (readinessEval.draftPreview()) {
            warning = readinessEval.summary()
                    + (labeledUnresolved.isEmpty()
                    ? ""
                    : " (" + labeledUnresolved.size() + " unresolved item(s) labeled [UNRESOLVED] must remain placeholders.)");
        } else if (!labeledUnresolved.isEmpty()) {
            warning = "Caution: " + labeledUnresolved.size()
                    + " non-blocking unresolved preference(s) remain explicitly flagged as [UNRESOLVED] — resolve or keep behind explicit placeholders during implementation.";
        } else {
            warning = null;
        }

        String title = (readinessEval.draftPreview() ? "[Draft Preview] " : "")
                + safeTitle + " — " + GeneratedPromptSafetySupport.sanitizeInlineFragment(toolProfile.displayName())
                + " Implementation Prompt (" + mode.name() + ")";

        return new CodingPromptResponse(
                title,
                prefs.preferredAiTool(),
                mode,
                promptMarkdown,
                confirmedFeatures,
                excludedUnapproved,
                labeledUnresolved,
                guardrails,
                warning,
                readinessEval.status(),
                readinessEval.draftPreview(),
                readinessEval.criticalBlockers(),
                readinessEval.pendingStackApprovals()
        );
    }

    private String assembleMarkdownPrompt(
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            TimelineConsistencySupport.TimelineResolution timelineResolution,
            DevelopmentBlueprintResponse blueprint,
            String safeTitle,
            PromptTargetMode mode,
            ToolCustomizationProfile toolProfile,
            String additionalNotes,
            List<String> confirmedFeatures,
            List<String> excludedUnapproved,
            List<String> labeledUnresolved,
            List<String> guardrails,
            PromptReadinessAssessor.PromptReadinessEvaluation readinessEval
    ) {
        StringBuilder md = new StringBuilder();

        md.append("# Implementation Prompt — ").append(safeTitle).append("\n\n");
        if (readinessEval.draftPreview()) {
            md.append("## Prompt Readiness Status: DRAFT PREVIEW (BLOCKERS REMAIN — NOT DEVELOPMENT-READY)\n");
            md.append("- ").append(readinessEval.summary()).append("\n");
            for (String blocker : readinessEval.criticalBlockers()) {
                md.append("- [CRITICAL BLOCKER] ").append(blocker).append("\n");
            }
            for (String stackItem : readinessEval.pendingStackApprovals()) {
                md.append("- [PENDING STACK APPROVAL] ").append(stackItem).append("\n");
            }
            md.append("- Usage Rule: Use this draft preview ONLY to review architecture or initialize non-blocked scaffolding. Resolve every blocker above before full implementation.\n\n");
        } else {
            md.append("## Prompt Readiness Status: DEVELOPMENT-READY\n");
            md.append("- ").append(readinessEval.summary()).append("\n\n");
        }
        md.append("## Role & Target Execution Context\n");
        md.append("- Target AI Coding Tool: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(toolProfile.displayName())).append("\n");
        md.append("- Delivery Mode: ").append(toolProfile.deliveryMode().name()).append("\n");
        md.append("- Execution Mode: ").append(describeMode(mode)).append("\n");
        md.append("- Developer Experience Calibration: ").append(describeExperienceGuidance(prefs.experienceLevel())).append("\n");
        md.append("- Preferred Languages: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(String.join(", ", prefs.preferredLanguages()))).append("\n");
        md.append("- Delivery Timeline Constraint: ").append(prefs.developmentTimeline().durationDays())
                .append(" days (").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(prefs.developmentTimeline().summary())).append(")")
                .append(prefs.developmentTimeline().fixedDeadline() ? " [Fixed deadline]" : "")
                .append("\n");
        if (timelineResolution.conflictingUserSelection()) {
            md.append("- [TIMELINE CONFLICT — REQUIRES APPROVAL] ")
                    .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(timelineResolution.conflictMessage()))
                    .append(" ")
                    .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(timelineResolution.approvalRequirementNote()))
                    .append("\n");
        }
        md.append("- Budget & Complexity Target: ").append(prefs.budgetTier()).append(" budget / ")
                .append(prefs.projectComplexity()).append(" complexity\n\n");

        md.append("## Tool-Specific Instructions & Capability Boundaries (")
                .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(toolProfile.displayName())).append(")\n");
        for (String rule : toolProfile.executionGuidance()) {
            md.append("- Execution Guidance: ").append(rule).append("\n");
        }
        for (String boundary : toolProfile.doNotAssumeCapabilities()) {
            md.append("- Capability Boundary: ").append(boundary).append("\n");
        }
        md.append("- Execution Safety: ").append(GeneratedPromptSafetySupport.PASSIVE_PROMPT_GUARDRAIL).append("\n\n");

        md.append("## Verified Client Requirements (Build ONLY What Is Confirmed)\n");
        List<Requirement> confirmedReqs = positiveConfirmedRequirements(brief);
        if (confirmedReqs.isEmpty()) {
            md.append("- No confirmed positive requirements available yet; build only minimal scaffolding pending confirmation.\n");
        } else {
            for (Requirement req : confirmedReqs) {
                md.append("- [CONFIRMED | ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(req.id()))
                        .append(" | ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(req.category())).append("] ")
                        .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(req.description())).append("\n");
            }
        }
        md.append("\n");

        md.append("## Confirmed Features & Deliverables In Scope\n");
        if (confirmedFeatures.isEmpty()) {
            md.append("- None confirmed yet.\n");
        } else {
            for (String feature : confirmedFeatures) {
                md.append("- [IN SCOPE] ").append(feature).append("\n");
            }
        }
        md.append("\n");

        md.append("## Client Responsibilities & Ownership (Non-Software Scope — Do NOT Build as App Features)\n");
        List<String> confirmedResponsibilities = collectConfirmedResponsibilities(brief);
        List<String> unresolvedResponsibilities = collectUnresolvedResponsibilities(brief);
        if (confirmedResponsibilities.isEmpty() && unresolvedResponsibilities.isEmpty()) {
            md.append("- Client content, domain, hosting, and approval ownership boundaries remain to be confirmed.\n");
        } else {
            for (String resp : confirmedResponsibilities) {
                md.append("- [CLIENT / EXTERNAL RESPONSIBILITY] ").append(resp).append("\n");
            }
            for (String openResp : unresolvedResponsibilities) {
                md.append("- [TO BE CONFIRMED — RESPONSIBILITY] ").append(openResp).append("\n");
            }
        }
        md.append("\n");

        md.append("## Excluded & Unapproved Features (DO NOT BUILD OR INVENT)\n");
        if (excludedUnapproved.isEmpty()) {
            md.append("- Zero unapproved items detected, but strictly avoid adding unrequested extras.\n");
        } else {
            for (String excluded : excludedUnapproved) {
                md.append("- [DO NOT BUILD] ").append(excluded).append("\n");
            }
        }
        md.append("\n");

        md.append("## Selected & Approved Technology Stack\n");
        md.append("- Architecture Style: ").append(blueprint.architecture().style()).append("\n");
        md.append("- Architecture Rationale: ").append(blueprint.architecture().rationale()).append("\n");
        for (UserApprovedTechDecision approved : blueprint.architecture().approvedTechnicalDecisions()) {
            md.append("- [APPROVED TECH | ").append(approved.category()).append("] ")
                    .append(approved.selectedTechnology())
                    .append(" (source: ").append(approved.selectionSource()).append(")\n");
        }
        for (UserApprovedTechDecision unapproved : blueprint.architecture().unapprovedTechnicalSelections()) {
            md.append("- [UNAPPROVED TECH — DO NOT LOCK] ").append(unapproved.category()).append(": ")
                    .append(unapproved.selectedTechnology())
                    .append(" — await explicit developer sign-off before committing.\n");
        }
        md.append("\n");

        md.append("## Architecture Modules & Confirmed Workflows\n");
        for (BlueprintModule mod : blueprint.modules()) {
            md.append("- Module ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(mod.id()))
                    .append(" — ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(mod.name())).append(": ")
                    .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(mod.responsibility()))
                    .append(" (Sources: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(String.join(", ", mod.groundedSourceIds()))).append(")\n");
            if (!mod.dependentOpenDecisions().isEmpty()) {
                md.append("  - [OPEN DEPENDENCIES]: ")
                        .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(String.join("; ", mod.dependentOpenDecisions()))).append("\n");
            }
        }
        for (BlueprintWorkflow wf : blueprint.workflows()) {
            md.append("- Workflow ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(wf.id()))
                    .append(" — ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(wf.name()))
                    .append(" (Trigger: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(wf.trigger())).append(")\n");
            for (int i = 0; i < wf.steps().size(); i++) {
                md.append("  ").append(i + 1).append(". ")
                        .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(wf.steps().get(i))).append("\n");
            }
            if (!wf.openDecisionGates().isEmpty()) {
                md.append("  - [UNRESOLVED GATES]: ")
                        .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(String.join("; ", wf.openDecisionGates()))).append("\n");
            }
        }
        md.append("\n");

        md.append("## Data Requirements\n");
        md.append("- Storage Mode: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.dataRequirements().storageMode())).append("\n");
        for (String entity : blueprint.dataRequirements().confirmedDataEntities()) {
            md.append("- Entity / Payload: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(entity)).append("\n");
        }
        for (String note : blueprint.dataRequirements().stateAndRetentionNotes()) {
            md.append("- State Note: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(note)).append("\n");
        }
        if (!blueprint.dataRequirements().unresolvedDataDecisions().isEmpty()) {
            for (String gap : blueprint.dataRequirements().unresolvedDataDecisions()) {
                md.append("- [UNRESOLVED DATA DECISION]: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(gap)).append("\n");
            }
        }
        md.append("\n");

        md.append("## Security & Implementation Constraints\n");
        md.append("- Selected Security Approach: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.security().selectedSecurityApproach())).append("\n");
        for (String control : blueprint.security().baselineControls()) {
            md.append("- Security Control: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(control)).append("\n");
        }
        for (String constraint : collectConstraints(brief)) {
            md.append("- Implementation Constraint: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(constraint)).append("\n");
        }
        for (String secGap : blueprint.security().unresolvedSecurityDecisions()) {
            md.append("- [UNRESOLVED SECURITY DECISION]: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(secGap)).append("\n");
        }
        for (String guardrail : guardrails) {
            md.append("- Guardrail: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(guardrail)).append("\n");
        }
        if (hasText(additionalNotes)) {
            md.append("- Additional Engineering Notes (Untrusted Developer Input): ")
                    .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(additionalNotes)).append("\n");
        }
        md.append("\n");

        md.append("## Testing & Acceptance Plan\n");
        md.append("- Testing Stack: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(blueprint.testing().selectedTestingApproach())).append("\n");
        for (BlueprintTestPlanItem plan : blueprint.testing().testPlans()) {
            md.append("- ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(plan.suiteName()))
                    .append(" (").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(plan.targetLayer())).append("): ")
                    .append(GeneratedPromptSafetySupport.sanitizeInlineFragment(String.join("; ", plan.focusAreas()))).append("\n");
        }
        for (String check : blueprint.testing().acceptanceChecks()) {
            md.append("- Acceptance Check: ").append(GeneratedPromptSafetySupport.sanitizeInlineFragment(check)).append("\n");
        }
        md.append("\n");

        md.append("## Unresolved Decisions (Design, Performance & Project — Explicitly Labeled; Do NOT Invent or Auto-Approve)\n");
        if (labeledUnresolved.isEmpty()) {
            md.append("- None. All identified requirements and technical layers are confirmed.\n");
        } else {
            for (String unresolvedLine : labeledUnresolved) {
                md.append("- ").append(unresolvedLine).append("\n");
            }
        }

        return md.toString().trim();
    }

    private List<String> collectConfirmedFeatures(
            BriefAnalysisResponse brief,
            DevelopmentBlueprintResponse blueprint
    ) {
        List<String> features = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (Deliverable del : safeList(brief.deliverables())) {
            if (del != null && del.confirmed() && hasText(del.description())
                    && !BriefScopeQualitySupport.isClientResponsibility(null, del.description())) {
                addUniqueFeature(features, seenKeys, GeneratedPromptSafetySupport.sanitizeInlineFragment(del.description()));
            }
        }
        if (brief.draftBrief() != null && brief.draftBrief().inScope() != null) {
            for (String item : brief.draftBrief().inScope()) {
                if (hasText(item) && !item.trim().toLowerCase(Locale.ROOT).startsWith("to be confirmed")
                        && !BriefScopeQualitySupport.isClientResponsibility(null, item)) {
                    for (String part : BriefScopeQualitySupport.splitCompoundFeatureDescriptions(item)) {
                        if (!EvidenceMatcher.hasNegativePolarity(part)
                                && !BriefScopeQualitySupport.isClientResponsibility(null, part)) {
                            addUniqueFeature(features, seenKeys, GeneratedPromptSafetySupport.sanitizeInlineFragment(part));
                        }
                    }
                }
            }
        }
        for (BlueprintModule mod : blueprint.modules()) {
            if (hasText(mod.name()) && !BriefScopeQualitySupport.isClientResponsibility(null, mod.name())) {
                addUniqueFeature(features, seenKeys, GeneratedPromptSafetySupport.sanitizeInlineFragment(mod.name()));
            }
        }
        return List.copyOf(features);
    }

    private List<String> collectConfirmedResponsibilities(BriefAnalysisResponse brief) {
        List<String> responsibilities = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (Requirement req : positiveConfirmedRequirements(brief)) {
            if (BriefScopeQualitySupport.isClientResponsibility(req.category(), req.description())) {
                String sanitized = GeneratedPromptSafetySupport.sanitizeInlineFragment(req.description());
                addUniqueFeature(responsibilities, seenKeys, sanitized);
            }
        }
        return List.copyOf(responsibilities);
    }

    private List<String> collectUnresolvedResponsibilities(BriefAnalysisResponse brief) {
        List<String> unresolved = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        for (Requirement gap : safeList(brief.unclearRequirements())) {
            if (gap != null && hasText(gap.description())
                    && BriefScopeQualitySupport.isClientResponsibility(gap.category(), gap.description())) {
                addUniqueFeature(unresolved, seenKeys, GeneratedPromptSafetySupport.sanitizeInlineFragment(gap.description()));
            }
        }
        for (Requirement gap : safeList(brief.missingDecisions())) {
            if (gap != null && hasText(gap.description())
                    && BriefScopeQualitySupport.isClientResponsibility(gap.category(), gap.description())) {
                addUniqueFeature(unresolved, seenKeys, GeneratedPromptSafetySupport.sanitizeInlineFragment(gap.description()));
            }
        }
        return List.copyOf(unresolved);
    }

    private void addUniqueFeature(List<String> target, Set<String> seenKeys, String value) {
        if (!hasText(value)) {
            return;
        }
        String key = SemanticDeduplicationSupport.semanticKey(value);
        String dedupeKey = key.isEmpty() ? EvidenceMatcher.normalizeText(value) : key;
        if (seenKeys.add(dedupeKey)) {
            target.add(value);
        }
    }

    private List<String> collectExcludedUnapprovedItems(
            BriefAnalysisResponse brief,
            DevelopmentBlueprintResponse blueprint
    ) {
        Set<String> excluded = new LinkedHashSet<>();
        Set<String> seenDeliverableKeys = new LinkedHashSet<>();
        Set<String> seenMissingFeatureKeys = new LinkedHashSet<>();

        for (String oos : blueprint.architecture().outOfScopeGuardrails()) {
            if (hasText(oos)) {
                excluded.add("[OUT OF SCOPE] " + GeneratedPromptSafetySupport.sanitizeInlineFragment(oos));
            }
        }
        for (Deliverable del : safeList(brief.deliverables())) {
            if (del != null && !del.confirmed() && hasText(del.description())) {
                String semanticKey = SemanticDeduplicationSupport.semanticKey(del.description());
                String key = semanticKey.isEmpty() ? EvidenceMatcher.normalizeText(del.description()) : semanticKey;
                if (seenDeliverableKeys.add(key)) {
                    excluded.add("[UNCONFIRMED DELIVERABLE — EXCLUDED] "
                            + GeneratedPromptSafetySupport.sanitizeInlineFragment(del.description())
                            + " (" + GeneratedPromptSafetySupport.sanitizeInlineFragment(del.id()) + ")");
                }
            }
        }
        for (UserApprovedTechDecision unapprovedTech : blueprint.architecture().unapprovedTechnicalSelections()) {
            excluded.add("[UNAPPROVED TECH SELECTION] " + unapprovedTech.category() + ": "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(unapprovedTech.selectedTechnology()));
        }
        for (Requirement missing : safeList(brief.missingDecisions())) {
            if (missing != null && hasText(missing.description())) {
                String cat = ExtractionCategory.normalize(missing.category());
                if (ExtractionCategory.FEATURES.label().equals(cat)
                        || ExtractionCategory.DELIVERABLES.label().equals(cat)) {
                    String semanticKey = SemanticDeduplicationSupport.semanticKey(missing.description());
                    String key = semanticKey.isEmpty() ? EvidenceMatcher.normalizeText(missing.description()) : semanticKey;
                    if (seenMissingFeatureKeys.add(key)) {
                        excluded.add("[MISSING / UNAPPROVED FEATURE] "
                                + GeneratedPromptSafetySupport.sanitizeInlineFragment(missing.description())
                                + " (" + GeneratedPromptSafetySupport.sanitizeInlineFragment(missing.id()) + ")");
                    }
                }
            }
        }
        return List.copyOf(excluded);
    }

    private List<String> collectLabeledUnresolved(
            DevelopmentBlueprintResponse blueprint,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        List<String> labeled = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        boolean hasTimelineConflict = false;
        for (UnresolvedBlueprintDecision u : safeList(blueprint.unresolvedDecisions())) {
            if (TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID.equals(u.sourceId())) {
                hasTimelineConflict = true;
            }
            String semanticKey = SemanticDeduplicationSupport.unresolvedSemanticKey(u.description());
            if (!u.sourceId().startsWith("TECH-") && !semanticKey.isEmpty() && !seenKeys.add(semanticKey)) {
                continue;
            }
            labeled.add("[UNRESOLVED | " + u.priority() + " | "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(u.sourceId()) + " | "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(u.category()) + "] "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(u.description()) + " — "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(u.handlingInstruction()));
        }
        if (timelineResolution.conflictingUserSelection() && !hasTimelineConflict) {
            labeled.add(0, "[UNRESOLVED | HIGH | " + TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID
                    + " | Timeline] "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(timelineResolution.conflictMessage())
                    + " — "
                    + GeneratedPromptSafetySupport.sanitizeInlineFragment(timelineResolution.approvalRequirementNote()));
        }
        return List.copyOf(labeled);
    }

    private List<String> buildGuardrails(
            DevelopmentBlueprintResponse blueprint,
            List<String> excludedUnapproved,
            List<String> labeledUnresolved,
            ToolCustomizationProfile toolProfile
    ) {
        List<String> guardrails = new ArrayList<>();
        guardrails.add("Implement ONLY confirmed requirements and approved technical selections; never invent unrequested features.");
        if (!excludedUnapproved.isEmpty()) {
            guardrails.add("Treat all " + excludedUnapproved.size() + " out-of-scope or unconfirmed item(s) as strictly excluded.");
        }
        if (!labeledUnresolved.isEmpty()) {
            guardrails.add("Leave all " + labeledUnresolved.size() + " [UNRESOLVED] decision(s) configurable / explicitly blocked pending client approval.");
        }
        guardrails.add("Preserve server-side validation, CORS restrictions, and environment-only secrets (zero hardcoded credentials).");
        guardrails.add(GeneratedPromptSafetySupport.PASSIVE_PROMPT_GUARDRAIL);
        for (String boundary : toolProfile.doNotAssumeCapabilities()) {
            guardrails.add(boundary);
        }
        for (Map.Entry<TechGuidanceCategory, String> entry : blueprint.architecture().layerTechnologies().entrySet()) {
            if (entry.getValue().contains("Unselected")) {
                guardrails.add(entry.getKey() + " layer is unselected — do not hardcode proprietary lock-in without developer confirmation.");
            }
        }
        return List.copyOf(guardrails);
    }

    private List<String> collectConstraints(BriefAnalysisResponse brief) {
        Set<String> constraints = new LinkedHashSet<>();
        if (brief.draftBrief() != null && brief.draftBrief().constraints() != null) {
            for (String c : brief.draftBrief().constraints()) {
                if (hasText(c) && !c.trim().toLowerCase(Locale.ROOT).startsWith("to be confirmed")) {
                    constraints.add(c.trim());
                }
            }
        }
        for (Requirement req : positiveConfirmedRequirements(brief)) {
            if (ExtractionCategory.CONSTRAINTS.label().equals(ExtractionCategory.normalize(req.category()))) {
                constraints.add(req.description().trim());
            }
        }
        return List.copyOf(constraints);
    }

    private List<Requirement> positiveConfirmedRequirements(BriefAnalysisResponse brief) {
        List<Requirement> positive = new ArrayList<>();
        for (Requirement req : safeList(brief.confirmedRequirements())) {
            if (req != null && hasText(req.description()) && !EvidenceMatcher.hasNegativePolarity(req.description())) {
                positive.add(req);
            }
        }
        return positive;
    }

    private String describeMode(PromptTargetMode mode) {
        return switch (mode) {
            case MASTER, FULL_MVP -> "MASTER — Implement confirmed frontend, backend, security, and test suites end-to-end.";
            case PHASE_WISE, PHASED_PLAN -> "PHASE_WISE — Deliver confirmed Phase 1 core modules first and isolate open decision gates cleanly.";
            case BACKEND_API -> "BACKEND_API — Focus on confirmed REST APIs, DTO validation, domain rules, and server tests.";
            case FRONTEND_UI -> "FRONTEND_UI — Focus on responsive UI components, typed API calls, and Vitest coverage.";
            case TEST_PLAN -> "TEST_PLAN — Focus on automated regression tests covering validation, security, and confirmed workflows.";
        };
    }

    private String describeExperienceGuidance(ExperienceLevel level) {
        return switch (level) {
            case BEGINNER -> "BEGINNER — Explain each file change clearly, keep folder layout simple, avoid premature abstractions, and include exact run/test commands.";
            case INTERMEDIATE -> "INTERMEDIATE — Follow clean modular monolith structure, strong input validation, and focused automated test suites.";
            case EXPERIENCED -> "EXPERIENCED — Enforce concise idiomatic patterns, strict API contracts, and minimal ceremony without speculative over-engineering.";
        };
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
