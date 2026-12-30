package com.briefready.analysis;

import com.briefready.ai.AiProviderException;
import com.briefready.ai.DeterministicPaymentGuidanceSupport;
import com.briefready.ai.DeterministicTechGuidanceSupport;
import com.briefready.ai.DeterministicTechnologyExplanationSupport;
import com.briefready.ai.TechGuidanceAiProvider;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechnologyAlternative;
import com.briefready.api.brief.dto.TechnologyExplanation;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Stateless service orchestrating project-specific technology recommendations while enforcing
 * constraints on complexity, budget, timeline, experience level, {@code outOfScope} exclusions,
 * suitable alternatives, and strict separation from client requirements.
 */
@Service
public class TechGuidanceService {

    private final TechGuidanceAiProvider techGuidanceAiProvider;

    public TechGuidanceService(TechGuidanceAiProvider techGuidanceAiProvider) {
        this.techGuidanceAiProvider = techGuidanceAiProvider;
    }

    public TechGuidanceResponse recommend(TechGuidanceRequest request) {
        if (request == null || request.briefAnalysis() == null || request.developerPreferences() == null) {
            throw new AiProviderException("TechGuidanceRequest, briefAnalysis, and developerPreferences must not be null", false);
        }

        TimelineConsistencySupport.TimelineResolution timelineResolution =
                TimelineConsistencySupport.resolve(request.briefAnalysis(), request.developerPreferences());
        TechGuidanceRequest effectiveRequest = new TechGuidanceRequest(
                request.briefAnalysis(),
                timelineResolution.effectivePreferences()
        );

        TechGuidanceResponse raw = techGuidanceAiProvider.recommend(effectiveRequest);
        if (raw == null) {
            throw new AiProviderException("AI provider returned empty technical guidance", false);
        }

        return applyGuardrails(effectiveRequest, raw, timelineResolution);
    }

    private TechGuidanceResponse applyGuardrails(
            TechGuidanceRequest request,
            TechGuidanceResponse raw,
            TimelineConsistencySupport.TimelineResolution timelineResolution
    ) {
        BriefAnalysisResponse brief = request.briefAnalysis();
        DeveloperPreferences prefs = request.developerPreferences();
        boolean constrained = DeterministicTechGuidanceSupport.isConstrainedContext(prefs);
        List<String> confirmedRefs = DeterministicTechGuidanceSupport.collectConfirmedReferences(brief);

        Map<TechGuidanceCategory, CategoryRecommendation> byCategory = new EnumMap<>(TechGuidanceCategory.class);
        for (CategoryRecommendation candidate : safeList(raw.recommendations())) {
            if (candidate != null && candidate.category() != null && !byCategory.containsKey(candidate.category())) {
                byCategory.put(candidate.category(), sanitizeRecommendation(candidate, brief, prefs, constrained, confirmedRefs));
            }
        }

        List<CategoryRecommendation> ordered = new ArrayList<>(TechGuidanceCategory.values().length);
        for (TechGuidanceCategory category : TechGuidanceCategory.values()) {
            CategoryRecommendation rec = byCategory.get(category);
            if (rec == null) {
                rec = DeterministicTechGuidanceSupport.buildRecommendationForCategory(category, brief, prefs, confirmedRefs);
            }
            ordered.add(rec);
        }

        Set<String> avoided = new LinkedHashSet<>(DeterministicTechGuidanceSupport.buildGlobalAvoidedList(brief, prefs, constrained));
        for (String extra : safeList(raw.unnecessaryTechnologiesAvoided())) {
            if (extra != null && !extra.isBlank()) {
                avoided.add(extra.trim());
            }
        }

        Set<String> blockers = new LinkedHashSet<>(DeterministicTechGuidanceSupport.collectUnresolvedBlockers(brief));
        if (timelineResolution.conflictingUserSelection()) {
            blockers.add(timelineResolution.conflictMessage() + " " + timelineResolution.approvalRequirementNote());
        }
        for (String extra : safeList(raw.unresolvedBriefBlockers())) {
            if (extra != null && !extra.isBlank()) {
                blockers.add(extra.trim());
            }
        }

        String overview = (raw.architectureOverview() == null || raw.architectureOverview().isBlank()
                || (constrained && DeterministicTechGuidanceSupport.containsUnnecessaryHeavyTech(raw.architectureOverview())))
                ? DeterministicTechGuidanceSupport.buildFallbackResponse(request).architectureOverview()
                : raw.architectureOverview().trim();

        List<CategoryRecommendation> finalRecommendations = List.copyOf(ordered);
        List<TechnologyExplanation> explanations = DeterministicTechnologyExplanationSupport.explainAll(
                brief,
                prefs,
                finalRecommendations
        );
        PaymentGuidance paymentGuidance = DeterministicPaymentGuidanceSupport.isPaymentRelatedProject(brief, prefs)
                ? DeterministicPaymentGuidanceSupport.buildGuidance(brief, prefs)
                : null;

        return new TechGuidanceResponse(
                DeterministicTechGuidanceSupport.ADVISORY_DISCLAIMER,
                overview,
                finalRecommendations,
                List.copyOf(avoided),
                List.copyOf(blockers),
                explanations,
                paymentGuidance
        );
    }

    private CategoryRecommendation sanitizeRecommendation(
            CategoryRecommendation candidate,
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            boolean constrained,
            List<String> confirmedRefs
    ) {
        if ((constrained && DeterministicTechGuidanceSupport.containsUnnecessaryHeavyTech(candidate.recommendedChoice()))
                || violatesOutOfScope(candidate.recommendedChoice(), brief)) {
            return DeterministicTechGuidanceSupport.buildRecommendationForCategory(
                    candidate.category(), brief, prefs, confirmedRefs
            );
        }

        List<TechnologyAlternative> safeAlternatives = new ArrayList<>();
        for (TechnologyAlternative alt : safeList(candidate.alternatives())) {
            if (alt == null || alt.name() == null || alt.name().isBlank()) {
                continue;
            }
            if ((constrained && DeterministicTechGuidanceSupport.containsUnnecessaryHeavyTech(alt.name()))
                    || violatesOutOfScope(alt.name(), brief)) {
                continue;
            }
            String when = (alt.whenToChoose() == null || alt.whenToChoose().isBlank())
                    ? "Alternative fit depending on team familiarity."
                    : alt.whenToChoose().trim();
            safeAlternatives.add(new TechnologyAlternative(alt.name().trim(), when));
        }

        if (safeAlternatives.isEmpty()) {
            CategoryRecommendation fallback = DeterministicTechGuidanceSupport.buildRecommendationForCategory(
                    candidate.category(), brief, prefs, confirmedRefs
            );
            safeAlternatives.addAll(fallback.alternatives());
        }

        List<String> avoided = new ArrayList<>();
        for (String item : safeList(candidate.avoidedTechnologies())) {
            if (item != null && !item.isBlank()) {
                avoided.add(item.trim());
            }
        }
        if (avoided.isEmpty()) {
            CategoryRecommendation fallback = DeterministicTechGuidanceSupport.buildRecommendationForCategory(
                    candidate.category(), brief, prefs, confirmedRefs
            );
            avoided.addAll(fallback.avoidedTechnologies());
        }

        List<String> refs = new ArrayList<>();
        for (String ref : safeList(candidate.groundedBriefReferences())) {
            if (ref != null && !ref.isBlank()) {
                refs.add(ref.trim());
            }
        }
        if (refs.isEmpty()) {
            refs.addAll(confirmedRefs);
        }

        return new CategoryRecommendation(
                candidate.category(),
                candidate.recommendedChoice().trim(),
                candidate.rationale().trim(),
                List.copyOf(safeAlternatives),
                List.copyOf(avoided),
                List.copyOf(refs)
        );
    }

    private boolean violatesOutOfScope(String techName, BriefAnalysisResponse brief) {
        if (techName == null || brief.draftBrief() == null || brief.draftBrief().outOfScope() == null) {
            return false;
        }
        String lowerTech = techName.toLowerCase(Locale.ROOT);
        for (String excluded : brief.draftBrief().outOfScope()) {
            if (excluded == null || excluded.isBlank()) {
                continue;
            }
            String lowerExcl = excluded.toLowerCase(Locale.ROOT);
            if ((lowerExcl.contains("mobile") || lowerExcl.contains("ios") || lowerExcl.contains("android"))
                    && (lowerTech.contains("react native") || lowerTech.contains("flutter") || lowerTech.contains("swift") || lowerTech.contains("kotlin"))) {
                return true;
            }
            if ((lowerExcl.contains("payment") || lowerExcl.contains("e-commerce"))
                    && (lowerTech.contains("stripe") || lowerTech.contains("paypal") || lowerTech.contains("razorpay"))) {
                return true;
            }
        }
        return false;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
