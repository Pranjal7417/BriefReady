package com.briefready.analysis;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.DecisionProvenance;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.QuestionnaireValidationResponse;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.ValidatedAnswerDecision;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Stateless service refining an existing {@link BriefAnalysisResponse} from validated
 * {@link QuestionnaireSubmission} answers. Updates requirements, scope, deliverables,
 * timeline, and responsibilities while preserving original confirmed facts and source
 * evidence, keeping skipped/unanswered decisions unresolved, separating developer/user/AI
 * inputs from client-approved decisions, and detecting conflicts introduced by new answers.
 */
@Service
public class BriefRefinementService {

    private static final DateTimeFormatter CONFLICT_DATE_FORMAT = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private static final Pattern EXCLUSION_ANSWER_PATTERN = Pattern.compile(
            "\\b(?:out\\s+of\\s+scope|exclude|do\\s+not\\s+include|skip\\s+for\\s+now|phase\\s+2\\s+only)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DATE_QUESTION_START_PATTERN = Pattern.compile("\\bstart\\b|\\bkickoff\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_QUESTION_END_PATTERN = Pattern.compile("\\bdeadline\\b|\\blaunch\\b|\\bfinish\\b|\\bdue\\b", Pattern.CASE_INSENSITIVE);

    private final QuestionnaireAnswerValidator answerValidator;

    public BriefRefinementService(QuestionnaireAnswerValidator answerValidator) {
        this.answerValidator = answerValidator;
    }

    public RefineBriefResponse refine(RefineBriefRequest request) {
        if (request == null || request.currentBriefAnalysis() == null
                || request.questionnaire() == null || request.submission() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refinement request fields must not be null");
        }

        BriefAnalysisResponse current = request.currentBriefAnalysis();
        Questionnaire questionnaire = request.questionnaire();
        QuestionnaireSubmission submission = request.submission();
        String originalRequest = current.originalRequest();

        QuestionnaireValidationResponse validation = answerValidator.validate(
                new QuestionnaireValidationRequest(
                        questionnaire,
                        submission,
                        safeList(current.confirmedRequirements())
                )
        );
        if (!validation.valid()) {
            String firstError = validation.errors().isEmpty()
                    ? "Submitted questionnaire answers failed validation."
                    : validation.errors().get(0).message();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, firstError);
        }

        ReadinessAssessment readinessBefore = current.readinessAssessment() != null
                ? current.readinessAssessment()
                : ReadinessAssessor.assess(
                        current.confirmedRequirements(),
                        current.unclearRequirements(),
                        current.missingDecisions(),
                        current.deliverables(),
                        current.contradictions()
                );

        Map<String, QuestionnaireQuestion> questionsById = indexQuestions(questionnaire.questions());
        Map<String, QuestionnaireAnswer> answersById = indexAnswers(submission.answers());

        List<Requirement> confirmed = new ArrayList<>(safeList(validation.originalClientConfirmed()));
        Map<String, Requirement> unclearById = indexRequirements(current.unclearRequirements());
        Map<String, Requirement> missingById = indexRequirements(current.missingDecisions());
        List<Contradiction> survivingContradictions = new ArrayList<>(safeList(current.contradictions()));
        List<Deliverable> candidateDeliverables = new ArrayList<>(safeList(current.deliverables()));
        List<String> additionalOutOfScope = new ArrayList<>(
                current.draftBrief() != null ? safeList(current.draftBrief().outOfScope()) : List.of()
        );
        List<String> newlyConfirmedResponsibilities = new ArrayList<>();
        List<String> answerConflictStatements = new ArrayList<>();
        Map<String, String> approvedStatementByQuestionId = new LinkedHashMap<>();
        Map<String, List<String>> approvedRequirementIdsByQuestionId = new LinkedHashMap<>();
        Set<String> resolvedContradictionPairKeys = new LinkedHashSet<>();
        List<String> resolvedQuestionIds = new ArrayList<>();
        List<String> keptUnresolvedQuestionIds = new ArrayList<>();

        int syntheticReqIndex = 1;
        int syntheticDelIndex = 1;

        for (ValidatedAnswerDecision decision : validation.clientApprovedDecisions()) {
            QuestionnaireQuestion question = questionsById.get(decision.questionId());
            QuestionnaireAnswer rawAnswer = answersById.get(decision.questionId());
            if (question == null || rawAnswer == null) {
                continue;
            }
            resolvedQuestionIds.add(decision.questionId());

            String statement = buildStatementFromAnswer(question, rawAnswer, decision.resolvedSummary(), true);
            answerConflictStatements.add(statement);
            approvedStatementByQuestionId.put(decision.questionId(), statement);
            List<String> touchedReqIds = new ArrayList<>();
            approvedRequirementIdsByQuestionId.put(decision.questionId(), touchedReqIds);

            boolean isExclusion = isExclusionDecision(rawAnswer, decision.resolvedSummary());
            if (isExclusion) {
                additionalOutOfScope.add(buildExclusionDescription(question, decision.resolvedSummary()));
            }

            boolean matchedExistingTarget = false;
            for (String targetId : safeList(decision.relatedRequirementIds())) {
                if (targetId.startsWith("CON-")) {
                    for (Contradiction existingCon : survivingContradictions) {
                        if (targetId.equals(existingCon.id())
                                && existingCon.conflictingStatements() != null
                                && existingCon.conflictingStatements().size() >= 2) {
                            resolvedContradictionPairKeys.add(ContradictionDetector.canonicalPairKey(
                                    existingCon.conflictingStatements().get(0),
                                    existingCon.conflictingStatements().get(1)
                            ));
                        }
                    }
                    survivingContradictions.removeIf(c -> targetId.equals(c.id()));
                    String resId = "REQ-RES-" + syntheticReqIndex++;
                    Requirement resolvedConflict = new Requirement(
                            resId,
                            categoryForDimension(question.dimension()),
                            decision.resolvedSummary(),
                            RequirementClassification.CONFIRMED,
                            null,
                            "Client-approved resolution for conflict " + targetId + " via " + decision.questionId() + "."
                    );
                    confirmed.add(resolvedConflict);
                    touchedReqIds.add(resId);
                    matchedExistingTarget = true;
                    continue;
                }

                Requirement targetUnclear = unclearById.remove(targetId);
                Requirement targetMissing = missingById.remove(targetId);
                Requirement target = targetUnclear != null ? targetUnclear : targetMissing;

                if (target != null) {
                    matchedExistingTarget = true;
                    touchedReqIds.add(target.id());
                    String category = ExtractionCategory.normalize(target.category());
                    if (isExclusion) {
                        confirmed.add(new Requirement(
                                target.id(),
                                ExtractionCategory.CONSTRAINTS.label(),
                                "Exclude " + cleanTopic(target.description()),
                                RequirementClassification.CONFIRMED,
                                target.evidence(),
                                "Client-approved exclusion via " + decision.questionId() + ": " + decision.resolvedSummary()
                        ));
                    } else {
                        String updatedDesc = formatConfirmedDescription(category, target, question, rawAnswer, decision.resolvedSummary());
                        confirmed.add(new Requirement(
                                target.id(),
                                category,
                                updatedDesc,
                                RequirementClassification.CONFIRMED,
                                target.evidence(),
                                "Client-approved via " + decision.questionId() + ": " + decision.resolvedSummary()
                        ));
                        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)) {
                            newlyConfirmedResponsibilities.add(updatedDesc);
                        }
                        if (isDeliverableCategory(category)) {
                            syntheticDelIndex = upsertClientApprovedDeliverable(
                                    candidateDeliverables,
                                    updatedDesc,
                                    target.description(),
                                    target.evidence(),
                                    syntheticDelIndex
                            );
                        }
                    }
                }
            }

            if (!matchedExistingTarget && !isExclusion) {
                String category = categoryForDimension(question.dimension());
                String desc = formatConfirmedDescription(category, null, question, rawAnswer, decision.resolvedSummary());
                String clId = "REQ-CL-" + syntheticReqIndex++;
                confirmed.add(new Requirement(
                        clId,
                        category,
                        desc,
                        RequirementClassification.CONFIRMED,
                        null,
                        "Client-approved decision via " + decision.questionId() + ": " + decision.resolvedSummary()
                ));
                touchedReqIds.add(clId);
                if (ExtractionCategory.RESPONSIBILITIES.label().equals(category)) {
                    newlyConfirmedResponsibilities.add(desc);
                }
                if (isDeliverableCategory(category)) {
                    syntheticDelIndex = upsertClientApprovedDeliverable(
                            candidateDeliverables,
                            desc,
                            question.question(),
                            null,
                            syntheticDelIndex
                    );
                }
            }
        }

        // User-provided (developer/team) and AI-recommended selections are preserved as proposals, NEVER client-approved.
        List<ValidatedAnswerDecision> nonApprovedProposals = new ArrayList<>();
        nonApprovedProposals.addAll(validation.userProvidedDecisions());
        nonApprovedProposals.addAll(validation.aiRecommendations());

        for (ValidatedAnswerDecision proposal : nonApprovedProposals) {
            QuestionnaireQuestion question = questionsById.get(proposal.questionId());
            QuestionnaireAnswer rawAnswer = answersById.get(proposal.questionId());
            if (question == null || rawAnswer == null) {
                continue;
            }
            keptUnresolvedQuestionIds.add(proposal.questionId());

            String statement = buildStatementFromAnswer(question, rawAnswer, proposal.resolvedSummary(), false);
            answerConflictStatements.add(statement);

            String originLabel = proposal.provenance() == DecisionProvenance.AI_RECOMMENDED
                    ? "AI recommendation via "
                    : "User-provided via ";
            String category = categoryForDimension(question.dimension());

            boolean matchedTarget = false;
            for (String targetId : safeList(proposal.relatedRequirementIds())) {
                Requirement existing = unclearById.get(targetId);
                if (existing == null) {
                    existing = missingById.remove(targetId);
                }
                if (existing != null) {
                    matchedTarget = true;
                    unclearById.put(
                            targetId,
                            new Requirement(
                                    targetId,
                                    ExtractionCategory.normalize(existing.category()),
                                    existing.description() + " (Proposed: " + proposal.resolvedSummary() + ")",
                                    RequirementClassification.UNCLEAR,
                                    existing.evidence(),
                                    originLabel + proposal.questionId() + " — pending client approval."
                            )
                    );
                }
            }

            if (!matchedTarget) {
                String propId = "REQ-PROP-" + syntheticReqIndex++;
                unclearById.put(
                        propId,
                        new Requirement(
                                propId,
                                category,
                                proposal.resolvedSummary() + " (Pending client approval)",
                                RequirementClassification.UNCLEAR,
                                null,
                                originLabel + proposal.questionId() + " — pending client approval."
                        )
                );
            }

            if (isDeliverableCategory(category)) {
                candidateDeliverables.add(new Deliverable(
                        "DEL-P" + syntheticDelIndex++,
                        proposal.resolvedSummary() + " (Pending client approval)",
                        null,
                        false,
                        true
                ));
            }
        }

        // Track explicitly skipped, NOT_SURE, and omitted answers as unresolved
        for (ValidatedAnswerDecision unresolved : validation.unresolvedDecisions()) {
            keptUnresolvedQuestionIds.add(unresolved.questionId());
        }

        List<Requirement> remainingUnclear = new ArrayList<>(unclearById.values());
        List<Requirement> remainingMissing = new ArrayList<>(missingById.values());

        // Detect conflicts introduced by new answers against original request & existing requirements
        // while preserving remaining unresolved conflicts and suppressing conflicts explicitly resolved above
        String conflictCorpus = buildConflictCorpus(originalRequest, answerConflictStatements);
        ContradictionDetector.DetectionResult conflictResult = ContradictionDetector.detect(
                conflictCorpus,
                confirmed,
                remainingUnclear,
                survivingContradictions,
                resolvedContradictionPairKeys
        );

        // Demote any question whose answer triggered an active conflict — it is NOT genuinely resolved
        Set<String> activeConflictStatements = new LinkedHashSet<>();
        for (Contradiction contradiction : conflictResult.contradictions()) {
            for (String stmt : safeList(contradiction.conflictingStatements())) {
                activeConflictStatements.add(EvidenceMatcher.normalizeText(stmt));
            }
        }
        Set<String> conflictedReqIds = new LinkedHashSet<>();
        List<String> genuinelyResolvedQuestionIds = new ArrayList<>();
        for (String candidateResolvedId : resolvedQuestionIds) {
            String stmt = approvedStatementByQuestionId.get(candidateResolvedId);
            String normStmt = EvidenceMatcher.normalizeText(stmt);
            boolean introducedConflict = !normStmt.isEmpty() && activeConflictStatements.stream()
                    .anyMatch(active -> active.contains(normStmt) || normStmt.contains(active));
            if (introducedConflict) {
                keptUnresolvedQuestionIds.add(candidateResolvedId);
                conflictedReqIds.addAll(approvedRequirementIdsByQuestionId.getOrDefault(candidateResolvedId, List.of()));
            } else {
                genuinelyResolvedQuestionIds.add(candidateResolvedId);
            }
        }

        List<Requirement> reconciledConfirmed = new ArrayList<>();
        List<Requirement> reconciledUnclear = new ArrayList<>(conflictResult.updatedUnclear());
        for (Requirement req : conflictResult.updatedConfirmed()) {
            if (conflictedReqIds.contains(req.id())) {
                reconciledUnclear.add(new Requirement(
                        req.id(),
                        req.category(),
                        req.description(),
                        RequirementClassification.UNCLEAR,
                        req.evidence(),
                        req.explanation() + " (Flagged as UNCLEAR due to newly introduced conflict; client clarification required.)"
                ));
            } else {
                reconciledConfirmed.add(req);
            }
        }
        conflictResult = new ContradictionDetector.DetectionResult(
                conflictResult.contradictions(),
                List.copyOf(reconciledConfirmed),
                List.copyOf(reconciledUnclear)
        );

        SemanticDeduplicationSupport.RequirementDeduplicationResult deduplicatedReqs =
                SemanticDeduplicationSupport.deduplicateRequirements(
                        originalRequest,
                        conflictResult.updatedConfirmed(),
                        conflictResult.updatedUnclear(),
                        remainingMissing
                );

        // Preserve original verified source evidence against verbatim originalRequest
        List<EvidenceItem> preservedEvidence = EvidenceValidator.validateAndLinkEvidence(
                originalRequest,
                safeList(current.evidence()),
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.mergedIdRemap(),
                deduplicatedReqs.preservedEvidenceQuotesById()
        );

        // Rebuild deliverables checklist: preserve verified + client-approved + userAdded (pending) deliverables
        List<Deliverable> mergedChecklist = buildRefinedDeliverables(
                originalRequest,
                candidateDeliverables,
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.missing(),
                validation.clientApprovedDecisions()
        );

        ReadinessAssessment readinessAfter = ReadinessAssessor.assess(
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.missing(),
                mergedChecklist,
                conflictResult.contradictions()
        );

        List<ClarificationQuestion> remainingQuestions = ClarificationQuestionGenerator.generate(
                originalRequest,
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.missing(),
                conflictResult.contradictions(),
                readinessAfter,
                List.of()
        );

        DraftBrief seedBrief = buildSeedBriefWithUpdatedExclusions(current.draftBrief(), additionalOutOfScope);
        DraftBrief baseRefinedBrief = BriefGenerator.generateDraftBrief(
                originalRequest,
                seedBrief,
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.missing(),
                mergedChecklist,
                conflictResult.contradictions(),
                remainingQuestions
        );
        DraftBrief refinedBrief = enrichBriefOverviewAndResponsibilities(
                baseRefinedBrief,
                newlyConfirmedResponsibilities,
                additionalOutOfScope,
                validation
        );

        BriefAnalysisResponse refinedAnalysis = new BriefAnalysisResponse(
                originalRequest,
                deduplicatedReqs.confirmed(),
                deduplicatedReqs.unclear(),
                deduplicatedReqs.missing(),
                preservedEvidence,
                mergedChecklist,
                remainingQuestions,
                refinedBrief,
                conflictResult.contradictions(),
                readinessAfter
        );

        return new RefineBriefResponse(
                refinedAnalysis,
                validation,
                List.copyOf(new LinkedHashSet<>(genuinelyResolvedQuestionIds)),
                List.copyOf(new LinkedHashSet<>(keptUnresolvedQuestionIds)),
                readinessBefore,
                readinessAfter,
                ReadinessAssessor.summarize(readinessBefore),
                ReadinessAssessor.summarize(readinessAfter)
        );
    }

    private List<Deliverable> buildRefinedDeliverables(
            String originalRequest,
            List<Deliverable> candidates,
            List<Requirement> updatedConfirmed,
            List<Requirement> updatedUnclear,
            List<Requirement> remainingMissing,
            List<ValidatedAnswerDecision> clientApprovedDecisions
    ) {
        List<Deliverable> baseChecklist = BriefGenerator.buildDeliverablesChecklist(
                originalRequest,
                candidates,
                updatedConfirmed,
                updatedUnclear,
                remainingMissing
        );

        Set<String> approvedDescriptions = new LinkedHashSet<>();
        for (Deliverable d : candidates) {
            if (d.confirmed() && d.source() == null && !d.userAdded()) {
                approvedDescriptions.add(EvidenceMatcher.normalizeText(d.description()));
            }
        }
        Set<String> resolvedDecisionSummaries = new LinkedHashSet<>();
        for (ValidatedAnswerDecision decision : clientApprovedDecisions) {
            resolvedDecisionSummaries.add(EvidenceMatcher.normalizeText(decision.resolvedSummary()));
        }

        List<Deliverable> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (Deliverable item : baseChecklist) {
            String normDesc = EvidenceMatcher.normalizeText(item.description());
            boolean keepClientApproved = !item.confirmed()
                    && (approvedDescriptions.contains(normDesc) || resolvedDecisionSummaries.contains(normDesc));
            Deliverable finalItem = keepClientApproved
                    ? new Deliverable(item.id(), item.description(), item.source(), true, item.userAdded())
                    : item;
            if (seen.add(normDesc)) {
                result.add(finalItem);
            }
        }

        for (Deliverable d : candidates) {
            if (BriefScopeQualitySupport.isClientResponsibility(null, d.description())) {
                continue;
            }
            String normDesc = EvidenceMatcher.normalizeText(d.description());
            if (d.confirmed() && d.source() == null && !d.userAdded() && seen.add(normDesc)) {
                result.add(d);
            }
        }

        return SemanticDeduplicationSupport.deduplicateDeliverables(originalRequest, result);
    }

    private int upsertClientApprovedDeliverable(
            List<Deliverable> candidateDeliverables,
            String description,
            String resolvedTopicDescription,
            String originalEvidence,
            int nextIndex
    ) {
        String normNew = EvidenceMatcher.normalizeText(description);
        int updatedIdx = -1;
        for (int i = candidateDeliverables.size() - 1; i >= 0; i--) {
            Deliverable existing = candidateDeliverables.get(i);
            String normExisting = EvidenceMatcher.normalizeText(existing.description());
            boolean sourceMatch = originalEvidence != null && existing.source() != null
                    && EvidenceMatcher.normalizeText(originalEvidence).equals(EvidenceMatcher.normalizeText(existing.source()));
            boolean topicMatch = SemanticDeduplicationSupport.areSemanticallyEquivalent(
                    existing.description(),
                    resolvedTopicDescription
            );
            if (normExisting.equals(normNew) || sourceMatch || topicMatch) {
                if (updatedIdx < 0) {
                    candidateDeliverables.set(i, new Deliverable(
                            existing.id(),
                            description,
                            existing.source() != null ? existing.source() : originalEvidence,
                            true,
                            false
                    ));
                    updatedIdx = i;
                } else {
                    Deliverable survivor = candidateDeliverables.get(updatedIdx);
                    candidateDeliverables.set(updatedIdx, new Deliverable(
                            survivor.id(),
                            description,
                            survivor.source() != null ? survivor.source() : existing.source(),
                            true,
                            false
                    ));
                    candidateDeliverables.remove(i);
                    updatedIdx--;
                }
            }
        }
        if (updatedIdx >= 0) {
            return nextIndex;
        }
        candidateDeliverables.add(new Deliverable(
                "DEL-R" + nextIndex,
                description,
                originalEvidence,
                true,
                false
        ));
        return nextIndex + 1;
    }

    private DraftBrief buildSeedBriefWithUpdatedExclusions(DraftBrief currentBrief, List<String> additionalOutOfScope) {
        if (currentBrief == null) {
            return new DraftBrief(
                    "Refined Project Brief",
                    "Updated project brief incorporating verified clarifications.",
                    List.of(),
                    additionalOutOfScope,
                    null,
                    List.of(),
                    List.of()
            );
        }
        Set<String> mergedOutOfScope = new LinkedHashSet<>(safeList(currentBrief.outOfScope()));
        for (String extra : additionalOutOfScope) {
            if (extra != null && !extra.isBlank()) {
                mergedOutOfScope.add(extra.trim());
            }
        }
        return new DraftBrief(
                currentBrief.title(),
                currentBrief.overview(),
                currentBrief.inScope(),
                List.copyOf(mergedOutOfScope),
                currentBrief.timeline(),
                currentBrief.constraints(),
                currentBrief.acceptanceCriteria()
        );
    }

    private DraftBrief enrichBriefOverviewAndResponsibilities(
            DraftBrief brief,
            List<String> confirmedResponsibilities,
            List<String> exclusions,
            QuestionnaireValidationResponse validation
    ) {
        StringBuilder overview = new StringBuilder(brief.overview());
        if (!validation.userProvidedDecisions().isEmpty() || !validation.aiRecommendations().isEmpty()) {
            overview.append(" Pending client sign-off on ")
                    .append(validation.userProvidedDecisions().size() + validation.aiRecommendations().size())
                    .append(" proposed team/AI decision(s).");
        }

        Set<String> mergedResponsibilities = new LinkedHashSet<>();
        for (String existing : safeList(brief.responsibilities())) {
            if (existing != null && !existing.isBlank() && !existing.trim().equalsIgnoreCase(BriefGenerator.TO_BE_CONFIRMED)) {
                mergedResponsibilities.add(existing.trim());
            }
        }
        for (String extra : safeList(confirmedResponsibilities)) {
            if (extra != null && !extra.isBlank()) {
                mergedResponsibilities.add(extra.trim());
            }
        }
        if (mergedResponsibilities.isEmpty()) {
            mergedResponsibilities.add(BriefGenerator.TO_BE_CONFIRMED);
        }

        Set<String> outOfScope = new LinkedHashSet<>(brief.outOfScope());
        for (String exclusion : exclusions) {
            if (exclusion != null && !exclusion.isBlank()) {
                outOfScope.add(exclusion.trim());
            }
        }

        return new DraftBrief(
                brief.title(),
                overview.toString().trim(),
                brief.inScope(),
                List.copyOf(outOfScope),
                brief.timeline(),
                brief.constraints(),
                brief.acceptanceCriteria(),
                List.copyOf(mergedResponsibilities),
                brief.designAndPerformance(),
                brief.openDecisions()
        );
    }

    private String buildConflictCorpus(String originalRequest, List<String> answerStatements) {
        if (answerStatements.isEmpty()) {
            return originalRequest;
        }
        return originalRequest + "\n" + String.join("\n", answerStatements);
    }

    private String buildStatementFromAnswer(
            QuestionnaireQuestion question,
            QuestionnaireAnswer answer,
            String resolvedSummary,
            boolean clientApproved
    ) {
        String actorPrefix = clientApproved ? "Client will " : "User proposed ";
        if (answer.inputType() == QuestionInputType.DATE && answer.dateValue() != null) {
            LocalDate date = answer.dateValue();
            String formattedDate = CONFLICT_DATE_FORMAT.format(date);
            if (DATE_QUESTION_END_PATTERN.matcher(question.question()).find()
                    && !DATE_QUESTION_START_PATTERN.matcher(question.question()).find()) {
                return "Client specified deadline by " + formattedDate + ".";
            }
            return "Client confirmed kickoff start date " + date + ".";
        }

        String lowerSummary = resolvedSummary.toLowerCase(Locale.ROOT);
        if (question.dimension().equalsIgnoreCase("responsibilities")
                || question.question().toLowerCase(Locale.ROOT).contains("host")
                || question.question().toLowerCase(Locale.ROOT).contains("owner")) {
            if (lowerSummary.contains("your team") || lowerSummary.contains("client")) {
                return "Client will manage hosting and ownership.";
            }
            if (lowerSummary.contains("build team") || lowerSummary.contains("vendor")) {
                return "Vendor will manage hosting and setup.";
            }
        }

        return actorPrefix + resolvedSummary + ".";
    }

    private String formatConfirmedDescription(
            String category,
            Requirement target,
            QuestionnaireQuestion question,
            QuestionnaireAnswer answer,
            String resolvedSummary
    ) {
        if (answer.inputType() == QuestionInputType.DATE && answer.dateValue() != null) {
            boolean mentionsStart = target != null && DATE_QUESTION_START_PATTERN.matcher(target.description()).find()
                    || DATE_QUESTION_START_PATTERN.matcher(question.question()).find();
            if (mentionsStart) {
                return "Start date confirmed: " + answer.dateValue();
            }
            return "Target deadline confirmed: by " + CONFLICT_DATE_FORMAT.format(answer.dateValue());
        }
        if (ExtractionCategory.RESPONSIBILITIES.label().equals(category) && target != null) {
            return cleanTopic(target.description()) + ": " + resolvedSummary;
        }
        if ("Design Details".equalsIgnoreCase(category) || question.dimension().equalsIgnoreCase("design")) {
            return "Visual design direction: " + resolvedSummary;
        }
        return resolvedSummary;
    }

    private boolean isExclusionDecision(QuestionnaireAnswer answer, String resolvedSummary) {
        if (safeList(answer.selectedOptionIds()).contains("OPT-EXCLUDE")) {
            return true;
        }
        return EXCLUSION_ANSWER_PATTERN.matcher(resolvedSummary).find();
    }

    private String buildExclusionDescription(QuestionnaireQuestion question, String resolvedSummary) {
        if (resolvedSummary.toLowerCase(Locale.ROOT).contains("out of scope")) {
            return question.question().replaceAll("[?]+$", "").trim() + " — " + resolvedSummary;
        }
        return resolvedSummary;
    }

    private boolean isDeliverableCategory(String category) {
        return ExtractionCategory.DELIVERABLES.label().equals(category)
                || ExtractionCategory.FEATURES.label().equals(category)
                || ExtractionCategory.PROJECT_TYPE.label().equals(category)
                || ExtractionCategory.CONTENT_REQUIREMENTS.label().equals(category);
    }

    private String categoryForDimension(String dimension) {
        if (dimension == null) {
            return ExtractionCategory.FEATURES.label();
        }
        return switch (dimension.trim().toLowerCase(Locale.ROOT)) {
            case "timeline" -> ExtractionCategory.DATES_DEADLINES.label();
            case "deliverables" -> ExtractionCategory.DELIVERABLES.label();
            case "responsibilities" -> ExtractionCategory.RESPONSIBILITIES.label();
            case "constraints" -> ExtractionCategory.CONSTRAINTS.label();
            case "acceptancecriteria" -> ExtractionCategory.ACCEPTANCE_CRITERIA.label();
            case "design" -> "Design Details";
            default -> ExtractionCategory.FEATURES.label();
        };
    }

    private String cleanTopic(String raw) {
        if (raw == null || raw.isBlank()) {
            return "item";
        }
        return raw.trim().replaceAll("[.?]+$", "");
    }

    private Map<String, QuestionnaireQuestion> indexQuestions(List<QuestionnaireQuestion> questions) {
        Map<String, QuestionnaireQuestion> map = new LinkedHashMap<>();
        for (QuestionnaireQuestion q : safeList(questions)) {
            if (q != null && q.id() != null && !q.id().isBlank()) {
                map.put(q.id().trim(), q);
            }
        }
        return map;
    }

    private Map<String, QuestionnaireAnswer> indexAnswers(List<QuestionnaireAnswer> answers) {
        Map<String, QuestionnaireAnswer> map = new LinkedHashMap<>();
        for (QuestionnaireAnswer a : safeList(answers)) {
            if (a != null && a.questionId() != null && !a.questionId().isBlank()) {
                map.put(a.questionId().trim(), a);
            }
        }
        return map;
    }

    private Map<String, Requirement> indexRequirements(List<Requirement> requirements) {
        Map<String, Requirement> map = new LinkedHashMap<>();
        for (Requirement req : safeList(requirements)) {
            if (req != null && req.id() != null && !req.id().isBlank()) {
                map.put(req.id().trim(), req);
            }
        }
        return map;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
