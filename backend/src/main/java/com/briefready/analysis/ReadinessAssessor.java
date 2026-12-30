package com.briefready.analysis;

import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessScoreSummary;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Computes transparent, deterministic {@link ReadinessAssessment} statuses and visible reasons
 * across all six project dimensions: Scope, Deliverables, Timeline, Responsibilities, Constraints,
 * and Acceptance Criteria.
 */
final class ReadinessAssessor {

    private static final Set<String> SCOPE_CATEGORIES = Set.of(
            ExtractionCategory.PROJECT_TYPE.label(),
            ExtractionCategory.FEATURES.label(),
            ExtractionCategory.CONTENT_REQUIREMENTS.label()
    );

    private ReadinessAssessor() {
    }

    static ReadinessAssessment assess(
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            List<Deliverable> deliverablesChecklist,
            List<Contradiction> contradictions
    ) {
        Map<String, String> reasons = new LinkedHashMap<>();

        DimensionResult scope = assessDimension(
                "Scope",
                SCOPE_CATEGORIES,
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                0,
                0,
                countContradictionsMatching(contradictions, "scope", "feature", "integration")
        );
        reasons.put("scope", scope.reason());

        Set<String> confirmedDeliverableKeys = new LinkedHashSet<>();
        for (Requirement req : safeList(confirmedRequirements)) {
            if (req != null && ExtractionCategory.DELIVERABLES.label().equals(ExtractionCategory.normalize(req.category()))) {
                String key = SemanticDeduplicationSupport.semanticKey(req.description());
                if (!key.isEmpty()) {
                    confirmedDeliverableKeys.add(key);
                }
            }
        }
        for (Deliverable del : safeList(deliverablesChecklist)) {
            if (del != null && del.confirmed()) {
                String key = SemanticDeduplicationSupport.semanticKey(del.description());
                confirmedDeliverableKeys.add(key.isEmpty() ? EvidenceMatcher.normalizeText(del.description()) : key);
            }
        }
        int confirmedDeliverableCount = confirmedDeliverableKeys.size();
        int unconfirmedGroundedDeliverableCount = (int) safeList(deliverablesChecklist).stream()
                .filter(d -> d != null && !d.confirmed() && d.source() != null && !d.source().isBlank())
                .map(d -> {
                    String k = SemanticDeduplicationSupport.unresolvedSemanticKey(d.description());
                    return k.isEmpty() ? EvidenceMatcher.normalizeText(d.description()) : k;
                })
                .distinct()
                .count();
        DimensionResult deliverables = assessDimension(
                "Deliverables",
                Set.of(),
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                confirmedDeliverableCount,
                unconfirmedGroundedDeliverableCount,
                countContradictionsMatching(contradictions, "deliverable")
        );
        reasons.put("deliverables", deliverables.reason());

        DimensionResult timeline = assessDimension(
                "Timeline",
                Set.of(ExtractionCategory.DATES_DEADLINES.label()),
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                0,
                0,
                countContradictionsMatching(contradictions, "deadline", "timeline", "date", "schedule")
        );
        reasons.put("timeline", timeline.reason());

        DimensionResult responsibilities = assessDimension(
                "Responsibilities",
                Set.of(ExtractionCategory.RESPONSIBILITIES.label()),
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                0,
                0,
                countContradictionsMatching(contradictions, "responsibility", "ownership")
        );
        reasons.put("responsibilities", responsibilities.reason());

        DimensionResult constraints = assessDimension(
                "Constraints",
                Set.of(ExtractionCategory.CONSTRAINTS.label()),
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                0,
                0,
                countContradictionsMatching(contradictions, "constraint", "integration")
        );
        reasons.put("constraints", constraints.reason());

        DimensionResult acceptanceCriteria = assessDimension(
                "Acceptance Criteria",
                Set.of(ExtractionCategory.ACCEPTANCE_CRITERIA.label()),
                confirmedRequirements,
                unclearRequirements,
                missingDecisions,
                0,
                0,
                countContradictionsMatching(contradictions, "acceptance", "sign-off", "sign off")
        );
        reasons.put("acceptanceCriteria", acceptanceCriteria.reason());

        return new ReadinessAssessment(
                scope.status(),
                deliverables.status(),
                timeline.status(),
                responsibilities.status(),
                constraints.status(),
                acceptanceCriteria.status(),
                reasons
        );
    }

    static ReadinessScoreSummary summarize(ReadinessAssessment readiness) {
        Map<String, ReadinessStatus> statuses = new LinkedHashMap<>();
        statuses.put("scope", readiness.scope());
        statuses.put("deliverables", readiness.deliverables());
        statuses.put("timeline", readiness.timeline());
        statuses.put("responsibilities", readiness.responsibilities());
        statuses.put("constraints", readiness.constraints());
        statuses.put("acceptanceCriteria", readiness.acceptanceCriteria());

        int ready = 0;
        int clarify = 0;
        int missing = 0;
        for (ReadinessStatus status : statuses.values()) {
            if (status == ReadinessStatus.READY) {
                ready++;
            } else if (status == ReadinessStatus.NEEDS_CLARIFICATION) {
                clarify++;
            } else {
                missing++;
            }
        }
        int total = statuses.size();
        int scorePercent = (int) Math.round(((ready * 1.0 + clarify * 0.5) / total) * 100.0);
        return new ReadinessScoreSummary(
                ready,
                clarify,
                missing,
                total,
                scorePercent,
                "((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100",
                statuses
        );
    }

    private static DimensionResult assessDimension(
            String dimensionLabel,
            Set<String> categories,
            List<Requirement> confirmedRequirements,
            List<Requirement> unclearRequirements,
            List<Requirement> missingDecisions,
            int additionalConfirmedCount,
            int additionalUnclearCount,
            int contradictionCount
    ) {
        long confirmedCount = countMatching(confirmedRequirements, categories) + additionalConfirmedCount;
        long unclearCount = countMatching(unclearRequirements, categories) + additionalUnclearCount;
        long missingCount = countMatching(missingDecisions,
                categories.isEmpty() ? Set.of(ExtractionCategory.DELIVERABLES.label()) : categories);

        if (contradictionCount > 0 || unclearCount > 0) {
            String reason = buildNeedsClarificationReason(
                    dimensionLabel,
                    confirmedCount,
                    unclearCount,
                    missingCount,
                    contradictionCount
            );
            return new DimensionResult(ReadinessStatus.NEEDS_CLARIFICATION, reason);
        }

        if (confirmedCount > 0 && missingCount > 0) {
            String reason = dimensionLabel + " is partially defined (" + confirmedCount
                    + " confirmed item(s)), but " + missingCount
                    + " missing decision(s) still require client confirmation.";
            return new DimensionResult(ReadinessStatus.NEEDS_CLARIFICATION, reason);
        }

        if (confirmedCount > 0) {
            String reason = dimensionLabel + " is ready with " + confirmedCount
                    + " evidence-confirmed item(s) and zero unresolved ambiguities or missing decisions.";
            return new DimensionResult(ReadinessStatus.READY, reason);
        }

        if (missingCount > 0) {
            String reason = dimensionLabel + " is missing: " + missingCount
                    + " required decision(s) were omitted from the client request.";
            return new DimensionResult(ReadinessStatus.MISSING, reason);
        }

        String reason = dimensionLabel + " is missing: no confirmed or unclear "
                + dimensionLabel.toLowerCase() + " details were found in the client request.";
        return new DimensionResult(ReadinessStatus.MISSING, reason);
    }

    private static String buildNeedsClarificationReason(
            String dimensionLabel,
            long confirmedCount,
            long unclearCount,
            long missingCount,
            int contradictionCount
    ) {
        if (contradictionCount > 0) {
            return dimensionLabel + " needs clarification due to " + contradictionCount
                    + " detected contradiction(s) and " + unclearCount
                    + " unclear item(s) (" + confirmedCount + " confirmed, " + missingCount + " missing).";
        }
        if (confirmedCount > 0) {
            return dimensionLabel + " needs clarification: " + confirmedCount
                    + " confirmed item(s) preserved, while " + unclearCount
                    + " unclear item(s) remain unresolved (" + missingCount + " missing).";
        }
        return dimensionLabel + " needs clarification: " + unclearCount
                + " unclear item(s) remain ambiguous or unverified ("
                + confirmedCount + " confirmed, " + missingCount + " missing).";
    }

    private static int countContradictionsMatching(List<Contradiction> contradictions, String... keywords) {
        int count = 0;
        for (Contradiction contradiction : safeList(contradictions)) {
            String desc = EvidenceMatcher.normalizeText(contradiction.description());
            for (String keyword : keywords) {
                if (desc.contains(keyword)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static long countMatching(List<Requirement> items, Set<String> categories) {
        return safeList(items).stream()
                .filter(req -> req.category() != null && categories.contains(ExtractionCategory.normalize(req.category())))
                .count();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    private record DimensionResult(ReadinessStatus status, String reason) {
    }
}
