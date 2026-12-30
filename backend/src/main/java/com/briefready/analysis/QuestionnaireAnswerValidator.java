package com.briefready.analysis;

import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.AnswerValidationError;
import com.briefready.api.brief.dto.DecisionProvenance;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.QuestionnaireValidationRequest;
import com.briefready.api.brief.dto.QuestionnaireValidationResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.ValidatedAnswerDecision;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates {@link QuestionnaireSubmission} answers against the generated {@link Questionnaire}
 * and classifies outcomes into five strictly separated provenance categories:
 * original client-confirmed facts, user/developer-provided decisions, client-approved decisions,
 * AI recommendations, and unresolved decisions.
 */
@Service
public class QuestionnaireAnswerValidator {

    public QuestionnaireValidationResponse validate(QuestionnaireValidationRequest request) {
        if (request == null || request.questionnaire() == null || request.submission() == null) {
            throw new IllegalArgumentException("QuestionnaireValidationRequest, questionnaire, and submission must not be null");
        }

        Questionnaire questionnaire = request.questionnaire();
        QuestionnaireSubmission submission = request.submission();

        List<Requirement> originalClientConfirmed = filterOriginalConfirmed(request.originalConfirmedRequirements());
        Map<String, QuestionnaireQuestion> questionsById = indexQuestions(questionnaire.questions());

        List<AnswerValidationError> errors = new ArrayList<>();
        List<ValidatedAnswerDecision> userProvidedDecisions = new ArrayList<>();
        List<ValidatedAnswerDecision> clientApprovedDecisions = new ArrayList<>();
        List<ValidatedAnswerDecision> aiRecommendations = new ArrayList<>();
        List<ValidatedAnswerDecision> unresolvedDecisions = new ArrayList<>();

        Set<String> seenQuestionIds = new LinkedHashSet<>();

        for (QuestionnaireAnswer answer : safeList(submission.answers())) {
            if (answer == null) {
                errors.add(new AnswerValidationError("UNKNOWN", "NULL_ANSWER", "Submitted answer entry must not be null."));
                continue;
            }

            String qId = answer.questionId() == null ? "UNKNOWN" : answer.questionId().trim();
            if (!seenQuestionIds.add(qId)) {
                errors.add(new AnswerValidationError(qId, "DUPLICATE_ANSWER", "Multiple answers were submitted for question " + qId + "."));
                continue;
            }

            QuestionnaireQuestion question = questionsById.get(qId);
            if (question == null) {
                errors.add(new AnswerValidationError(qId, "UNKNOWN_QUESTION", "Question " + qId + " does not exist in this questionnaire."));
                continue;
            }

            List<AnswerValidationError> itemErrors = validateSingleAnswer(question, answer);
            if (!itemErrors.isEmpty()) {
                errors.addAll(itemErrors);
                if (hasApprovalViolation(itemErrors)) {
                    unresolvedDecisions.add(new ValidatedAnswerDecision(
                            question.id(),
                            question.inputType(),
                            AnswerStatus.NOT_SURE,
                            DecisionProvenance.UNRESOLVED,
                            "Pending genuine client sign-off (developer/AI or unresolved selection cannot be client-approved)",
                            question.relatedRequirementIds(),
                            true
                    ));
                }
                continue;
            }

            ValidatedAnswerDecision decision = classifyValidAnswer(question, answer);
            switch (decision.provenance()) {
                case USER_PROVIDED -> userProvidedDecisions.add(decision);
                case CLIENT_APPROVED -> clientApprovedDecisions.add(decision);
                case AI_RECOMMENDED -> aiRecommendations.add(decision);
                case UNRESOLVED -> unresolvedDecisions.add(decision);
                case CLIENT_CONFIRMED_ORIGINAL -> { }
            }
        }

        for (QuestionnaireQuestion question : safeList(questionnaire.questions())) {
            if (question != null && !seenQuestionIds.contains(question.id())) {
                unresolvedDecisions.add(new ValidatedAnswerDecision(
                        question.id(),
                        question.inputType(),
                        AnswerStatus.SKIPPED,
                        DecisionProvenance.UNRESOLVED,
                        "To be confirmed (not yet answered)",
                        question.relatedRequirementIds(),
                        true
                ));
            }
        }

        return new QuestionnaireValidationResponse(
                errors.isEmpty(),
                List.copyOf(errors),
                originalClientConfirmed,
                List.copyOf(userProvidedDecisions),
                List.copyOf(clientApprovedDecisions),
                List.copyOf(aiRecommendations),
                List.copyOf(unresolvedDecisions)
        );
    }

    private List<AnswerValidationError> validateSingleAnswer(QuestionnaireQuestion question, QuestionnaireAnswer answer) {
        List<AnswerValidationError> itemErrors = new ArrayList<>();
        String qId = question.id();

        if (answer.inputType() != question.inputType()) {
            itemErrors.add(new AnswerValidationError(
                    qId,
                    "INPUT_TYPE_MISMATCH",
                    "Expected inputType " + question.inputType() + " but received " + answer.inputType() + "."
            ));
            return itemErrors;
        }

        if (answer.clientApproved()) {
            if (answer.status() != AnswerStatus.ANSWERED) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "UNRESOLVED_CANNOT_BE_CLIENT_APPROVED",
                        "Skipped or not-sure answers cannot be marked client-approved."
                ));
            } else if (answer.respondentRole() == DecisionRespondentRole.AI) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "AI_RECOMMENDATION_CANNOT_BE_CLIENT_APPROVED",
                        "AI recommendations cannot be marked client-approved without explicit client sign-off."
                ));
            } else if (answer.respondentRole() != DecisionRespondentRole.CLIENT) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "DEVELOPER_SELECTION_CANNOT_BE_CLIENT_APPROVED",
                        "Developer or internal team selections cannot be marked client-approved."
                ));
            }
        }

        boolean hasOptions = answer.selectedOptionIds() != null && !answer.selectedOptionIds().isEmpty();
        boolean hasText = hasText(answer.textValue());
        boolean hasNumber = answer.numberValue() != null;
        boolean hasDate = answer.dateValue() != null;
        boolean hasCustom = hasText(answer.customAnswer());

        if (answer.status() == AnswerStatus.NOT_SURE) {
            if (!question.allowNotSure()) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "NOT_SURE_NOT_ALLOWED",
                        "This question requires an answer or custom input; \"Not sure\" is disabled."
                ));
            }
            if (hasOptions || hasText || hasNumber || hasDate || hasCustom) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "CONFLICTING_ANSWER_VALUE",
                        "Not-sure answers must not carry concrete option or scalar values."
                ));
            }
            return itemErrors;
        }

        if (answer.status() == AnswerStatus.SKIPPED) {
            if (!question.allowSkip()) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "SKIP_NOT_ALLOWED",
                        "This high-priority question cannot be skipped."
                ));
            }
            if (hasOptions || hasText || hasNumber || hasDate || hasCustom) {
                itemErrors.add(new AnswerValidationError(
                        qId,
                        "CONFLICTING_ANSWER_VALUE",
                        "Skipped answers must not carry concrete option or scalar values."
                ));
            }
            return itemErrors;
        }

        if (hasCustom && !question.allowCustomAnswer()) {
            itemErrors.add(new AnswerValidationError(
                    qId,
                    "CUSTOM_ANSWER_NOT_ALLOWED",
                    "Custom answers are not enabled for question " + qId + "."
            ));
        }

        Map<String, QuestionOption> optionsById = indexOptions(question.options());
        if (hasOptions) {
            for (String selectedId : answer.selectedOptionIds()) {
                if (selectedId == null || !optionsById.containsKey(selectedId.trim())) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "INVALID_OPTION_ID",
                            "Selected option \"" + selectedId + "\" is not valid for question " + qId + "."
                    ));
                }
            }
        }

        switch (question.inputType()) {
            case SINGLE_CHOICE -> {
                if (answer.selectedOptionIds().size() > 1) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MULTIPLE_SELECTIONS_NOT_ALLOWED",
                            "Single-choice question " + qId + " allows only one selected option."
                    ));
                } else if (hasOptions && hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_ANSWER_VALUE",
                            "Provide either a single selected option or a custom answer, not both."
                    ));
                } else if (!hasOptions && !hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MISSING_ANSWER_VALUE",
                            "Single-choice question " + qId + " requires a selected option or custom answer."
                    ));
                }
                if (hasText || hasNumber || hasDate) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_TYPE_FIELDS",
                            "Choice questions must not populate text, number, or date fields."
                    ));
                }
            }
            case MULTIPLE_CHOICE -> {
                if (!hasOptions && !hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MISSING_ANSWER_VALUE",
                            "Multiple-choice question " + qId + " requires at least one option or custom answer."
                    ));
                }
                if (hasText || hasNumber || hasDate) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_TYPE_FIELDS",
                            "Choice questions must not populate text, number, or date fields."
                    ));
                }
            }
            case TEXT -> {
                if (!hasText && !hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MISSING_ANSWER_VALUE",
                            "Text question " + qId + " requires a non-blank text answer."
                    ));
                }
                if (hasOptions || hasNumber || hasDate) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_TYPE_FIELDS",
                            "Text questions must not include choice options, numbers, or dates."
                    ));
                }
            }
            case NUMBER -> {
                if (!hasNumber && !hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MISSING_ANSWER_VALUE",
                            "Numeric question " + qId + " requires a number value or allowed custom answer."
                    ));
                } else if (hasNumber && answer.numberValue().compareTo(BigDecimal.ZERO) < 0) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "INVALID_NUMBER_VALUE",
                            "Numeric value for question " + qId + " must not be negative."
                    ));
                }
                if (hasOptions || hasText || hasDate) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_TYPE_FIELDS",
                            "Numeric questions must not include options, textValue, or dateValue."
                    ));
                }
            }
            case DATE -> {
                if (!hasDate && !hasCustom) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "MISSING_ANSWER_VALUE",
                            "Date question " + qId + " requires a valid date or allowed custom answer."
                    ));
                }
                if (hasOptions || hasText || hasNumber) {
                    itemErrors.add(new AnswerValidationError(
                            qId,
                            "CONFLICTING_TYPE_FIELDS",
                            "Date questions must not include options, textValue, or numberValue."
                    ));
                }
            }
        }

        return itemErrors;
    }

    private ValidatedAnswerDecision classifyValidAnswer(QuestionnaireQuestion question, QuestionnaireAnswer answer) {
        if (answer.status() != AnswerStatus.ANSWERED) {
            String note = hasText(answer.note()) ? " (" + answer.note().trim() + ")" : "";
            return new ValidatedAnswerDecision(
                    question.id(),
                    question.inputType(),
                    answer.status(),
                    DecisionProvenance.UNRESOLVED,
                    "To be confirmed" + note,
                    question.relatedRequirementIds(),
                    true
            );
        }

        String summary = formatResolvedSummary(question, answer);

        // Developer and team-user selections are strictly USER_PROVIDED and NEVER client-approved.
        if (answer.respondentRole() == DecisionRespondentRole.AI) {
            return new ValidatedAnswerDecision(
                    question.id(),
                    question.inputType(),
                    answer.status(),
                    DecisionProvenance.AI_RECOMMENDED,
                    summary,
                    question.relatedRequirementIds(),
                    true
            );
        }

        if (answer.respondentRole() == DecisionRespondentRole.CLIENT && answer.clientApproved()) {
            return new ValidatedAnswerDecision(
                    question.id(),
                    question.inputType(),
                    answer.status(),
                    DecisionProvenance.CLIENT_APPROVED,
                    summary,
                    question.relatedRequirementIds(),
                    false
            );
        }

        return new ValidatedAnswerDecision(
                question.id(),
                question.inputType(),
                answer.status(),
                DecisionProvenance.USER_PROVIDED,
                summary,
                question.relatedRequirementIds(),
                true
        );
    }

    private String formatResolvedSummary(QuestionnaireQuestion question, QuestionnaireAnswer answer) {
        Map<String, QuestionOption> optionsById = indexOptions(question.options());
        List<String> parts = new ArrayList<>();

        for (String optId : safeList(answer.selectedOptionIds())) {
            QuestionOption option = optionsById.get(optId.trim());
            if (option != null) {
                parts.add(option.label());
            }
        }
        if (hasText(answer.textValue())) {
            parts.add(answer.textValue().trim());
        }
        if (answer.numberValue() != null) {
            String unitSuffix = hasText(question.unit()) ? " " + question.unit().trim() : "";
            parts.add(answer.numberValue().stripTrailingZeros().toPlainString() + unitSuffix);
        }
        if (answer.dateValue() != null) {
            parts.add(answer.dateValue().toString());
        }
        if (hasText(answer.customAnswer())) {
            parts.add("Custom: " + answer.customAnswer().trim());
        }

        return parts.isEmpty() ? "To be confirmed" : String.join("; ", parts);
    }

    private boolean hasApprovalViolation(List<AnswerValidationError> errors) {
        return errors.stream().anyMatch(err ->
                "DEVELOPER_SELECTION_CANNOT_BE_CLIENT_APPROVED".equals(err.code())
                        || "AI_RECOMMENDATION_CANNOT_BE_CLIENT_APPROVED".equals(err.code())
                        || "UNRESOLVED_CANNOT_BE_CLIENT_APPROVED".equals(err.code())
        );
    }

    private List<Requirement> filterOriginalConfirmed(List<Requirement> requirements) {
        List<Requirement> confirmed = new ArrayList<>();
        for (Requirement req : safeList(requirements)) {
            if (req != null && req.classification() == RequirementClassification.CONFIRMED) {
                confirmed.add(req);
            }
        }
        return List.copyOf(confirmed);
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

    private Map<String, QuestionOption> indexOptions(List<QuestionOption> options) {
        Map<String, QuestionOption> map = new LinkedHashMap<>();
        for (QuestionOption opt : safeList(options)) {
            if (opt != null && opt.id() != null && !opt.id().isBlank()) {
                map.put(opt.id().trim(), opt);
            }
        }
        return map;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
