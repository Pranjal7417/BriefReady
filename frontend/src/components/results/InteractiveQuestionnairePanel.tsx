import {
  useEffect,
  useState,
  type Dispatch,
  type SetStateAction,
} from 'react';
import type {
  AnswerStatus,
  AnswerValidationError,
  IntegrationComplexity,
  PaymentGuidance,
  QuestionPriority,
  Questionnaire,
  QuestionnaireAnswer,
  QuestionnaireQuestion,
  QuestionnaireSubmission,
  QuestionnaireValidationResponse,
  RefineBriefResponse,
  Requirement,
  ValidatedAnswerDecision,
} from '../../api/types';
import { Badge, Button, Card } from '../ui';

export interface OpenDecisionQuestionTarget {
  id: string;
  linkedQuestionPrompt?: string | null;
  interactiveTopicKey?: string | null;
  nonce: number;
}

export interface InteractiveQuestionnairePanelProps {
  questionnaire: Questionnaire;
  originalConfirmedRequirements?: Requirement[];
  sessionState?: QuestionnaireUiSessionState;
  onSessionStateChange?: Dispatch<SetStateAction<QuestionnaireUiSessionState>>;
  focusQuestionTarget?: OpenDecisionQuestionTarget | null;
  onAnswersEdited?: () => void;
  isVerifying?: boolean;
  verificationResult?: QuestionnaireValidationResponse | null;
  verificationError?: string | null;
  onVerifyAnswers?: (
    submission: QuestionnaireSubmission,
  ) =>
    | Promise<QuestionnaireValidationResponse | void>
    | QuestionnaireValidationResponse
    | void;
  onApplyRefinement?: (
    submission: QuestionnaireSubmission,
  ) => Promise<void> | void;
  isRefining?: boolean;
  refinementResult?: RefineBriefResponse | null;
  refinementError?: string | null;
  onGenerateFollowUps?: (answers: QuestionnaireAnswer[]) => Promise<void> | void;
  isGeneratingFollowUps?: boolean;
  followUpRound?: number;
  followUpError?: string | null;
  onRegenerate?: () => void;
}

export type DraftStatus = AnswerStatus | 'UNANSWERED';

export interface QuestionDraftState {
  status: DraftStatus;
  selectedOptionIds: string[];
  useCustomScalar: boolean;
  customAnswer: string;
  textValue: string;
  numberInput: string;
  dateValue: string;
  note: string;
  clientApproved: boolean;
}

export interface QuestionnaireUiSessionState {
  drafts: Record<string, QuestionDraftState>;
  currentIndex: number;
  isReviewing: boolean;
}

export const EMPTY_QUESTIONNAIRE_SESSION: QuestionnaireUiSessionState = {
  drafts: {},
  currentIndex: 0,
  isReviewing: false,
};

export const EMPTY_DRAFT: QuestionDraftState = {
  status: 'UNANSWERED',
  selectedOptionIds: [],
  useCustomScalar: false,
  customAnswer: '',
  textValue: '',
  numberInput: '',
  dateValue: '',
  note: '',
  clientApproved: false,
};

function renderPriorityBadge(priority: QuestionPriority) {
  switch (priority) {
    case 'HIGH':
      return <Badge variant="missing" label="High Priority" />;
    case 'MEDIUM':
      return <Badge variant="unclear" label="Medium Priority" />;
    case 'LOW':
      return <Badge variant="info" label="Low Priority" />;
  }
}

function renderComplexityBadge(complexity: IntegrationComplexity) {
  switch (complexity) {
    case 'LOW':
      return <Badge variant="confirmed" label="Low Complexity" />;
    case 'MEDIUM':
      return <Badge variant="unclear" label="Medium Complexity" />;
    case 'HIGH':
      return <Badge variant="missing" label="High Complexity" />;
  }
}

function getSafeHttpsUrl(rawUrl: string | null | undefined): string | null {
  if (!rawUrl) {
    return null;
  }
  try {
    const parsed = new URL(rawUrl.trim());
    return parsed.protocol === 'https:' ? parsed.toString() : null;
  } catch {
    return null;
  }
}

function PaymentGatewayDecisionGuide({
  paymentGuidance,
  selectedOptionIds,
  questionOptions,
  onSelectGatewayOption,
}: {
  paymentGuidance: PaymentGuidance;
  selectedOptionIds: string[];
  questionOptions: QuestionnaireQuestion['options'];
  onSelectGatewayOption?: (optionId: string) => void;
}) {
  return (
    <div
      aria-label="Payment gateway decision comparison"
      className="space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-700"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h4 className="text-sm font-semibold text-slate-900">
            Payment Gateway Guide (Advisory)
          </h4>
          <p className="mt-0.5 text-slate-600">
            {paymentGuidance.applicabilityReason}
          </p>
        </div>
        <Badge variant="info" label="Verify Docs for Live Pricing" />
      </div>

      <div className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-amber-900">
        <span className="font-semibold">Pricing & Availability Notice: </span>
        {paymentGuidance.advisoryNote}
      </div>

      {paymentGuidance.comparisonSummary.length > 0 && (
        <ul className="list-disc space-y-0.5 pl-4 text-slate-700">
          {paymentGuidance.comparisonSummary.map((line, idx) => (
            <li key={`q-pay-sum-${idx}`}>{line}</li>
          ))}
        </ul>
      )}

      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        {paymentGuidance.options.map((gateway) => {
          const matchingQuestionOption = questionOptions.find((opt) => {
            const labelLower = opt.label.toLowerCase();
            const gwNameLower = gateway.name.toLowerCase().split('(')[0].trim();
            return labelLower.includes(gwNameLower);
          });
          const isMatchedSelected =
            matchingQuestionOption !== undefined &&
            selectedOptionIds.includes(matchingQuestionOption.id);
          const safeDocsUrl = getSafeHttpsUrl(gateway.officialDocsUrl);

          return (
            <div
              key={gateway.id}
              className={[
                'flex flex-col justify-between rounded-lg border p-3',
                isMatchedSelected
                  ? 'border-blue-600 bg-white ring-1 ring-blue-200'
                  : 'border-slate-200 bg-white',
              ].join(' ')}
            >
              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-1.5">
                  <span className="font-semibold text-slate-900">{gateway.name}</span>
                  {renderComplexityBadge(gateway.integrationComplexity)}
                </div>
                <p>{gateway.overview}</p>
                <div>
                  <span className="font-semibold text-slate-900">
                    Suitability:{' '}
                  </span>
                  <span>{gateway.idealUseCases.join('; ')}</span>
                </div>
                <div>
                  <span className="font-semibold text-slate-900">
                    Integration:{' '}
                  </span>
                  <span>{gateway.integrationSummary}</span>
                </div>
                <div>
                  <span className="font-semibold text-slate-900">
                    Limitations & Regional Fit:{' '}
                  </span>
                  <span>{gateway.geographicConsiderations}</span>
                </div>
                <p className="text-[11px] text-slate-500">
                  {gateway.pricingAndAvailabilityNote}
                </p>
              </div>

              <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-2">
                {safeDocsUrl ? (
                  <a
                    href={safeDocsUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="font-medium text-blue-700 underline hover:text-blue-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  >
                    {gateway.name.split('(')[0].trim()} Official Docs
                  </a>
                ) : (
                  <span className="text-[11px] text-slate-500">
                    Docs URL unavailable
                  </span>
                )}

                {matchingQuestionOption && onSelectGatewayOption && (
                  <Button
                    type="button"
                    variant={isMatchedSelected ? 'primary' : 'outline'}
                    size="sm"
                    onClick={() =>
                      onSelectGatewayOption(matchingQuestionOption.id)
                    }
                  >
                    {isMatchedSelected
                      ? 'Selected Option'
                      : `Choose ${gateway.name.split('(')[0].trim()}`}
                  </Button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

function renderStatusBadge(status: DraftStatus) {
  switch (status) {
    case 'ANSWERED':
      return <Badge variant="confirmed" label="Answered" />;
    case 'NOT_SURE':
      return <Badge variant="unclear" label="Not Sure" />;
    case 'SKIPPED':
      return <Badge variant="neutral" label="Skipped" />;
    case 'UNANSWERED':
      return <Badge variant="missing" label="Unanswered" />;
  }
}

function hasAnswerValue(
  question: QuestionnaireQuestion,
  draft: QuestionDraftState,
): boolean {
  const hasCustom = draft.customAnswer.trim().length > 0;
  switch (question.inputType) {
    case 'SINGLE_CHOICE':
      return (
        draft.selectedOptionIds.length === 1 ||
        (question.allowCustomAnswer && hasCustom)
      );
    case 'MULTIPLE_CHOICE':
      return (
        draft.selectedOptionIds.length > 0 ||
        (question.allowCustomAnswer && hasCustom)
      );
    case 'TEXT':
      return (
        draft.textValue.trim().length > 0 ||
        (question.allowCustomAnswer && hasCustom)
      );
    case 'NUMBER':
      if (draft.useCustomScalar && question.allowCustomAnswer) {
        return hasCustom;
      }
      return (
        draft.numberInput.trim().length > 0 &&
        Number.isFinite(Number(draft.numberInput))
      );
    case 'DATE':
      if (draft.useCustomScalar && question.allowCustomAnswer) {
        return hasCustom;
      }
      return /^\d{4}-\d{2}-\d{2}$/.test(draft.dateValue.trim());
  }
}

function buildQuestionnaireAnswer(
  question: QuestionnaireQuestion,
  draft: QuestionDraftState,
): QuestionnaireAnswer {
  const trimmedNote = draft.note.trim() || null;

  if (draft.status === 'SKIPPED' || draft.status === 'NOT_SURE') {
    return {
      questionId: question.id,
      inputType: question.inputType,
      status: draft.status,
      selectedOptionIds: [],
      textValue: null,
      numberValue: null,
      dateValue: null,
      customAnswer: null,
      note: trimmedNote,
      respondentRole: 'DEVELOPER',
      clientApproved: false,
    };
  }

  const isClientApproved = Boolean(draft.clientApproved);
  const respondentRole = isClientApproved ? 'CLIENT' : 'DEVELOPER';
  const customTrimmed = draft.customAnswer.trim() || null;

  switch (question.inputType) {
    case 'SINGLE_CHOICE': {
      const selected = draft.selectedOptionIds.slice(0, 1);
      return {
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        selectedOptionIds: selected,
        textValue: null,
        numberValue: null,
        dateValue: null,
        customAnswer: selected.length === 0 ? customTrimmed : null,
        note: trimmedNote,
        respondentRole,
        clientApproved: isClientApproved,
      };
    }
    case 'MULTIPLE_CHOICE':
      return {
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        selectedOptionIds: draft.selectedOptionIds,
        textValue: null,
        numberValue: null,
        dateValue: null,
        customAnswer: question.allowCustomAnswer ? customTrimmed : null,
        note: trimmedNote,
        respondentRole,
        clientApproved: isClientApproved,
      };
    case 'TEXT': {
      const textVal = draft.textValue.trim() || null;
      return {
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        selectedOptionIds: [],
        textValue: textVal,
        numberValue: null,
        dateValue: null,
        customAnswer: textVal === null ? customTrimmed : null,
        note: trimmedNote,
        respondentRole,
        clientApproved: isClientApproved,
      };
    }
    case 'NUMBER': {
      const useCustom = draft.useCustomScalar && question.allowCustomAnswer;
      const numeric =
        !useCustom && draft.numberInput.trim() !== ''
          ? Number(draft.numberInput)
          : null;
      return {
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        selectedOptionIds: [],
        textValue: null,
        numberValue: numeric !== null && Number.isFinite(numeric) ? numeric : null,
        dateValue: null,
        customAnswer: useCustom ? customTrimmed : null,
        note: trimmedNote,
        respondentRole,
        clientApproved: isClientApproved,
      };
    }
    case 'DATE': {
      const useCustom = draft.useCustomScalar && question.allowCustomAnswer;
      const dateVal = !useCustom && draft.dateValue.trim() ? draft.dateValue.trim() : null;
      return {
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        selectedOptionIds: [],
        textValue: null,
        numberValue: null,
        dateValue: dateVal,
        customAnswer: useCustom ? customTrimmed : null,
        note: trimmedNote,
        respondentRole,
        clientApproved: isClientApproved,
      };
    }
  }
}

function formatAnswerSummary(
  question: QuestionnaireQuestion,
  draft: QuestionDraftState,
): string {
  if (draft.status === 'SKIPPED') {
    return 'Skipped — decision kept open for later.';
  }
  if (draft.status === 'NOT_SURE') {
    return 'Marked Not Sure — requires client follow-up.';
  }
  if (draft.status === 'UNANSWERED') {
    return 'No answer recorded yet.';
  }

  const parts: string[] = [];
  if (draft.selectedOptionIds.length > 0) {
    const labels = draft.selectedOptionIds.map((id) => {
      const match = question.options.find((opt) => opt.id === id);
      return match ? match.label : id;
    });
    parts.push(labels.join(', '));
  }
  if (draft.textValue.trim()) {
    parts.push(draft.textValue.trim());
  }
  if (!draft.useCustomScalar && draft.numberInput.trim()) {
    parts.push(
      question.unit
        ? `${draft.numberInput.trim()} ${question.unit}`
        : draft.numberInput.trim(),
    );
  }
  if (!draft.useCustomScalar && draft.dateValue.trim()) {
    parts.push(draft.dateValue.trim());
  }
  if (draft.customAnswer.trim()) {
    parts.push(`Custom: ${draft.customAnswer.trim()}`);
  }
  return parts.length > 0 ? parts.join(' • ') : 'No answer recorded yet.';
}

function runLocalAnswerVerification(
  questionnaire: Questionnaire,
  drafts: Record<string, QuestionDraftState>,
  originalConfirmedRequirements: Requirement[],
): QuestionnaireValidationResponse {
  const errors: AnswerValidationError[] = [];
  const userProvidedDecisions: ValidatedAnswerDecision[] = [];
  const clientApprovedDecisions: ValidatedAnswerDecision[] = [];
  const unresolvedDecisions: ValidatedAnswerDecision[] = [];

  for (const question of questionnaire.questions) {
    const draft = drafts[question.id] ?? EMPTY_DRAFT;
    if (draft.status === 'UNANSWERED') {
      errors.push({
        questionId: question.id,
        code: 'MISSING_RESPONSE',
        message: `Question "${question.question}" has not been answered, skipped, or marked Not Sure yet.`,
      });
      continue;
    }

    if (draft.status === 'SKIPPED' && !question.allowSkip) {
      errors.push({
        questionId: question.id,
        code: 'SKIP_NOT_ALLOWED',
        message: `Question "${question.question}" cannot be skipped.`,
      });
      continue;
    }

    if (draft.status === 'NOT_SURE' && !question.allowNotSure) {
      errors.push({
        questionId: question.id,
        code: 'NOT_SURE_NOT_ALLOWED',
        message: `Question "${question.question}" does not allow Not Sure.`,
      });
      continue;
    }

    if (draft.status === 'ANSWERED' && !hasAnswerValue(question, draft)) {
      errors.push({
        questionId: question.id,
        code: 'INCOMPLETE_ANSWER',
        message: `Please provide a valid answer for "${question.question}".`,
      });
      continue;
    }

    const summary = formatAnswerSummary(question, draft);
    if (draft.status === 'SKIPPED' || draft.status === 'NOT_SURE') {
      unresolvedDecisions.push({
        questionId: question.id,
        inputType: question.inputType,
        status: draft.status,
        provenance: 'UNRESOLVED',
        resolvedSummary: summary,
        relatedRequirementIds: question.relatedRequirementIds,
        requiresClientSignOff: true,
      });
    } else if (draft.clientApproved) {
      clientApprovedDecisions.push({
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        provenance: 'CLIENT_APPROVED',
        resolvedSummary: summary,
        relatedRequirementIds: question.relatedRequirementIds,
        requiresClientSignOff: false,
      });
    } else {
      userProvidedDecisions.push({
        questionId: question.id,
        inputType: question.inputType,
        status: 'ANSWERED',
        provenance: 'USER_PROVIDED',
        resolvedSummary: summary,
        relatedRequirementIds: question.relatedRequirementIds,
        requiresClientSignOff: true,
      });
    }
  }

  return {
    valid: errors.length === 0,
    errors,
    originalClientConfirmed: originalConfirmedRequirements,
    userProvidedDecisions,
    clientApprovedDecisions,
    aiRecommendations: [],
    unresolvedDecisions,
  };
}

export function InteractiveQuestionnairePanel({
  questionnaire,
  originalConfirmedRequirements = [],
  sessionState,
  onSessionStateChange,
  focusQuestionTarget = null,
  onAnswersEdited,
  isVerifying = false,
  verificationResult = null,
  verificationError = null,
  onVerifyAnswers,
  onApplyRefinement,
  isRefining = false,
  refinementResult = null,
  refinementError = null,
  onGenerateFollowUps,
  isGeneratingFollowUps = false,
  followUpRound = 0,
  followUpError = null,
  onRegenerate,
}: InteractiveQuestionnairePanelProps) {
  const questions = questionnaire.questions;
  const [internalIndex, setInternalIndex] = useState(0);
  const [internalReviewing, setInternalReviewing] = useState(false);
  const [internalDrafts, setInternalDrafts] = useState<
    Record<string, QuestionDraftState>
  >({});
  const [stepInlineError, setStepInlineError] = useState<string | null>(null);
  const [localVerification, setLocalVerification] =
    useState<QuestionnaireValidationResponse | null>(null);

  const isControlled = Boolean(sessionState && onSessionStateChange);
  const drafts = sessionState?.drafts ?? internalDrafts;
  const rawIndex = sessionState?.currentIndex ?? internalIndex;
  const currentIndex =
    questions.length === 0
      ? 0
      : Math.max(0, Math.min(rawIndex, questions.length - 1));
  const isReviewing = sessionState?.isReviewing ?? internalReviewing;

  const setCurrentIndex = (nextIndex: number) => {
    if (onSessionStateChange) {
      onSessionStateChange((prev) => ({
        ...prev,
        currentIndex: nextIndex,
      }));
    } else {
      setInternalIndex(nextIndex);
    }
  };

  const setIsReviewing = (nextReviewing: boolean) => {
    if (onSessionStateChange) {
      onSessionStateChange((prev) => ({
        ...prev,
        isReviewing: nextReviewing,
      }));
    } else {
      setInternalReviewing(nextReviewing);
    }
  };

  useEffect(() => {
    if (!focusQuestionTarget || questions.length === 0) {
      return;
    }
    const targetId = focusQuestionTarget.id?.toLowerCase() ?? '';
    const promptLower =
      focusQuestionTarget.linkedQuestionPrompt?.toLowerCase().trim() ?? '';
    const topicLower =
      focusQuestionTarget.interactiveTopicKey?.toLowerCase().trim() ?? '';

    const matchedIndex = questions.findIndex((q) => {
      if (
        targetId &&
        q.relatedRequirementIds.some((rid) => rid.toLowerCase() === targetId)
      ) {
        return true;
      }
      const qLower = q.question.toLowerCase();
      if (promptLower && (qLower.includes(promptLower.slice(0, 24)) || promptLower.includes(qLower.slice(0, 24)))) {
        return true;
      }
      if (topicLower === 'payment_methods' && qLower.includes('payment')) {
        return true;
      }
      if (
        topicLower === 'fulfillment' &&
        (qLower.includes('shipping') || qLower.includes('fulfillment'))
      ) {
        return true;
      }
      if (topicLower === 'timeline_dates' && (qLower.includes('date') || qLower.includes('deadline'))) {
        return true;
      }
      return false;
    });

    if (matchedIndex >= 0) {
      setIsReviewing(false);
      setCurrentIndex(matchedIndex);
    }
  }, [focusQuestionTarget?.nonce, questions]);

  useEffect(() => {
    if (!isControlled) {
      setInternalIndex(0);
      setInternalReviewing(questions.length === 0);
      setInternalDrafts({});
    }
    setStepInlineError(null);
    setLocalVerification(null);
  }, [isControlled, questionnaire, questions.length]);

  const activeVerification = verificationResult ?? localVerification;

  const getDraft = (questionId: string): QuestionDraftState =>
    drafts[questionId] ?? EMPTY_DRAFT;

  const updateDraft = (
    questionId: string,
    updater: (prev: QuestionDraftState) => QuestionDraftState,
  ) => {
    if (onSessionStateChange) {
      onSessionStateChange((prev) => {
        const current = prev.drafts[questionId] ?? EMPTY_DRAFT;
        return {
          ...prev,
          drafts: {
            ...prev.drafts,
            [questionId]: updater(current),
          },
        };
      });
    } else {
      setInternalDrafts((prev) => {
        const current = prev[questionId] ?? EMPTY_DRAFT;
        return {
          ...prev,
          [questionId]: updater(current),
        };
      });
    }
    setStepInlineError(null);
    setLocalVerification(null);
    onAnswersEdited?.();
  };

  if (questions.length === 0) {
    return (
      <Card
        title={questionnaire.title || 'Interactive Clarification Questionnaire'}
        subtitle="No unclear or missing decisions require interactive clarification."
      >
        <p className="rounded-xl border border-emerald-200 bg-emerald-50/70 px-3.5 py-3 text-xs text-emerald-900">
          All checked items are already clear. You can continue reviewing your checklist and final draft brief.
        </p>
      </Card>
    );
  }

  const totalQuestions = questions.length;
  const answeredCount = questions.filter(
    (q) => getDraft(q.id).status === 'ANSWERED',
  ).length;
  const skippedOrNotSureCount = questions.filter((q) => {
    const status = getDraft(q.id).status;
    return status === 'SKIPPED' || status === 'NOT_SURE';
  }).length;
  const completedCount = answeredCount + skippedOrNotSureCount;

  const totalSteps = totalQuestions + 1;
  const currentStepNumber = isReviewing ? totalSteps : currentIndex + 1;
  const progressPercent = Math.round((currentStepNumber / totalSteps) * 100);

  const currentQuestion = !isReviewing ? questions[currentIndex] : null;
  const currentDraft = currentQuestion ? getDraft(currentQuestion.id) : EMPTY_DRAFT;

  const handleNext = () => {
    if (!currentQuestion) {
      return;
    }

    if (
      currentDraft.status !== 'SKIPPED' &&
      currentDraft.status !== 'NOT_SURE' &&
      !hasAnswerValue(currentQuestion, currentDraft)
    ) {
      setStepInlineError(
        currentQuestion.allowSkip || currentQuestion.allowNotSure
          ? 'Select an option, enter an answer, or choose Skip / Not Sure to continue.'
          : 'Please answer this required question before continuing.',
      );
      return;
    }

    if (hasAnswerValue(currentQuestion, currentDraft)) {
      updateDraft(currentQuestion.id, (prev) => ({
        ...prev,
        status: 'ANSWERED',
      }));
    }

    setStepInlineError(null);
    if (currentIndex + 1 < totalQuestions) {
      setCurrentIndex(currentIndex + 1);
    } else {
      setIsReviewing(true);
    }
  };

  const handleBack = () => {
    setStepInlineError(null);
    if (isReviewing) {
      setIsReviewing(false);
      setCurrentIndex(totalQuestions - 1);
      return;
    }
    if (currentIndex > 0) {
      setCurrentIndex(currentIndex - 1);
    }
  };

  const handleSkipOrNotSure = (targetStatus: 'SKIPPED' | 'NOT_SURE') => {
    if (!currentQuestion) {
      return;
    }
    updateDraft(currentQuestion.id, (prev) => ({
      ...prev,
      status: targetStatus,
      selectedOptionIds: [],
      useCustomScalar: false,
      customAnswer: '',
      textValue: '',
      numberInput: '',
      dateValue: '',
      clientApproved: false,
    }));
    if (currentIndex + 1 < totalQuestions) {
      setCurrentIndex(currentIndex + 1);
    } else {
      setIsReviewing(true);
    }
  };

  const buildSubmissionPayload = (): QuestionnaireSubmission => {
    const answers = questions.map((question) => {
      const draft = getDraft(question.id);
      const effectiveDraft: QuestionDraftState =
        draft.status === 'UNANSWERED'
          ? {
              ...draft,
              status: question.allowSkip ? 'SKIPPED' : 'NOT_SURE',
            }
          : draft;
      return buildQuestionnaireAnswer(question, effectiveDraft);
    });

    return {
      questionnaireId: questionnaire.id,
      answers,
    };
  };

  const buildPartialRecordedAnswers = (): QuestionnaireAnswer[] => {
    const recorded: QuestionnaireAnswer[] = [];
    for (const question of questions) {
      const draft = getDraft(question.id);
      if (draft.status === 'SKIPPED' || draft.status === 'NOT_SURE') {
        recorded.push(buildQuestionnaireAnswer(question, draft));
      } else if (draft.status === 'ANSWERED' && hasAnswerValue(question, draft)) {
        recorded.push(buildQuestionnaireAnswer(question, draft));
      }
    }
    return recorded;
  };

  const hasAnyRecordedAnswer = buildPartialRecordedAnswers().length > 0;

  const handleTriggerFollowUps = () => {
    if (!onGenerateFollowUps) {
      return;
    }
    const recorded = buildPartialRecordedAnswers();
    if (recorded.length === 0) {
      setStepInlineError(
        'Select or enter at least one answer (or Skip / Not Sure) to generate follow-up questions.',
      );
      return;
    }
    setStepInlineError(null);
    void onGenerateFollowUps(recorded);
  };

  const handleVerifyAnswers = async () => {
    const localResult = runLocalAnswerVerification(
      questionnaire,
      drafts,
      originalConfirmedRequirements,
    );
    setLocalVerification(localResult);

    if (!localResult.valid || !onVerifyAnswers) {
      return;
    }

    const submission = buildSubmissionPayload();
    const result = await onVerifyAnswers(submission);
    if (result) {
      setLocalVerification(result);
    }
  };

  return (
    <Card
      title={questionnaire.title}
      subtitle="Answer project-specific clarification questions step by step, review choices, and verify decisions before updating your brief."
      headerAction={
        <div className="flex flex-wrap items-center gap-2">
          <Badge
            variant={completedCount === totalQuestions ? 'confirmed' : 'info'}
            label={`${completedCount} / ${totalQuestions} Completed`}
          />
          {onRegenerate && (
            <Button variant="outline" size="sm" onClick={onRegenerate}>
              Refresh Questions
            </Button>
          )}
        </div>
      }
    >
      <div className="space-y-4">
        {followUpRound > 0 && (
          <div
            role="status"
            className="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-2.5 text-xs text-blue-900"
          >
            Follow-up questions updated from your selected answers (Round{' '}
            {followUpRound}). Already-answered or skipped topics are suppressed automatically.
          </div>
        )}

        {followUpError && (
          <p
            role="alert"
            className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
          >
            {followUpError}
          </p>
        )}

        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="font-semibold text-slate-900">
              {isReviewing
                ? `Verification Step (${totalQuestions} Questions)`
                : `Question ${currentIndex + 1} of ${totalQuestions}`}
            </span>
            <span className="text-slate-600">
              {answeredCount} Answered • {skippedOrNotSureCount} Skipped / Open
            </span>
          </div>

          <div
            role="progressbar"
            aria-label="Questionnaire progress"
            aria-valuenow={currentStepNumber}
            aria-valuemin={1}
            aria-valuemax={totalSteps}
            className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-slate-200"
          >
            <div
              className="h-full rounded-full bg-blue-600"
              style={{ width: `${progressPercent}%` }}
            />
          </div>

          <div className="mt-3 flex flex-wrap gap-1.5">
            {questions.map((q, index) => {
              const status = getDraft(q.id).status;
              const isActive = !isReviewing && currentIndex === index;
              return (
                <button
                  key={q.id}
                  type="button"
                  aria-current={isActive ? 'step' : undefined}
                  aria-label={`Jump to question ${index + 1}: ${q.question}`}
                  onClick={() => {
                    setStepInlineError(null);
                    setIsReviewing(false);
                    setCurrentIndex(index);
                  }}
                  className={[
                    'rounded-md border px-2.5 py-1 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                    isActive
                      ? 'border-blue-600 bg-blue-600 text-white'
                      : status === 'ANSWERED'
                        ? 'border-emerald-200 bg-emerald-50 text-emerald-800 hover:bg-emerald-100'
                        : status === 'SKIPPED' || status === 'NOT_SURE'
                          ? 'border-amber-200 bg-amber-50 text-amber-800 hover:bg-amber-100'
                          : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-100',
                  ].join(' ')}
                >
                  Q{index + 1}
                </button>
              );
            })}

            <button
              type="button"
              aria-current={isReviewing ? 'step' : undefined}
              onClick={() => {
                setStepInlineError(null);
                setIsReviewing(true);
              }}
              className={[
                'rounded-md border px-2.5 py-1 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                isReviewing
                  ? 'border-blue-600 bg-blue-600 text-white'
                  : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-100',
              ].join(' ')}
            >
              Review
            </button>
          </div>
        </div>

        {!isReviewing && currentQuestion && (
          <div className="rounded-xl border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                {renderPriorityBadge(currentQuestion.priority)}
                {(currentQuestion.inputType === 'SINGLE_CHOICE' ||
                  currentQuestion.inputType === 'MULTIPLE_CHOICE') && (
                  <Badge
                    variant="info"
                    label={
                      currentQuestion.inputType === 'SINGLE_CHOICE'
                        ? 'Single Choice MCQ'
                        : 'Multiple Choice MCQ'
                    }
                  />
                )}
                <Badge variant="neutral" label={currentQuestion.dimension} />
                {renderStatusBadge(currentDraft.status)}
              </div>
              <span className="font-mono text-[11px] text-slate-500">
                {currentQuestion.id}
              </span>
            </div>

            <h3 className="mt-3 text-base font-semibold text-slate-900">
              {currentQuestion.question}
            </h3>

            <p className="mt-1 text-xs leading-relaxed text-slate-600">
              <span className="font-semibold text-slate-700">
                Why this matters:{' '}
              </span>
              {currentQuestion.reason}
            </p>

            {currentQuestion.relatedRequirementIds.length > 0 && (
              <div className="mt-2 flex flex-wrap items-center gap-1.5">
                <span className="text-[11px] font-medium text-slate-500">
                  Related items:
                </span>
                {currentQuestion.relatedRequirementIds.map((reqId) => (
                  <span
                    key={reqId}
                    className="rounded border border-slate-200 bg-slate-100 px-1.5 py-0.5 font-mono text-[11px] font-medium text-slate-700"
                  >
                    {reqId}
                  </span>
                ))}
              </div>
            )}

            {currentQuestion.paymentGuidance?.applicable &&
              currentQuestion.paymentGuidance.options.length > 0 && (
                <div className="mt-3">
                  <PaymentGatewayDecisionGuide
                    paymentGuidance={currentQuestion.paymentGuidance}
                    selectedOptionIds={
                      currentDraft.status !== 'SKIPPED' &&
                      currentDraft.status !== 'NOT_SURE'
                        ? currentDraft.selectedOptionIds
                        : []
                    }
                    questionOptions={currentQuestion.options}
                    onSelectGatewayOption={(optionId) => {
                      updateDraft(currentQuestion.id, (prev) => {
                        if (currentQuestion.inputType === 'SINGLE_CHOICE') {
                          return {
                            ...prev,
                            status: 'ANSWERED',
                            selectedOptionIds: [optionId],
                            customAnswer: '',
                          };
                        }
                        const already = prev.selectedOptionIds.includes(optionId);
                        const nextIds = already
                          ? prev.selectedOptionIds.filter((id) => id !== optionId)
                          : [...prev.selectedOptionIds, optionId];
                        return {
                          ...prev,
                          status:
                            nextIds.length > 0 || prev.customAnswer.trim()
                              ? 'ANSWERED'
                              : 'UNANSWERED',
                          selectedOptionIds: nextIds,
                        };
                      });
                    }}
                  />
                </div>
              )}

            <div className="mt-4 space-y-3">
              {currentQuestion.inputType === 'SINGLE_CHOICE' && (
                <fieldset className="space-y-2">
                  <legend className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                    Choose one option
                  </legend>
                  {currentQuestion.options.map((option) => {
                    const checked =
                      currentDraft.status !== 'SKIPPED' &&
                      currentDraft.status !== 'NOT_SURE' &&
                      currentDraft.selectedOptionIds.includes(option.id);
                    const inputId = `${currentQuestion.id}-${option.id}`;
                    return (
                      <label
                        key={option.id}
                        htmlFor={inputId}
                        className={[
                          'flex cursor-pointer items-start gap-3 rounded-lg border p-3 transition-colors',
                          checked
                            ? 'border-blue-600 bg-blue-50/50'
                            : 'border-slate-200 bg-white hover:border-blue-300',
                        ].join(' ')}
                      >
                        <input
                          id={inputId}
                          type="radio"
                          name={`question-${currentQuestion.id}`}
                          value={option.id}
                          checked={checked}
                          onChange={() =>
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              status: 'ANSWERED',
                              selectedOptionIds: [option.id],
                              customAnswer: '',
                            }))
                          }
                          className="mt-0.5 h-4 w-4 border-slate-300 text-blue-600 focus:ring-blue-600"
                        />
                        <div className="flex-1">
                          <span className="block text-sm font-medium text-slate-900">
                            {option.label}
                          </span>
                          {option.description && (
                            <span className="mt-0.5 block text-xs leading-relaxed text-slate-600">
                              {option.description}
                            </span>
                          )}
                        </div>
                      </label>
                    );
                  })}

                  {currentQuestion.allowCustomAnswer && (
                    <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                      <label
                        htmlFor={`${currentQuestion.id}-custom-single`}
                        className="block text-xs font-semibold text-slate-800"
                      >
                        Or provide a custom answer
                      </label>
                      <input
                        id={`${currentQuestion.id}-custom-single`}
                        type="text"
                        placeholder={
                          currentQuestion.placeholder || 'Enter your own answer...'
                        }
                        value={currentDraft.customAnswer}
                        onChange={(e) => {
                          const val = e.target.value;
                          updateDraft(currentQuestion.id, (prev) => ({
                            ...prev,
                            status: val.trim() ? 'ANSWERED' : 'UNANSWERED',
                            selectedOptionIds: [],
                            customAnswer: val,
                          }));
                        }}
                        className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                      />
                    </div>
                  )}
                </fieldset>
              )}

              {currentQuestion.inputType === 'MULTIPLE_CHOICE' && (
                <fieldset className="space-y-2">
                  <legend className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                    Select all that apply
                  </legend>
                  {currentQuestion.options.map((option) => {
                    const checked =
                      currentDraft.status !== 'SKIPPED' &&
                      currentDraft.status !== 'NOT_SURE' &&
                      currentDraft.selectedOptionIds.includes(option.id);
                    const inputId = `${currentQuestion.id}-${option.id}`;
                    return (
                      <label
                        key={option.id}
                        htmlFor={inputId}
                        className={[
                          'flex cursor-pointer items-start gap-3 rounded-lg border p-3 transition-colors',
                          checked
                            ? 'border-blue-600 bg-blue-50/50'
                            : 'border-slate-200 bg-white hover:border-blue-300',
                        ].join(' ')}
                      >
                        <input
                          id={inputId}
                          type="checkbox"
                          value={option.id}
                          checked={checked}
                          onChange={(e) => {
                            const isChecked = e.target.checked;
                            updateDraft(currentQuestion.id, (prev) => {
                              const nextIds = isChecked
                                ? [...prev.selectedOptionIds, option.id]
                                : prev.selectedOptionIds.filter(
                                    (id) => id !== option.id,
                                  );
                              const hasAny =
                                nextIds.length > 0 ||
                                prev.customAnswer.trim().length > 0;
                              return {
                                ...prev,
                                status: hasAny ? 'ANSWERED' : 'UNANSWERED',
                                selectedOptionIds: nextIds,
                              };
                            });
                          }}
                          className="mt-0.5 h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
                        />
                        <div className="flex-1">
                          <span className="block text-sm font-medium text-slate-900">
                            {option.label}
                          </span>
                          {option.description && (
                            <span className="mt-0.5 block text-xs leading-relaxed text-slate-600">
                              {option.description}
                            </span>
                          )}
                        </div>
                      </label>
                    );
                  })}

                  {currentQuestion.allowCustomAnswer && (
                    <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                      <label
                        htmlFor={`${currentQuestion.id}-custom-multi`}
                        className="block text-xs font-semibold text-slate-800"
                      >
                        Additional custom option (optional)
                      </label>
                      <input
                        id={`${currentQuestion.id}-custom-multi`}
                        type="text"
                        placeholder={
                          currentQuestion.placeholder || 'Add another option...'
                        }
                        value={currentDraft.customAnswer}
                        onChange={(e) => {
                          const val = e.target.value;
                          updateDraft(currentQuestion.id, (prev) => {
                            const hasAny =
                              prev.selectedOptionIds.length > 0 ||
                              val.trim().length > 0;
                            return {
                              ...prev,
                              status: hasAny ? 'ANSWERED' : 'UNANSWERED',
                              customAnswer: val,
                            };
                          });
                        }}
                        className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                      />
                    </div>
                  )}
                </fieldset>
              )}

              {currentQuestion.inputType === 'TEXT' && (
                <div className="space-y-1.5">
                  <label
                    htmlFor={`${currentQuestion.id}-text`}
                    className="block text-xs font-semibold uppercase tracking-wider text-slate-600"
                  >
                    Your text answer
                  </label>
                  <textarea
                    id={`${currentQuestion.id}-text`}
                    rows={3}
                    maxLength={2000}
                    placeholder={
                      currentQuestion.placeholder || 'Enter clarification details...'
                    }
                    value={currentDraft.textValue}
                    onChange={(e) => {
                      const val = e.target.value;
                      updateDraft(currentQuestion.id, (prev) => ({
                        ...prev,
                        status: val.trim() ? 'ANSWERED' : 'UNANSWERED',
                        textValue: val,
                      }));
                    }}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                  />
                </div>
              )}

              {currentQuestion.inputType === 'NUMBER' && (
                <div className="space-y-2.5">
                  {!currentDraft.useCustomScalar && (
                    <div>
                      <label
                        htmlFor={`${currentQuestion.id}-number`}
                        className="block text-xs font-semibold uppercase tracking-wider text-slate-600"
                      >
                        Numeric value
                      </label>
                      <div className="mt-1.5 flex items-center gap-2">
                        <input
                          id={`${currentQuestion.id}-number`}
                          type="number"
                          step="any"
                          placeholder={
                            currentQuestion.placeholder || 'Enter a number...'
                          }
                          value={currentDraft.numberInput}
                          onChange={(e) => {
                            const val = e.target.value;
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              status:
                                val.trim() !== '' && Number.isFinite(Number(val))
                                  ? 'ANSWERED'
                                  : 'UNANSWERED',
                              numberInput: val,
                              customAnswer: '',
                            }));
                          }}
                          className="w-full max-w-xs rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                        />
                        {currentQuestion.unit && (
                          <span className="text-xs font-semibold text-slate-600">
                            {currentQuestion.unit}
                          </span>
                        )}
                      </div>
                    </div>
                  )}

                  {currentQuestion.allowCustomAnswer && (
                    <div className="space-y-2 rounded-lg border border-slate-200 bg-slate-50 p-3">
                      <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-semibold text-slate-800">
                        <input
                          type="checkbox"
                          checked={currentDraft.useCustomScalar}
                          onChange={(e) => {
                            const checked = e.target.checked;
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              useCustomScalar: checked,
                              status: checked
                                ? prev.customAnswer.trim()
                                  ? 'ANSWERED'
                                  : 'UNANSWERED'
                                : prev.numberInput.trim() !== ''
                                  ? 'ANSWERED'
                                  : 'UNANSWERED',
                            }));
                          }}
                          className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
                        />
                        <span>Use custom text range/answer instead</span>
                      </label>

                      {currentDraft.useCustomScalar && (
                        <input
                          id={`${currentQuestion.id}-custom-number`}
                          type="text"
                          aria-label={`Custom answer for ${currentQuestion.question}`}
                          placeholder="e.g. 500 to 1,000 initially"
                          value={currentDraft.customAnswer}
                          onChange={(e) => {
                            const val = e.target.value;
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              status: val.trim() ? 'ANSWERED' : 'UNANSWERED',
                              customAnswer: val,
                            }));
                          }}
                          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                        />
                      )}
                    </div>
                  )}
                </div>
              )}

              {currentQuestion.inputType === 'DATE' && (
                <div className="space-y-2.5">
                  {!currentDraft.useCustomScalar && (
                    <div>
                      <label
                        htmlFor={`${currentQuestion.id}-date`}
                        className="block text-xs font-semibold uppercase tracking-wider text-slate-600"
                      >
                        Target date
                      </label>
                      <input
                        id={`${currentQuestion.id}-date`}
                        type="date"
                        value={currentDraft.dateValue}
                        onChange={(e) => {
                          const val = e.target.value;
                          updateDraft(currentQuestion.id, (prev) => ({
                            ...prev,
                            status: val.trim() ? 'ANSWERED' : 'UNANSWERED',
                            dateValue: val,
                            customAnswer: '',
                          }));
                        }}
                        className="mt-1.5 w-full max-w-xs rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                      />
                    </div>
                  )}

                  {currentQuestion.allowCustomAnswer && (
                    <div className="space-y-2 rounded-lg border border-slate-200 bg-slate-50 p-3">
                      <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-semibold text-slate-800">
                        <input
                          type="checkbox"
                          checked={currentDraft.useCustomScalar}
                          onChange={(e) => {
                            const checked = e.target.checked;
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              useCustomScalar: checked,
                              status: checked
                                ? prev.customAnswer.trim()
                                  ? 'ANSWERED'
                                  : 'UNANSWERED'
                                : prev.dateValue.trim()
                                  ? 'ANSWERED'
                                  : 'UNANSWERED',
                            }));
                          }}
                          className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
                        />
                        <span>Use custom date phrasing instead</span>
                      </label>

                      {currentDraft.useCustomScalar && (
                        <input
                          id={`${currentQuestion.id}-custom-date`}
                          type="text"
                          aria-label={`Custom answer for ${currentQuestion.question}`}
                          placeholder="e.g. Late Q3 after legal sign-off"
                          value={currentDraft.customAnswer}
                          onChange={(e) => {
                            const val = e.target.value;
                            updateDraft(currentQuestion.id, (prev) => ({
                              ...prev,
                              status: val.trim() ? 'ANSWERED' : 'UNANSWERED',
                              customAnswer: val,
                            }));
                          }}
                          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                        />
                      )}
                    </div>
                  )}
                </div>
              )}

              <div className="border-t border-slate-200 pt-3">
                <label
                  htmlFor={`${currentQuestion.id}-note`}
                  className="block text-xs font-medium text-slate-600"
                >
                  Optional note for context
                </label>
                <input
                  id={`${currentQuestion.id}-note`}
                  type="text"
                  maxLength={1000}
                  placeholder="Optional note or caveat..."
                  value={currentDraft.note}
                  onChange={(e) => {
                    const val = e.target.value;
                    updateDraft(currentQuestion.id, (prev) => ({
                      ...prev,
                      note: val,
                    }));
                  }}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                />
              </div>

              {stepInlineError && (
                <p
                  role="alert"
                  className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs font-medium text-red-800"
                >
                  {stepInlineError}
                </p>
              )}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-3">
                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={currentIndex === 0}
                    onClick={handleBack}
                  >
                    Previous
                  </Button>

                  {currentQuestion.allowSkip && (
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => handleSkipOrNotSure('SKIPPED')}
                    >
                      Skip
                    </Button>
                  )}

                  {currentQuestion.allowNotSure && (
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      title="Undecided — mark as Not Sure and keep open for client confirmation"
                      onClick={() => handleSkipOrNotSure('NOT_SURE')}
                    >
                      Not Sure
                    </Button>
                  )}
                  {currentQuestion.paymentGuidance?.applicable &&
                    currentQuestion.allowNotSure && (
                      <span className="text-[11px] text-slate-500">
                        Undecided? Pick Not Sure or add a custom provider above.
                      </span>
                    )}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {onGenerateFollowUps && (
                    <Button
                      type="button"
                      variant="secondary"
                      size="sm"
                      disabled={!hasAnyRecordedAnswer}
                      isLoading={isGeneratingFollowUps}
                      loadingText="Generating Follow-Ups..."
                      onClick={handleTriggerFollowUps}
                    >
                      Generate Follow-Ups
                    </Button>
                  )}

                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleNext}
                  >
                    {currentIndex + 1 < totalQuestions
                      ? 'Next'
                      : 'Review & Verify'}
                  </Button>
                </div>
              </div>
            </div>
          </div>
        )}

        {isReviewing && (
          <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
              <div>
                <h3 className="text-base font-semibold text-slate-900">
                  Review & Verify Answers
                </h3>
                <p className="text-xs text-slate-600">
                  Check each recorded answer below. Only mark an answer as Client Approved if the client confirmed it directly.
                </p>
              </div>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={handleBack}
              >
                Back to Questions
              </Button>
            </div>

            <ul className="space-y-2.5">
              {questions.map((question, index) => {
                const draft = getDraft(question.id);
                const summary = formatAnswerSummary(question, draft);
                const canApprove = draft.status === 'ANSWERED';
                return (
                  <li
                    key={question.id}
                    className="rounded-lg border border-slate-200 bg-slate-50 p-3"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-xs font-semibold text-blue-700">
                          Q{index + 1}
                        </span>
                        {renderPriorityBadge(question.priority)}
                        {renderStatusBadge(draft.status)}
                      </div>

                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        aria-label={`Edit answer for question ${index + 1}`}
                        onClick={() => {
                          setIsReviewing(false);
                          setCurrentIndex(index);
                        }}
                      >
                        Edit Answer
                      </Button>
                    </div>

                    <p className="mt-2 text-sm font-medium text-slate-900">
                      {question.question}
                    </p>
                    <p className="mt-1 text-xs text-slate-600">{summary}</p>
                    {draft.note.trim() && (
                      <p className="mt-1 text-[11px] text-slate-500">
                        Note: {draft.note.trim()}
                      </p>
                    )}

                    {canApprove && (
                      <label className="mt-2.5 inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-900">
                        <input
                          type="checkbox"
                          checked={draft.clientApproved}
                          onChange={(e) => {
                            const checked = e.target.checked;
                            updateDraft(question.id, (prev) => ({
                              ...prev,
                              clientApproved: checked,
                            }));
                          }}
                          className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-600"
                        />
                        <span>Confirmed directly by client</span>
                      </label>
                    )}
                  </li>
                );
              })}
            </ul>

            <div className="flex flex-wrap items-center gap-2 border-t border-slate-200 pt-3">
              <Button
                type="button"
                variant="primary"
                size="sm"
                isLoading={isVerifying}
                loadingText="Verifying Answers..."
                onClick={() => void handleVerifyAnswers()}
              >
                Verify Answers
              </Button>

              {onGenerateFollowUps && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={!hasAnyRecordedAnswer}
                  isLoading={isGeneratingFollowUps}
                  loadingText="Generating Follow-Ups..."
                  onClick={handleTriggerFollowUps}
                >
                  Generate Follow-Ups from Answers
                </Button>
              )}

              {onApplyRefinement && activeVerification?.valid && (
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  isLoading={isRefining}
                  loadingText="Applying to Brief..."
                  onClick={() => void onApplyRefinement(buildSubmissionPayload())}
                >
                  Apply Verified Answers to Brief
                </Button>
              )}
            </div>

            {verificationError && (
              <p
                role="alert"
                className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
              >
                {verificationError}
              </p>
            )}

            {refinementError && (
              <p
                role="alert"
                className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
              >
                {refinementError}
              </p>
            )}

            {activeVerification && (
              <div
                aria-label="Answer verification summary"
                className="space-y-3 rounded-xl border border-slate-200 bg-slate-50/90 p-3.5"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-slate-900">
                    Verification Result
                  </span>
                  {activeVerification.valid ? (
                    <Badge variant="confirmed" label="Answers Verified" />
                  ) : (
                    <Badge variant="missing" label="Needs Attention" />
                  )}
                </div>

                {activeVerification.errors.length > 0 && (
                  <ul className="space-y-1.5 text-xs text-red-800">
                    {activeVerification.errors.map((err, idx) => (
                      <li
                        key={`${err.questionId}-${idx}`}
                        className="rounded-lg border border-red-200 bg-red-50 px-3 py-2"
                      >
                        <span className="font-semibold">{err.questionId}: </span>
                        {err.message}
                      </li>
                    ))}
                  </ul>
                )}

                {activeVerification.valid && (
                  <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-3">
                    <div className="rounded-lg border border-emerald-200 bg-emerald-50/70 p-2.5 text-xs">
                      <p className="font-semibold text-emerald-900">
                        Client Approved:{' '}
                        {activeVerification.clientApprovedDecisions.length}
                      </p>
                      <p className="mt-0.5 text-emerald-800">
                        Ready to update confirmed requirements.
                      </p>
                    </div>
                    <div className="rounded-lg border border-blue-200 bg-blue-50/70 p-2.5 text-xs">
                      <p className="font-semibold text-slate-900">
                        User Provided:{' '}
                        {activeVerification.userProvidedDecisions.length}
                      </p>
                      <p className="mt-0.5 text-slate-700">
                        Internal proposals pending client sign-off.
                      </p>
                    </div>
                    <div className="rounded-lg border border-amber-200 bg-amber-50/70 p-2.5 text-xs">
                      <p className="font-semibold text-amber-900">
                        Open / Skipped:{' '}
                        {activeVerification.unresolvedDecisions.length}
                      </p>
                      <p className="mt-0.5 text-amber-800">
                        Kept explicitly marked as unresolved.
                      </p>
                    </div>
                  </div>
                )}

                {refinementResult && (
                  <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-900">
                    Brief refined successfully: Readiness updated from{' '}
                    <strong>{refinementResult.readinessScoreBefore.scorePercent}%</strong> to{' '}
                    <strong>{refinementResult.readinessScoreAfter.scorePercent}%</strong>.
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </Card>
  );
}
