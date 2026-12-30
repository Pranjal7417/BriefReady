package com.briefready.analysis;

import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.PromptReadinessStatus;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import com.briefready.api.brief.dto.UserApprovedTechDecision;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Evaluates whether generated AI coding prompts represent a {@link PromptReadinessStatus#DRAFT_PREVIEW}
 * or {@link PromptReadinessStatus#DEVELOPMENT_READY} deliverable, and maps critical blockers and
 * pending technology stack approvals to the exact implementation phases they block.
 */
final class PromptReadinessAssessor {

    private PromptReadinessAssessor() {
    }

    record PromptReadinessEvaluation(
            PromptReadinessStatus status,
            boolean draftPreview,
            List<String> criticalBlockers,
            List<String> pendingStackApprovals,
            Map<String, List<String>> phaseBlockers,
            String summary
    ) {
        List<String> blockersForPhase(String phaseId) {
            return phaseBlockers.getOrDefault(phaseId, List.of());
        }
    }

    static PromptReadinessEvaluation assess(
            BriefAnalysisResponse brief,
            DevelopmentBlueprintResponse blueprint,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        List<String> criticalBlockers = new ArrayList<>();
        Set<String> seenCriticalKeys = new LinkedHashSet<>();
        Set<String> seenTopicKeys = new LinkedHashSet<>();

        List<String> pendingStackApprovals = new ArrayList<>();
        Map<TechGuidanceCategory, String> pendingByTechCategory = new EnumMap<>(TechGuidanceCategory.class);

        Map<String, List<String>> phaseBlockers = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) {
            phaseBlockers.put("PHASE-" + i, new ArrayList<>());
        }

        // 1. Collect pending required stack approvals from blueprint architecture
        for (UserApprovedTechDecision unapproved : safeList(blueprint.architecture().unapprovedTechnicalSelections())) {
            if (unapproved == null) {
                continue;
            }
            String tech = GeneratedPromptSafetySupport.sanitizeInlineFragment(unapproved.selectedTechnology());
            String label = GeneratedPromptSafetySupport.sanitizeInlineFragment(unapproved.decisionStatusLabel());
            String entry = unapproved.category().name() + ": " + tech + " (" + label + ")";
            pendingStackApprovals.add(entry);
            pendingByTechCategory.put(unapproved.category(), "Pending stack approval — " + entry);
        }

        for (TechGuidanceCategory cat : TechGuidanceCategory.values()) {
            String value = blueprint.architecture().layerTechnologies().get(cat);
            boolean hasApproved = safeList(blueprint.architecture().approvedTechnicalDecisions())
                    .stream()
                    .anyMatch(d -> d != null && d.category() == cat && d.userApproved());
            boolean hasPending = pendingByTechCategory.containsKey(cat);
            if (!hasApproved && !hasPending && (value == null || value.startsWith("Unselected"))) {
                String entry = cat.name() + ": No technology selected or approved";
                pendingStackApprovals.add(entry);
                pendingByTechCategory.put(cat, "Missing stack selection — " + entry);
            }
        }

        for (Map.Entry<TechGuidanceCategory, String> techPending : pendingByTechCategory.entrySet()) {
            for (String phaseId : phasesAffectedByTechCategory(techPending.getKey())) {
                addUnique(phaseBlockers.get(phaseId), techPending.getValue());
            }
        }

        // 2. Timeline conflict between confirmed brief duration and user override
        if (timelineResolution != null && timelineResolution.conflictingUserSelection()) {
            String msg = GeneratedPromptSafetySupport.sanitizeInlineFragment(timelineResolution.conflictMessage());
            addCriticalBlocker(criticalBlockers, seenCriticalKeys, "TIMELINE-CONFLICT", msg);
            for (String phaseId : List.of("PHASE-3", "PHASE-4", "PHASE-5")) {
                addUnique(phaseBlockers.get(phaseId), "Timeline conflict: " + msg);
            }
        }

        // 3. Explicit client brief contradictions
        for (Contradiction conflict : safeList(brief.contradictions())) {
            if (conflict == null || !hasText(conflict.description())) {
                continue;
            }
            String clean = GeneratedPromptSafetySupport.sanitizeInlineFragment(conflict.description());
            String id = hasText(conflict.id()) ? conflict.id().trim() : "CONFLICT";
            if (addCriticalBlocker(criticalBlockers, seenCriticalKeys, id, "Conflict [" + id + "]: " + clean)) {
                for (String phaseId : phasesAffectedByTopic("Conflict", clean, true)) {
                    addUnique(phaseBlockers.get(phaseId), "Resolve conflict (" + id + "): " + clean);
                }
            }
        }

        // 4. High-priority unresolved decisions in blueprint
        for (UnresolvedBlueprintDecision decision : safeList(blueprint.unresolvedDecisions())) {
            if (decision == null || decision.priority() != QuestionPriority.HIGH || !hasText(decision.description())) {
                continue;
            }
            String sourceId = decision.sourceId() == null ? "" : decision.sourceId().trim();
            if (sourceId.startsWith("TECH-")
                    || "TIMELINE-CONFLICT".equalsIgnoreCase(sourceId)
                    || sourceId.startsWith("DEL-")) {
                continue;
            }
            String cleanDesc = GeneratedPromptSafetySupport.sanitizeInlineFragment(decision.description());
            String cleanCat = GeneratedPromptSafetySupport.sanitizeInlineFragment(decision.category());
            String semanticTopic = SemanticDeduplicationSupport.unresolvedSemanticKey(cleanDesc);
            if (!semanticTopic.isEmpty() && !seenTopicKeys.add(semanticTopic)) {
                continue;
            }
            String label = cleanCat + ": " + cleanDesc;
            if (addCriticalBlocker(criticalBlockers, seenCriticalKeys, cleanDesc, label)) {
                boolean coreMissing = sourceId.equals("READINESS-SCOPE")
                        || ("Project Type".equalsIgnoreCase(cleanCat) && sourceId.startsWith("REQ-"));
                for (String phaseId : phasesAffectedByTopic(cleanCat, cleanDesc, coreMissing)) {
                    addUnique(phaseBlockers.get(phaseId), "Critical blocker [" + cleanCat + "]: " + cleanDesc);
                }
            }
        }

        // 5. High-priority clarification questions not already captured above
        for (ClarificationQuestion question : safeList(brief.clarificationQuestions())) {
            if (question == null || question.priority() != QuestionPriority.HIGH || !hasText(question.question())) {
                continue;
            }
            String cleanQ = GeneratedPromptSafetySupport.sanitizeInlineFragment(question.question());
            if (isQuestionCoveredByExistingTopics(cleanQ, seenTopicKeys)) {
                continue;
            }
            String questionTopic = SemanticDeduplicationSupport.unresolvedSemanticKey(cleanQ);
            if (!questionTopic.isEmpty()) {
                seenTopicKeys.add(questionTopic);
            }
            if (addCriticalBlocker(criticalBlockers, seenCriticalKeys, cleanQ, "Clarification required: " + cleanQ)) {
                for (String phaseId : phasesAffectedByTopic("Clarification", cleanQ, false)) {
                    addUnique(phaseBlockers.get(phaseId), "Critical clarification: " + cleanQ);
                }
            }
        }

        // 6. Core MISSING readiness dimensions if not already surfaced
        ReadinessAssessment readiness = brief.readinessAssessment();
        if (readiness != null) {
            checkMissingReadinessDimension("Scope", readiness.scope(), readiness.reasonFor("scope"),
                    criticalBlockers, seenCriticalKeys, phaseBlockers, List.of("PHASE-1", "PHASE-2", "PHASE-3", "PHASE-4", "PHASE-5"));
            checkMissingReadinessDimension("Deliverables", readiness.deliverables(), readiness.reasonFor("deliverables"),
                    criticalBlockers, seenCriticalKeys, phaseBlockers, List.of("PHASE-2", "PHASE-3", "PHASE-4", "PHASE-5"));
            checkMissingReadinessDimension("Timeline", readiness.timeline(), readiness.reasonFor("timeline"),
                    criticalBlockers, seenCriticalKeys, phaseBlockers, List.of("PHASE-3", "PHASE-4", "PHASE-5"));
            checkMissingReadinessDimension("Acceptance Criteria", readiness.acceptanceCriteria(), readiness.reasonFor("acceptanceCriteria"),
                    criticalBlockers, seenCriticalKeys, phaseBlockers, List.of("PHASE-5"));
        }

        boolean draftPreview = !criticalBlockers.isEmpty() || !pendingStackApprovals.isEmpty();
        PromptReadinessStatus status = draftPreview
                ? PromptReadinessStatus.DRAFT_PREVIEW
                : PromptReadinessStatus.DEVELOPMENT_READY;

        Map<String, List<String>> immutablePhaseBlockers = new LinkedHashMap<>();
        long blockedPhaseCount = 0;
        for (Map.Entry<String, List<String>> entry : phaseBlockers.entrySet()) {
            List<String> copy = List.copyOf(entry.getValue());
            if (!copy.isEmpty()) {
                blockedPhaseCount++;
            }
            immutablePhaseBlockers.put(entry.getKey(), copy);
        }

        String summary = buildSummary(status, criticalBlockers.size(), pendingStackApprovals.size(), blockedPhaseCount);
        return new PromptReadinessEvaluation(
                status,
                draftPreview,
                List.copyOf(criticalBlockers),
                List.copyOf(pendingStackApprovals),
                Map.copyOf(immutablePhaseBlockers),
                summary
        );
    }

    private static void checkMissingReadinessDimension(
            String label,
            ReadinessStatus status,
            String reason,
            List<String> criticalBlockers,
            Set<String> seenKeys,
            Map<String, List<String>> phaseBlockers,
            List<String> targetPhases
    ) {
        if (status != ReadinessStatus.MISSING) {
            return;
        }
        String text = hasText(reason)
                ? GeneratedPromptSafetySupport.sanitizeInlineFragment(reason)
                : label + " readiness is MISSING";
        boolean alreadyCaptured = criticalBlockers.stream()
                .anyMatch(existing -> existing.toLowerCase(Locale.ROOT).startsWith(label.toLowerCase(Locale.ROOT) + ":"));
        if (!alreadyCaptured && addCriticalBlocker(criticalBlockers, seenKeys, "MISSING-" + label, label + ": " + text)) {
            for (String phaseId : targetPhases) {
                addUnique(phaseBlockers.get(phaseId), label + " missing: " + text);
            }
        }
    }

    private static List<String> phasesAffectedByTechCategory(TechGuidanceCategory category) {
        return switch (category) {
            case FRONTEND -> List.of("PHASE-1", "PHASE-4");
            case BACKEND -> List.of("PHASE-1", "PHASE-2", "PHASE-3");
            case DATABASE, SECURITY -> List.of("PHASE-2", "PHASE-3");
            case TESTING, DEPLOYMENT -> List.of("PHASE-5");
        };
    }

    private static List<String> phasesAffectedByTopic(String category, String description, boolean includeSkeleton) {
        String combined = (category + " " + description).toLowerCase(Locale.ROOT);
        Set<String> phases = new LinkedHashSet<>();
        if (includeSkeleton || combined.contains("project type") || combined.contains("core platform")) {
            phases.add("PHASE-1");
        }
        if (combined.contains("payment") || combined.contains("checkout") || combined.contains("gateway")
                || combined.contains("billing") || combined.contains("data") || combined.contains("database")
                || combined.contains("auth") || combined.contains("security") || combined.contains("privacy")
                || combined.contains("constraint")) {
            phases.add("PHASE-2");
            phases.add("PHASE-3");
            phases.add("PHASE-4");
        }
        if (combined.contains("scope") || combined.contains("feature") || combined.contains("deliverable")
                || combined.contains("workflow") || combined.contains("role") || combined.contains("responsib")) {
            phases.add("PHASE-3");
            phases.add("PHASE-4");
        }
        if (combined.contains("timeline") || combined.contains("date") || combined.contains("deadline")
                || combined.contains("launch") || combined.contains("schedule")) {
            phases.add("PHASE-3");
            phases.add("PHASE-4");
        }
        if (combined.contains("design") || combined.contains("ui") || combined.contains("ux")
                || combined.contains("content") || combined.contains("page") || combined.contains("screen")) {
            phases.add("PHASE-4");
        }
        // Any high-priority implementation blocker gates acceptance & release verification in Phase 5,
        // and fallback implementation phases if no narrower topic matched.
        if (phases.isEmpty()) {
            phases.add("PHASE-3");
            phases.add("PHASE-4");
        }
        phases.add("PHASE-5");
        return List.copyOf(phases);
    }

    private static String buildSummary(
            PromptReadinessStatus status,
            int criticalCount,
            int pendingTechCount,
            long blockedPhaseCount
    ) {
        if (status == PromptReadinessStatus.DEVELOPMENT_READY) {
            return "Development-Ready: All critical decisions are resolved and all required technology stack choices are approved.";
        }
        List<String> parts = new ArrayList<>();
        if (criticalCount > 0) {
            parts.add(criticalCount + " critical decision blocker(s)");
        }
        if (pendingTechCount > 0) {
            parts.add(pendingTechCount + " pending stack approval(s)");
        }
        String joined = String.join(" and ", parts);
        if (blockedPhaseCount > 0) {
            return "Draft Preview Only — " + joined + " block " + blockedPhaseCount + " implementation phase(s). Resolve blockers before full build.";
        }
        return "Draft Preview Only — " + joined + " remain open. Resolve before full build.";
    }

    private static boolean addCriticalBlocker(
            List<String> target,
            Set<String> seenKeys,
            String keySeed,
            String displayText
    ) {
        String normalized = keySeed == null ? "" : keySeed.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty() || !seenKeys.add(normalized)) {
            return false;
        }
        target.add(displayText);
        return true;
    }

    private static void addUnique(List<String> list, String value) {
        if (list != null && hasText(value) && !list.contains(value)) {
            list.add(value);
        }
    }

    private static boolean isQuestionCoveredByExistingTopics(String cleanQuestion, Set<String> seenTopicKeys) {
        if (seenTopicKeys.isEmpty()) {
            return false;
        }
        String questionTopic = SemanticDeduplicationSupport.unresolvedSemanticKey(cleanQuestion);
        if (questionTopic.isEmpty()) {
            return false;
        }
        if (seenTopicKeys.contains(questionTopic)) {
            return true;
        }
        Set<String> qTokens = new LinkedHashSet<>(Arrays.asList(questionTopic.split("\\s+")));
        for (String existingTopic : seenTopicKeys) {
            if (existingTopic.isEmpty()) {
                continue;
            }
            String[] existingTokens = existingTopic.split("\\s+");
            int overlap = 0;
            for (String token : existingTokens) {
                if (token.length() >= 3 && qTokens.contains(token)) {
                    overlap++;
                }
            }
            if (existingTokens.length <= 2 && overlap == existingTokens.length && overlap > 0) {
                return true;
            }
            if (overlap >= 2) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
