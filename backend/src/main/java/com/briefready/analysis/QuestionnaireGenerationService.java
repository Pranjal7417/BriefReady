package com.briefready.analysis;

import com.briefready.ai.AiProviderException;
import com.briefready.ai.ConditionalFollowUpSupport;
import com.briefready.ai.DeterministicQuestionnaireSupport;
import com.briefready.ai.QuestionnaireAiProvider;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Stateless service generating project-specific interactive questionnaires from {@code UNCLEAR}
 * and {@code MISSING} items, active conflicts, and conditional follow-ups from {@code projectType}
 * and {@code previousAnswers}, while suppressing confirmed facts, irrelevant topics, duplicate
 * prompts, and skipped decisions, and preserving verified source evidence.
 */
@Service
public class QuestionnaireGenerationService {

    private static final int MIN_REQUEST_LENGTH = BriefAnalysisService.MIN_REQUEST_LENGTH;
    private static final int MAX_REQUEST_LENGTH = BriefAnalysisService.MAX_REQUEST_LENGTH;
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "what", "which", "should",
            "would", "could", "have", "into", "about", "your", "when", "does", "need", "will",
            "must", "are", "you", "they", "been", "being", "than", "then", "also", "only",
            "include", "included", "build", "project", "client", "request"
    );

    private final QuestionnaireAiProvider questionnaireAiProvider;

    public QuestionnaireGenerationService(QuestionnaireAiProvider questionnaireAiProvider) {
        this.questionnaireAiProvider = questionnaireAiProvider;
    }

    public QuestionnaireGenerationResponse generate(QuestionnaireGenerationRequest request) {
        if (request == null || request.originalRequest() == null || request.originalRequest().isBlank()) {
            throw new AiProviderException("QuestionnaireGenerationRequest and originalRequest must not be blank", false);
        }

        String originalRequest = request.originalRequest();
        if (originalRequest.length() < MIN_REQUEST_LENGTH || originalRequest.length() > MAX_REQUEST_LENGTH) {
            throw new AiProviderException(
                    "Client request length must be between " + MIN_REQUEST_LENGTH + " and " + MAX_REQUEST_LENGTH + " characters",
                    false
            );
        }

        List<Requirement> confirmed = safeList(request.confirmedRequirements());
        List<Requirement> unclear = safeList(request.unclearRequirements());
        List<Requirement> missing = safeList(request.missingDecisions());
        List<Contradiction> contradictions = safeList(request.contradictions());

        List<EvidenceItem> preservedEvidence = EvidenceValidator.validateAndLinkEvidence(
                originalRequest,
                safeList(request.evidence()),
                confirmed,
                unclear
        );

        boolean hasConditionalInputs = ConditionalFollowUpSupport.isConditionalRound(request);
        if (unclear.isEmpty() && missing.isEmpty() && contradictions.isEmpty() && !hasConditionalInputs) {
            return new QuestionnaireGenerationResponse(
                    originalRequest,
                    new Questionnaire("QNR-1", "Project Clarification Questionnaire", List.of()),
                    preservedEvidence
            );
        }

        Questionnaire rawQuestionnaire = questionnaireAiProvider.generate(request);
        if (rawQuestionnaire == null) {
            throw new AiProviderException("AI provider returned an empty questionnaire", false);
        }

        Questionnaire grounded = buildGroundedQuestionnaire(
                request,
                originalRequest,
                confirmed,
                unclear,
                missing,
                contradictions,
                rawQuestionnaire
        );

        return new QuestionnaireGenerationResponse(originalRequest, grounded, preservedEvidence);
    }

    private Questionnaire buildGroundedQuestionnaire(
            QuestionnaireGenerationRequest request,
            String originalRequest,
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Requirement> missing,
            List<Contradiction> contradictions,
            Questionnaire rawQuestionnaire
    ) {
        Map<String, Requirement> unclearById = indexRequirements(unclear);
        Map<String, Requirement> missingById = indexRequirements(missing);
        Map<String, Contradiction> contradictionById = new LinkedHashMap<>();
        for (Contradiction contradiction : contradictions) {
            if (contradiction != null && contradiction.id() != null && !contradiction.id().isBlank()) {
                contradictionById.put(contradiction.id().trim(), contradiction);
            }
        }

        String resolvedProjectType = ConditionalFollowUpSupport.resolveProjectType(request);
        Set<String> confirmedOnlyTokens = buildConfirmedOnlyTokens(confirmed, unclear, missing);

        List<QuestionnaireQuestion> accepted = new ArrayList<>();
        Set<String> coveredTargetIds = new LinkedHashSet<>();
        Set<String> seenPrompts = new LinkedHashSet<>();
        Set<String> coveredTopics = new LinkedHashSet<>();

        for (QuestionnaireQuestion candidate : safeList(rawQuestionnaire.questions())) {
            if (candidate == null || candidate.question() == null || candidate.question().isBlank()) {
                continue;
            }

            if (ConditionalFollowUpSupport.isExcludedIrrelevantQuestion(candidate, request, resolvedProjectType)) {
                continue;
            }

            if (ConditionalFollowUpSupport.isAddressedOrSkipped(candidate, request)) {
                continue;
            }

            List<String> validTargetIds = filterValidTargetIds(
                    candidate.relatedRequirementIds(),
                    unclearById,
                    missingById,
                    contradictionById,
                    request
            );
            if (validTargetIds.isEmpty()) {
                continue;
            }

            if (questionsConfirmedFactInsteadOfTarget(
                    candidate.question(),
                    validTargetIds,
                    confirmedOnlyTokens,
                    unclearById,
                    missingById,
                    contradictionById
            )) {
                continue;
            }

            String normalizedPrompt = EvidenceMatcher.normalizeText(candidate.question());
            if (normalizedPrompt.isEmpty() || !seenPrompts.add(normalizedPrompt)) {
                continue;
            }

            String topicKey = ConditionalFollowUpSupport.topicKey(candidate);
            if (!topicKey.isEmpty() && !coveredTopics.add(topicKey)) {
                continue;
            }

            QuestionnaireQuestion sanitized = sanitizeQuestion(
                    accepted.size() + 1,
                    candidate,
                    validTargetIds,
                    originalRequest,
                    request,
                    resolvedProjectType,
                    unclearById,
                    missingById,
                    contradictionById
            );
            accepted.add(sanitized);
            coveredTargetIds.addAll(validTargetIds);
        }

        appendUncoveredFallbacks(
                request,
                resolvedProjectType,
                unclear,
                missing,
                contradictions,
                coveredTargetIds,
                seenPrompts,
                coveredTopics,
                accepted
        );

        accepted.sort(Comparator.comparingInt(q -> priorityRank(q.priority())));

        List<QuestionnaireQuestion> renumbered = new ArrayList<>(accepted.size());
        for (int i = 0; i < accepted.size(); i++) {
            QuestionnaireQuestion q = accepted.get(i);
            renumbered.add(new QuestionnaireQuestion(
                    "Q-" + (i + 1),
                    q.question(),
                    q.reason(),
                    q.priority(),
                    q.dimension(),
                    q.inputType(),
                    q.options(),
                    q.relatedRequirementIds(),
                    q.allowCustomAnswer(),
                    q.allowNotSure(),
                    q.allowSkip(),
                    q.placeholder(),
                    q.unit(),
                    q.paymentGuidance()
            ));
        }

        String title = (rawQuestionnaire.title() == null || rawQuestionnaire.title().isBlank())
                ? "Project Clarification Questionnaire"
                : rawQuestionnaire.title().trim();
        String id = (rawQuestionnaire.id() == null || rawQuestionnaire.id().isBlank())
                ? "QNR-1"
                : rawQuestionnaire.id().trim();

        return new Questionnaire(id, title, List.copyOf(renumbered));
    }

    private QuestionnaireQuestion sanitizeQuestion(
            int index,
            QuestionnaireQuestion raw,
            List<String> validTargetIds,
            String originalRequest,
            QuestionnaireGenerationRequest request,
            String resolvedProjectType,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById
    ) {
        QuestionInputType inputType = raw.inputType() != null ? raw.inputType() : QuestionInputType.TEXT;
        List<QuestionOption> options = sanitizeOptions(raw.options());
        if ((inputType == QuestionInputType.SINGLE_CHOICE || inputType == QuestionInputType.MULTIPLE_CHOICE)
                && options.isEmpty()) {
            inputType = QuestionInputType.TEXT;
        } else if (inputType != QuestionInputType.SINGLE_CHOICE && inputType != QuestionInputType.MULTIPLE_CHOICE) {
            options = List.of();
        }

        QuestionPriority priority = resolvePriority(raw.priority(), validTargetIds, unclearById, missingById, contradictionById);
        String dimension = (raw.dimension() == null || raw.dimension().isBlank())
                ? inferDimensionFromTargets(validTargetIds, unclearById, missingById, contradictionById)
                : raw.dimension().trim();

        String reason = ensureSourceEvidenceInReason(
                raw.reason(),
                validTargetIds,
                originalRequest,
                unclearById,
                missingById,
                contradictionById
        );

        com.briefready.api.brief.dto.PaymentGuidance attachedPaymentGuidance =
                isPaymentGatewayQuestion(raw, validTargetIds)
                        ? com.briefready.ai.DeterministicPaymentGuidanceSupport.buildGuidanceForQuestionnaire(request, resolvedProjectType)
                        : null;

        return new QuestionnaireQuestion(
                "Q-" + index,
                raw.question().trim(),
                reason,
                priority,
                dimension,
                inputType,
                options,
                validTargetIds,
                raw.allowCustomAnswer() || inputType == QuestionInputType.SINGLE_CHOICE || inputType == QuestionInputType.MULTIPLE_CHOICE,
                true,
                priority != QuestionPriority.HIGH || raw.allowSkip(),
                cleanOptional(raw.placeholder(), 200),
                inputType == QuestionInputType.NUMBER ? cleanOptional(raw.unit(), 40) : null,
                attachedPaymentGuidance
        );
    }

    private boolean isPaymentGatewayQuestion(QuestionnaireQuestion question, List<String> targetIds) {
        if (targetIds != null && targetIds.contains(ConditionalFollowUpSupport.CTX_PAYMENT_METHODS)) {
            return true;
        }
        String topic = ConditionalFollowUpSupport.topicKey(question);
        return topic.contains("payment_methods");
    }

    private void appendUncoveredFallbacks(
            QuestionnaireGenerationRequest request,
            String resolvedProjectType,
            List<Requirement> unclear,
            List<Requirement> missing,
            List<Contradiction> contradictions,
            Set<String> coveredTargetIds,
            Set<String> seenPrompts,
            Set<String> coveredTopics,
            List<QuestionnaireQuestion> accepted
    ) {
        for (Contradiction contradiction : contradictions) {
            if (contradiction == null || contradiction.id() == null || coveredTargetIds.contains(contradiction.id())) {
                continue;
            }
            QuestionnaireQuestion fallback = DeterministicQuestionnaireSupport.buildForContradiction(accepted.size() + 1, contradiction);
            addFallbackIfRelevant(fallback, request, resolvedProjectType, coveredTargetIds, seenPrompts, coveredTopics, accepted);
        }
        for (Requirement item : unclear) {
            if (item == null || item.id() == null || coveredTargetIds.contains(item.id())
                    || ConditionalFollowUpSupport.isRequirementAddressedOrSkipped(item, request.previousAnswers())) {
                continue;
            }
            QuestionnaireQuestion fallback = DeterministicQuestionnaireSupport.buildForGap(accepted.size() + 1, item, true);
            addFallbackIfRelevant(fallback, request, resolvedProjectType, coveredTargetIds, seenPrompts, coveredTopics, accepted);
        }
        for (Requirement item : missing) {
            if (item == null || item.id() == null || coveredTargetIds.contains(item.id())
                    || ConditionalFollowUpSupport.isRequirementAddressedOrSkipped(item, request.previousAnswers())) {
                continue;
            }
            QuestionnaireQuestion fallback = DeterministicQuestionnaireSupport.buildForGap(accepted.size() + 1, item, false);
            addFallbackIfRelevant(fallback, request, resolvedProjectType, coveredTargetIds, seenPrompts, coveredTopics, accepted);
        }

        List<QuestionnaireQuestion> conditional = ConditionalFollowUpSupport.buildConditionalFollowUps(
                request,
                resolvedProjectType,
                coveredTopics,
                coveredTargetIds,
                accepted.size() + 1
        );
        for (QuestionnaireQuestion followUp : conditional) {
            if (seenPrompts.add(EvidenceMatcher.normalizeText(followUp.question()))) {
                accepted.add(followUp);
                coveredTargetIds.addAll(followUp.relatedRequirementIds());
            }
        }
    }

    private void addFallbackIfRelevant(
            QuestionnaireQuestion fallback,
            QuestionnaireGenerationRequest request,
            String resolvedProjectType,
            Set<String> coveredTargetIds,
            Set<String> seenPrompts,
            Set<String> coveredTopics,
            List<QuestionnaireQuestion> accepted
    ) {
        if (ConditionalFollowUpSupport.isExcludedIrrelevantQuestion(fallback, request, resolvedProjectType)
                || ConditionalFollowUpSupport.isAddressedOrSkipped(fallback, request)) {
            return;
        }
        String topicKey = ConditionalFollowUpSupport.topicKey(fallback);
        if (!topicKey.isEmpty() && !coveredTopics.add(topicKey)) {
            return;
        }
        if (seenPrompts.add(EvidenceMatcher.normalizeText(fallback.question()))) {
            accepted.add(fallback);
            coveredTargetIds.addAll(fallback.relatedRequirementIds());
        }
    }

    private List<String> filterValidTargetIds(
            List<String> candidateIds,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById,
            QuestionnaireGenerationRequest request
    ) {
        Set<String> previousAnswerIds = new LinkedHashSet<>();
        for (QuestionnaireAnswer answer : safeList(request.previousAnswers())) {
            if (answer != null && answer.questionId() != null) {
                previousAnswerIds.add("ANS-" + answer.questionId().trim());
            }
        }
        boolean allowFollowUpContext = ConditionalFollowUpSupport.isConditionalRound(request);

        List<String> valid = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String id : safeList(candidateIds)) {
            if (id == null || id.isBlank()) {
                continue;
            }
            String trimmed = id.trim();
            boolean knownGap = unclearById.containsKey(trimmed)
                    || missingById.containsKey(trimmed)
                    || contradictionById.containsKey(trimmed);
            boolean validFollowUp = allowFollowUpContext
                    && (ConditionalFollowUpSupport.isFollowUpContextId(trimmed) || previousAnswerIds.contains(trimmed));
            if ((knownGap || validFollowUp) && seen.add(trimmed)) {
                valid.add(trimmed);
            }
        }
        return List.copyOf(valid);
    }

    private boolean questionsConfirmedFactInsteadOfTarget(
            String questionText,
            List<String> targetIds,
            Set<String> confirmedOnlyTokens,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById
    ) {
        if (confirmedOnlyTokens.isEmpty()) {
            return false;
        }
        for (String id : targetIds) {
            if (ConditionalFollowUpSupport.isFollowUpContextId(id)) {
                return false;
            }
        }
        Set<String> questionTokens = extractMeaningfulTokens(questionText);
        Set<String> targetTokens = new LinkedHashSet<>();
        for (String targetId : targetIds) {
            Requirement req = unclearById.getOrDefault(targetId, missingById.get(targetId));
            if (req != null) {
                targetTokens.addAll(extractMeaningfulTokens(req.description()));
                targetTokens.addAll(extractMeaningfulTokens(req.evidence()));
            }
            Contradiction con = contradictionById.get(targetId);
            if (con != null) {
                targetTokens.addAll(extractMeaningfulTokens(con.description()));
                for (String stmt : safeList(con.conflictingStatements())) {
                    targetTokens.addAll(extractMeaningfulTokens(stmt));
                }
            }
        }

        boolean mentionsTargetToken = questionTokens.stream().anyMatch(targetTokens::contains);
        long confirmedOverlap = questionTokens.stream()
                .filter(confirmedOnlyTokens::contains)
                .count();

        return !mentionsTargetToken && confirmedOverlap >= 1;
    }

    private Set<String> buildConfirmedOnlyTokens(
            List<Requirement> confirmed,
            List<Requirement> unclear,
            List<Requirement> missing
    ) {
        Set<String> confirmedTokens = new LinkedHashSet<>();
        for (Requirement req : confirmed) {
            if (req != null) {
                confirmedTokens.addAll(extractMeaningfulTokens(req.description()));
                confirmedTokens.addAll(extractMeaningfulTokens(req.evidence()));
            }
        }
        Set<String> unresolvedTokens = new LinkedHashSet<>();
        for (Requirement req : unclear) {
            if (req != null) {
                unresolvedTokens.addAll(extractMeaningfulTokens(req.description()));
                unresolvedTokens.addAll(extractMeaningfulTokens(req.evidence()));
            }
        }
        for (Requirement req : missing) {
            if (req != null) {
                unresolvedTokens.addAll(extractMeaningfulTokens(req.description()));
            }
        }
        confirmedTokens.removeAll(unresolvedTokens);
        return confirmedTokens;
    }

    private Set<String> extractMeaningfulTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        for (String token : EvidenceMatcher.normalizeText(text).split("\\s+")) {
            if (token.length() >= 3 && !STOP_WORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private String ensureSourceEvidenceInReason(
            String rawReason,
            List<String> validTargetIds,
            String originalRequest,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById
    ) {
        String base = rawReason == null ? "" : rawReason.trim().replaceAll("\\s+", " ");
        for (String id : validTargetIds) {
            Requirement unclear = unclearById.get(id);
            if (unclear != null && unclear.evidence() != null && !unclear.evidence().isBlank()
                    && EvidenceMatcher.containsEvidence(originalRequest, unclear.evidence())) {
                String quote = unclear.evidence().trim();
                if (base.isEmpty()) {
                    return DeterministicQuestionnaireSupport.buildSimpleReason(unclear, true);
                }
                if (!base.toLowerCase(Locale.ROOT).contains(quote.toLowerCase(Locale.ROOT))) {
                    return "From your note (\"" + quote + "\"): " + base;
                }
                return base;
            }
        }
        if (!base.isEmpty()) {
            return base;
        }
        for (String id : validTargetIds) {
            if (missingById.containsKey(id)) {
                return DeterministicQuestionnaireSupport.buildSimpleReason(missingById.get(id), false);
            }
            if (contradictionById.containsKey(id)) {
                return contradictionById.get(id).description();
            }
        }
        return "Needed to clarify an unresolved detail before kickoff.";
    }

    private QuestionPriority resolvePriority(
            QuestionPriority rawPriority,
            List<String> targetIds,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById
    ) {
        QuestionPriority best = rawPriority != null ? rawPriority : QuestionPriority.MEDIUM;
        for (String id : targetIds) {
            if (contradictionById.containsKey(id)) {
                return QuestionPriority.HIGH;
            }
            Requirement unclear = unclearById.get(id);
            if (unclear != null) {
                QuestionPriority inferred = DeterministicQuestionnaireSupport.inferPriority(unclear, true);
                if (priorityRank(inferred) < priorityRank(best)) {
                    best = inferred;
                }
            }
            Requirement missing = missingById.get(id);
            if (missing != null) {
                QuestionPriority inferred = DeterministicQuestionnaireSupport.inferPriority(missing, false);
                if (priorityRank(inferred) < priorityRank(best)) {
                    best = inferred;
                }
            }
        }
        return best;
    }

    private String inferDimensionFromTargets(
            List<String> targetIds,
            Map<String, Requirement> unclearById,
            Map<String, Requirement> missingById,
            Map<String, Contradiction> contradictionById
    ) {
        for (String id : targetIds) {
            if (contradictionById.containsKey(id)) {
                return DeterministicQuestionnaireSupport.inferDimension(contradictionById.get(id).description(), "scope");
            }
            Requirement req = unclearById.getOrDefault(id, missingById.get(id));
            if (req != null) {
                return DeterministicQuestionnaireSupport.inferDimension(req.category() + " " + req.description(), "scope");
            }
        }
        return "scope";
    }

    private List<QuestionOption> sanitizeOptions(List<QuestionOption> rawOptions) {
        List<QuestionOption> sanitized = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        int idx = 1;
        for (QuestionOption option : safeList(rawOptions)) {
            if (option == null || option.label() == null || option.label().isBlank()) {
                continue;
            }
            String optionId = (option.id() == null || option.id().isBlank())
                    ? "OPT-" + idx
                    : option.id().trim();
            if (!seenIds.add(optionId)) {
                optionId = "OPT-" + idx + "-" + seenIds.size();
                seenIds.add(optionId);
            }
            sanitized.add(new QuestionOption(
                    optionId,
                    option.label().trim(),
                    cleanOptional(option.description(), 500)
            ));
            idx++;
        }
        return List.copyOf(sanitized);
    }

    private Map<String, Requirement> indexRequirements(List<Requirement> requirements) {
        Map<String, Requirement> map = new LinkedHashMap<>();
        for (Requirement req : requirements) {
            if (req != null && req.id() != null && !req.id().isBlank()) {
                map.put(req.id().trim(), req);
            }
        }
        return map;
    }

    private int priorityRank(QuestionPriority priority) {
        return switch (priority) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
        };
    }

    private String cleanOptional(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen).trim();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
