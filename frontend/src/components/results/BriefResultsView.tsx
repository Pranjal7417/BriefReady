import { useEffect, useState, type KeyboardEvent } from 'react';
import type {
  AiCodingTool,
  BriefAnalysisResponse,
  BudgetTier,
  Deliverable,
  DraftBrief,
  ExperienceLevel,
  QuestionnaireAnswer,
  QuestionnaireSubmission,
  SelectedCategoryTech,
} from '../../api/types';
import { useDevelopmentBlueprint } from '../../hooks/useDevelopmentBlueprint';
import { useQuestionnaire } from '../../hooks/useQuestionnaire';
import { useTechGuidance } from '../../hooks/useTechGuidance';
import {
  copyTextToClipboard,
  formatBriefForCopy,
  formatChecklistForCopy,
  formatQuestionsForCopy,
} from '../../utils/briefFormatters';
import {
  buildConfirmedTimelineSummary,
  buildCustomTimelineSummary,
  extractConfirmedClientTimeline,
  parseTimelineDurationDays,
} from '../../utils/timelineUtils';
import { Badge, Button, Card } from '../ui';
import { ClarificationQuestionsPanel } from './ClarificationQuestionsPanel';
import { CollapsibleOriginalRequest } from './CollapsibleOriginalRequest';
import { ContradictionsPanel } from './ContradictionsPanel';
import { DeliverablesChecklistPanel } from './DeliverablesChecklistPanel';
import { DraftBriefPanel, type BriefListSectionKey } from './DraftBriefPanel';
import {
  EMPTY_QUESTIONNAIRE_SESSION,
  InteractiveQuestionnairePanel,
  type OpenDecisionQuestionTarget,
  type QuestionnaireUiSessionState,
} from './InteractiveQuestionnairePanel';
import { ProjectBlueprintPanel } from './ProjectBlueprintPanel';
import { calculateReadinessMetrics, ReadinessPanel } from './ReadinessPanel';
import { RequirementsSection } from './RequirementsSection';
import { TechGuidancePanel } from './TechGuidancePanel';

interface BriefResultsViewProps {
  analysis: BriefAnalysisResponse;
  onResetAnalysis?: () => void;
}

type CopyTarget = 'brief' | 'checklist' | 'questions';
type CopyState = 'idle' | 'copied' | 'error';

type WorkflowStepNumber = 1 | 2 | 3 | 4 | 5 | 6 | 7;

interface WorkflowStepDefinition {
  step: WorkflowStepNumber;
  id: string;
  shortLabel: string;
  title: string;
  helperText: string;
  badgeText: string;
}

const EMPTY_USER_ENTRIES: Record<BriefListSectionKey, string[]> = {
  inScope: [],
  outOfScope: [],
  constraints: [],
  acceptanceCriteria: [],
  responsibilities: [],
  designAndPerformance: [],
};

export function BriefResultsView({
  analysis,
  onResetAnalysis,
}: BriefResultsViewProps) {
  const [activeAnalysis, setActiveAnalysis] =
    useState<BriefAnalysisResponse>(analysis);
  const questionnaireState = useQuestionnaire();
  const techGuidanceState = useTechGuidance(analysis);
  const blueprintState = useDevelopmentBlueprint();

  const [currentStep, setCurrentStep] = useState<WorkflowStepNumber>(1);
  const [reviewedSteps, setReviewedSteps] = useState<WorkflowStepNumber[]>([]);
  const [invalidatedSteps, setInvalidatedSteps] = useState<
    WorkflowStepNumber[]
  >([]);
  const [invalidationNotice, setInvalidationNotice] = useState<string | null>(
    null,
  );
  const [questionnaireSession, setQuestionnaireSession] =
    useState<QuestionnaireUiSessionState>(EMPTY_QUESTIONNAIRE_SESSION);
  const [questionFocusTarget, setQuestionFocusTarget] =
    useState<OpenDecisionQuestionTarget | null>(null);

  const [editedBrief, setEditedBrief] = useState<DraftBrief>(
    analysis.draftBrief,
  );
  const [isBriefEdited, setIsBriefEdited] = useState(false);
  const [userAddedBriefEntries, setUserAddedBriefEntries] =
    useState<Record<BriefListSectionKey, string[]>>(EMPTY_USER_ENTRIES);

  const [editableDeliverables, setEditableDeliverables] = useState<
    Deliverable[]
  >(analysis.deliverables);
  const [nextUserDeliverableIndex, setNextUserDeliverableIndex] = useState(1);

  const [copyStates, setCopyStates] = useState<Record<CopyTarget, CopyState>>({
    brief: 'idle',
    checklist: 'idle',
    questions: 'idle',
  });

  useEffect(() => {
    setActiveAnalysis(analysis);
    questionnaireState.reset();
    techGuidanceState.reset(analysis);
    blueprintState.reset();
    setCurrentStep(1);
    setReviewedSteps([]);
    setInvalidatedSteps([]);
    setInvalidationNotice(null);
    setQuestionnaireSession(EMPTY_QUESTIONNAIRE_SESSION);
    setEditedBrief(analysis.draftBrief);
    setIsBriefEdited(false);
    setUserAddedBriefEntries(EMPTY_USER_ENTRIES);
    setEditableDeliverables(analysis.deliverables);
    setNextUserDeliverableIndex(1);
    setCopyStates({ brief: 'idle', checklist: 'idle', questions: 'idle' });
  }, [analysis]);

  useEffect(() => {
    if (
      currentStep === 3 &&
      !questionnaireState.questionnaire &&
      !questionnaireState.isGenerating &&
      !questionnaireState.generationError
    ) {
      void questionnaireState.generate(activeAnalysis);
    }
  }, [
    currentStep,
    activeAnalysis,
    questionnaireState.questionnaire,
    questionnaireState.isGenerating,
    questionnaireState.generationError,
    questionnaireState.generate,
  ]);

  const invalidateDownstream = (
    targetSteps: WorkflowStepNumber[],
    reason: string,
    previouslyCompleted: WorkflowStepNumber[],
  ) => {
    const affected = targetSteps.filter((step) =>
      previouslyCompleted.includes(step),
    );
    setReviewedSteps((prev) =>
      prev.filter((step) => !targetSteps.includes(step)),
    );
    if (affected.length > 0) {
      setInvalidatedSteps((prev) =>
        Array.from(new Set([...prev, ...affected])).sort((a, b) => a - b),
      );
      setInvalidationNotice(reason);
    }
  };

  const clearInvalidatedFlag = (stepNumber: WorkflowStepNumber) => {
    setInvalidatedSteps((prev) => {
      const next = prev.filter((s) => s !== stepNumber);
      if (next.length === 0) {
        setInvalidationNotice(null);
      }
      return next;
    });
  };

  const markStepReviewed = (stepNumber: WorkflowStepNumber) => {
    setReviewedSteps((prev) =>
      prev.includes(stepNumber) ? prev : [...prev, stepNumber],
    );
    clearInvalidatedFlag(stepNumber);
  };

  const goToStep = (stepNumber: WorkflowStepNumber) => {
    setCurrentStep(stepNumber);
  };

  const handleCopy = async (target: CopyTarget, text: string) => {
    try {
      await copyTextToClipboard(text);
      setCopyStates((prev) => ({ ...prev, [target]: 'copied' }));
    } catch {
      setCopyStates((prev) => ({ ...prev, [target]: 'error' }));
    }
  };

  const handleBriefChange = (updated: DraftBrief) => {
    const sections: BriefListSectionKey[] = [
      'inScope',
      'outOfScope',
      'constraints',
      'acceptanceCriteria',
      'responsibilities',
      'designAndPerformance',
    ];
    setUserAddedBriefEntries((prev) => {
      const next = { ...prev };
      for (const section of sections) {
        const prevItems = editedBrief[section] ?? [];
        const nextItems = updated[section] ?? [];
        const prevUserSet = new Set(prev[section]);
        const updatedUserEntries: string[] = [];
        for (let i = 0; i < nextItems.length; i++) {
          const prevVal = prevItems[i];
          const nextVal = nextItems[i];
          if (
            (prevVal !== undefined && prevUserSet.has(prevVal)) ||
            prevUserSet.has(nextVal)
          ) {
            updatedUserEntries.push(nextVal);
          }
        }
        next[section] = updatedUserEntries;
      }
      return next;
    });
    setEditedBrief(updated);
    setIsBriefEdited(true);
    setCopyStates((prev) => ({ ...prev, brief: 'idle' }));
    blueprintState.reset();
    invalidateDownstream(
      [7],
      'Draft brief edited — regenerate Development Prompts in Step 7 to keep outputs synchronized.',
      completedSteps,
    );
  };

  const handleAddBriefSectionItem = (
    section: BriefListSectionKey,
    value: string,
  ) => {
    setEditedBrief((prev) => ({
      ...prev,
      [section]: [...(prev[section] ?? []), value],
    }));
    setUserAddedBriefEntries((prev) => ({
      ...prev,
      [section]: [...(prev[section] ?? []), value],
    }));
    setIsBriefEdited(true);
    setCopyStates((prev) => ({ ...prev, brief: 'idle' }));
    blueprintState.reset();
    invalidateDownstream(
      [7],
      'Draft brief updated — regenerate Development Prompts in Step 7 to include your additions.',
      completedSteps,
    );
  };

  const handleRemoveBriefSectionItem = (
    section: BriefListSectionKey,
    index: number,
  ) => {
    const removedValue = (editedBrief[section] ?? [])[index];
    setEditedBrief((prev) => ({
      ...prev,
      [section]: (prev[section] ?? []).filter((_, idx) => idx !== index),
    }));
    setUserAddedBriefEntries((prev) => ({
      ...prev,
      [section]: prev[section].filter((item) => item !== removedValue),
    }));
    setIsBriefEdited(true);
    setCopyStates((prev) => ({ ...prev, brief: 'idle' }));
    blueprintState.reset();
    invalidateDownstream(
      [7],
      'Draft brief item removed — regenerate Development Prompts in Step 7.',
      completedSteps,
    );
  };

  const handleToggleDeliverable = (id: string) => {
    setEditableDeliverables((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, confirmed: !item.confirmed } : item,
      ),
    );
    setCopyStates((prev) => ({ ...prev, checklist: 'idle' }));
    techGuidanceState.clearValidation();
    blueprintState.reset();
    invalidateDownstream(
      [6, 7],
      'Deliverables checklist updated — re-review Final Brief & Readiness and regenerate prompts.',
      completedSteps,
    );
  };

  const handleUpdateDeliverable = (id: string, description: string) => {
    setEditableDeliverables((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, description } : item,
      ),
    );
    setCopyStates((prev) => ({ ...prev, checklist: 'idle' }));
    techGuidanceState.clearValidation();
    blueprintState.reset();
    invalidateDownstream(
      [6, 7],
      'Deliverables checklist edited — re-review Final Brief & Readiness and regenerate prompts.',
      completedSteps,
    );
  };

  const handleAddDeliverable = (description: string) => {
    const newId = `DEL-U${nextUserDeliverableIndex}`;
    setNextUserDeliverableIndex((prev) => prev + 1);
    setEditableDeliverables((prev) => [
      ...prev,
      {
        id: newId,
        description,
        source: null,
        confirmed: true,
        userAdded: true,
      },
    ]);
    setCopyStates((prev) => ({ ...prev, checklist: 'idle' }));
    techGuidanceState.clearValidation();
    blueprintState.reset();
    invalidateDownstream(
      [6, 7],
      'Deliverable added — re-review Final Brief & Readiness and regenerate prompts.',
      completedSteps,
    );
  };

  const handleRemoveDeliverable = (id: string) => {
    setEditableDeliverables((prev) => prev.filter((item) => item.id !== id));
    setCopyStates((prev) => ({ ...prev, checklist: 'idle' }));
    techGuidanceState.clearValidation();
    blueprintState.reset();
    invalidateDownstream(
      [6, 7],
      'Deliverable removed — re-review Final Brief & Readiness and regenerate prompts.',
      completedSteps,
    );
  };

  const handleQuestionnaireAnswersEdited = () => {
    if (
      questionnaireState.verificationResult !== null ||
      questionnaireState.refinementResult !== null ||
      [3, 4, 5, 6, 7].some((step) =>
        completedSteps.includes(step as WorkflowStepNumber),
      )
    ) {
      questionnaireState.clearVerificationAndRefinement();
      techGuidanceState.clearValidation();
      blueprintState.reset();
      invalidateDownstream(
        [3, 4, 5, 6, 7],
        'Questionnaire answers changed — re-verify and apply answers in Step 3 and re-check downstream steps.',
        completedSteps,
      );
    }
  };

  const handleGenerateFollowUps = async (answers: QuestionnaireAnswer[]) => {
    questionnaireState.clearVerificationAndRefinement();
    techGuidanceState.clearValidation();
    blueprintState.reset();
    invalidateDownstream(
      [3, 4, 5, 6, 7],
      'Follow-up questions generated — answer new questions and re-apply verified answers.',
      completedSteps,
    );
    const result = await questionnaireState.generateFollowUps(
      activeAnalysis,
      answers,
    );
    if (result) {
      setQuestionnaireSession((prev) => {
        const nextQuestions = result.questionnaire.questions;
        const firstUnansweredIdx = nextQuestions.findIndex(
          (q) => !prev.drafts[q.id] || prev.drafts[q.id].status === 'UNANSWERED',
        );
        return {
          drafts: prev.drafts,
          currentIndex: firstUnansweredIdx >= 0 ? firstUnansweredIdx : 0,
          isReviewing: false,
        };
      });
    }
  };

  const handleVerifyQuestionnaire = async (
    submission: QuestionnaireSubmission,
  ) => {
    if (!questionnaireState.questionnaire) {
      return undefined;
    }
    const result = await questionnaireState.verify(
      questionnaireState.questionnaire,
      submission,
      activeAnalysis,
    );
    return result ?? undefined;
  };

  const handleApplyQuestionnaireRefinement = async (
    submission: QuestionnaireSubmission,
  ) => {
    if (!questionnaireState.questionnaire) {
      return;
    }
    const refined = await questionnaireState.applyRefinement(
      activeAnalysis,
      questionnaireState.questionnaire,
      submission,
    );
    if (refined) {
      setActiveAnalysis(refined.refinedBriefAnalysis);
      setEditedBrief(refined.refinedBriefAnalysis.draftBrief);
      setIsBriefEdited(false);
      setUserAddedBriefEntries(EMPTY_USER_ENTRIES);
      setEditableDeliverables(refined.refinedBriefAnalysis.deliverables);
      setCopyStates({ brief: 'idle', checklist: 'idle', questions: 'idle' });
      techGuidanceState.clearGuidanceResults();
      techGuidanceState.syncTimelineFromAnalysis(refined.refinedBriefAnalysis);
      blueprintState.reset();
      clearInvalidatedFlag(3);
      invalidateDownstream(
        [4, 5, 6, 7],
        'Brief refined with updated answers — re-review Technology Selection, Explanations, Final Brief & Readiness, and Development Prompts.',
        completedSteps,
      );
    }
  };

  const readinessMetrics = calculateReadinessMetrics(
    activeAnalysis.readinessAssessment,
  );
  const confirmedTimeline = extractConfirmedClientTimeline(activeAnalysis);
  const prefDurationDays =
    techGuidanceState.preferences.developmentTimeline.durationDays;
  const briefTimelineDurationDays = parseTimelineDurationDays(
    editedBrief.timeline?.trim().toLowerCase().startsWith('to be confirmed')
      ? ''
      : (editedBrief.timeline ?? '').split(/to be confirmed/i)[0],
  );
  const hasPrefTimelineConflict =
    confirmedTimeline !== null &&
    prefDurationDays !== confirmedTimeline.durationDays;
  const hasBriefTimelineConflict =
    confirmedTimeline !== null &&
    briefTimelineDurationDays !== null &&
    briefTimelineDurationDays !== confirmedTimeline.durationDays;
  const hasTimelineConflict =
    hasPrefTimelineConflict || hasBriefTimelineConflict;

  const gapsCount =
    activeAnalysis.unclearRequirements.length +
    activeAnalysis.missingDecisions.length;

  const hasCriticalWorkflowBlockers =
    activeAnalysis.contradictions.length > 0 ||
    hasTimelineConflict ||
    activeAnalysis.clarificationQuestions.some((q) => q.priority === 'HIGH') ||
    activeAnalysis.readinessAssessment.scope !== 'READY' ||
    activeAnalysis.readinessAssessment.deliverables !== 'READY' ||
    activeAnalysis.readinessAssessment.timeline !== 'READY' ||
    activeAnalysis.readinessAssessment.acceptanceCriteria !== 'READY' ||
    editableDeliverables.some((d) => !d.confirmed) ||
    Boolean(
      blueprintState.blueprint?.unresolvedDecisions.some(
        (d) => d.priority === 'HIGH',
      ),
    );
  const hasPendingRequiredStackApprovals =
    techGuidanceState.selections.length === 0 ||
    techGuidanceState.selections.some((sel) => !sel.userApproved);
  const hasDraftPromptPreview = Boolean(
    blueprintState.masterPromptResponse?.masterPrompt?.draftPreview ||
      blueprintState.masterPromptResponse?.masterPrompt
        ?.promptReadinessStatus === 'DRAFT_PREVIEW' ||
      blueprintState.phasedPromptResponse?.phaseWisePrompts?.draftPreview ||
      blueprintState.phasedPromptResponse?.phaseWisePrompts
        ?.promptReadinessStatus === 'DRAFT_PREVIEW' ||
      blueprintState.phasedPromptResponse?.phaseWisePrompts?.prompts.some(
        (phase) =>
          Boolean(phase.blocked) || (phase.blockingReasons?.length ?? 0) > 0,
      ),
  );
  const isFinalDevelopmentReady =
    !hasCriticalWorkflowBlockers &&
    !hasPendingRequiredStackApprovals &&
    !hasDraftPromptPreview;

  const isStep3Complete = Boolean(
    questionnaireState.questionnaire &&
      (questionnaireState.questionnaire.questions.length === 0
        ? reviewedSteps.includes(3)
        : questionnaireState.refinementResult !== null),
  );
  const isStep4Complete = Boolean(
    techGuidanceState.guidance &&
      techGuidanceState.selections.length > 0 &&
      techGuidanceState.selections.every((sel) => sel.userApproved) &&
      techGuidanceState.validationResult?.compatible !== false,
  );
  const isStep7Complete = Boolean(
    blueprintState.blueprint &&
      (blueprintState.masterPromptResponse?.masterPrompt ||
        blueprintState.phasedPromptResponse?.phaseWisePrompts) &&
      isFinalDevelopmentReady,
  );

  const completedSteps: WorkflowStepNumber[] = (
    [1, 2, 3, 4, 5, 6, 7] as WorkflowStepNumber[]
  ).filter((stepNum) => {
    if (invalidatedSteps.includes(stepNum)) {
      return false;
    }
    switch (stepNum) {
      case 3:
        return isStep3Complete;
      case 4:
        return isStep4Complete;
      case 7:
        return isStep7Complete;
      default:
        return reviewedSteps.includes(stepNum);
    }
  });

  const isCurrentStepReviewable =
    currentStep === 1 ||
    currentStep === 2 ||
    currentStep === 5 ||
    currentStep === 6 ||
    (currentStep === 3 &&
      questionnaireState.questionnaire?.questions.length === 0);

  const completedCount = completedSteps.length;
  const completionPercent = Math.round((completedCount / 7) * 100);

  const steps: WorkflowStepDefinition[] = [
    {
      step: 1,
      id: 'confirmed',
      shortLabel: 'Confirmed Requirements',
      title: 'Step 1: Confirmed Requirements',
      helperText:
        'Start with explicitly confirmed client facts and verify exact source quotes via View Source.',
      badgeText: String(activeAnalysis.confirmedRequirements.length),
    },
    {
      step: 2,
      id: 'gaps-conflicts',
      shortLabel: 'Gaps & Conflicts',
      title: 'Step 2: Gaps & Conflicts',
      helperText:
        'Review unclear requirements, missing decisions, and conflicting statements side by side with inline View Source checks.',
      badgeText: String(gapsCount + activeAnalysis.contradictions.length),
    },
    {
      step: 3,
      id: 'questionnaire',
      shortLabel: 'Interactive Questionnaire',
      title: 'Step 3: Interactive Questionnaire',
      helperText:
        'Answer MCQs with simple option explanations, add custom answers, skip or mark Not Sure, and apply verified decisions.',
      badgeText: String(activeAnalysis.clarificationQuestions.length),
    },
    {
      step: 4,
      id: 'tech-selection',
      shortLabel: 'Technology Selection',
      title: 'Step 4: Technology Selection',
      helperText:
        'Set preferences, select or mark unnecessary layers Not Required, validate compatibility, and explicitly approve your stack.',
      badgeText: isStep4Complete
        ? 'Approved'
        : techGuidanceState.guidance
          ? `${techGuidanceState.selections.filter((s) => s.userApproved).length}/${techGuidanceState.selections.length} Approved`
          : 'Required',
    },
    {
      step: 5,
      id: 'tech-explanations',
      shortLabel: 'Technology Explanations',
      title: 'Step 5: Technology Explanations',
      helperText:
        'Read beginner-friendly guides, trade-offs, alternatives, and payment gateway comparisons for every recommended layer.',
      badgeText: techGuidanceState.guidance
        ? String(techGuidanceState.guidance.recommendations.length)
        : 'Pending',
    },
    {
      step: 6,
      id: 'brief-readiness',
      shortLabel: 'Final Brief & Readiness',
      title: 'Step 6: Final Brief & Readiness',
      helperText:
        'Edit and copy your final brief, deliverables checklist with inline evidence, and 6-dimension readiness scores.',
      badgeText: `${readinessMetrics.scorePercent}%`,
    },
    {
      step: 7,
      id: 'prompts',
      shortLabel: 'Development Prompts',
      title: 'Step 7: Development Prompts',
      helperText:
        'Generate and edit copyable Master and Phase-Wise AI coding prompts calibrated to your readiness and approved stack.',
      badgeText: isStep7Complete
        ? 'Complete'
        : blueprintState.blueprint
          ? 'Draft'
          : isBriefEdited
            ? 'Edited'
            : 'Pending',
    },
  ];

  const activeStepConfig = steps[currentStep - 1];
  const nextStepConfig =
    currentStep < 7 ? steps[currentStep] : undefined;
  const prevStepConfig =
    currentStep > 1 ? steps[currentStep - 2] : undefined;

  useEffect(() => {
    if (isStep7Complete) {
      clearInvalidatedFlag(7);
    }
  }, [isStep7Complete]);

  const handleStepKeyDown = (
    event: KeyboardEvent<HTMLButtonElement>,
    index: number,
  ) => {
    let nextIndex: number | null = null;
    if (event.key === 'ArrowRight') {
      nextIndex = (index + 1) % steps.length;
    } else if (event.key === 'ArrowLeft') {
      nextIndex = (index - 1 + steps.length) % steps.length;
    } else if (event.key === 'Home') {
      nextIndex = 0;
    } else if (event.key === 'End') {
      nextIndex = steps.length - 1;
    }
    if (nextIndex !== null) {
      event.preventDefault();
      const targetStep = steps[nextIndex];
      goToStep(targetStep.step);
      document.getElementById(`workflow-step-${targetStep.id}`)?.focus();
    }
  };

  return (
    <section
      aria-label="Brief Analysis Results"
      className="mt-5 space-y-4 border-t border-slate-200 pt-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold tracking-tight text-slate-900">
            Brief Analysis Results
          </h2>
          <p className="text-xs text-slate-600 sm:text-sm">
            Follow this guided workflow to review evidence, resolve gaps, approve technical choices, and generate your final project brief and coding prompts.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Badge
            variant="confirmed"
            label={`Confirmed: ${activeAnalysis.confirmedRequirements.length}`}
          />
          <Badge
            variant="unclear"
            label={`Unclear: ${activeAnalysis.unclearRequirements.length}`}
          />
          <Badge
            variant="missing"
            label={`Missing: ${activeAnalysis.missingDecisions.length}`}
          />
          {activeAnalysis.contradictions.length > 0 && (
            <Badge
              variant="missing"
              label={`Conflicts: ${activeAnalysis.contradictions.length}`}
            />
          )}
          {onResetAnalysis && (
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                setCurrentStep(1);
                setReviewedSteps([]);
                setInvalidatedSteps([]);
                setInvalidationNotice(null);
                setQuestionnaireSession(EMPTY_QUESTIONNAIRE_SESSION);
                setEditedBrief(analysis.draftBrief);
                setIsBriefEdited(false);
                setUserAddedBriefEntries(EMPTY_USER_ENTRIES);
                setEditableDeliverables(analysis.deliverables);
                setNextUserDeliverableIndex(1);
                setCopyStates({ brief: 'idle', checklist: 'idle', questions: 'idle' });
                questionnaireState.reset();
                techGuidanceState.reset(analysis);
                blueprintState.reset();
                onResetAnalysis();
              }}
            >
              Reset Analysis
            </Button>
          )}
        </div>
      </div>

      <CollapsibleOriginalRequest
        originalRequest={activeAnalysis.originalRequest}
        evidence={activeAnalysis.evidence}
      />

      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="info" label={`Viewing Step ${currentStep} of 7`} />
              <span className="text-xs font-medium text-slate-600">
                {completedCount} / 7 Steps Completed
              </span>
              {invalidatedSteps.length > 0 && (
                <Badge
                  variant="unclear"
                  label={`${invalidatedSteps.length} Need Re-review`}
                />
              )}
            </div>
            <h3 className="mt-1.5 text-base font-semibold text-slate-900">
              {activeStepConfig.title}
            </h3>
            <p className="mt-0.5 text-xs text-slate-600 sm:text-sm">
              {activeStepConfig.helperText}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {isCurrentStepReviewable && (
              <Button
                type="button"
                variant={completedSteps.includes(currentStep) ? 'outline' : 'secondary'}
                size="sm"
                onClick={() => markStepReviewed(currentStep)}
              >
                {completedSteps.includes(currentStep)
                  ? `Step ${currentStep} Completed ✓`
                  : `Mark Step ${currentStep} Complete`}
              </Button>
            )}
            <span className="text-xs font-semibold text-blue-700">
              {completionPercent}% Complete
            </span>
          </div>
        </div>

        <div
          role="progressbar"
          aria-label="Guided workflow progress"
          aria-valuenow={completedCount}
          aria-valuemin={0}
          aria-valuemax={7}
          className="mt-3 h-1.5 w-full overflow-hidden rounded-full bg-slate-100"
        >
          <div
            className="h-full rounded-full bg-blue-600"
            style={{ width: `${completionPercent}%` }}
          />
        </div>

        {invalidationNotice && invalidatedSteps.length > 0 && (
          <div
            role="status"
            className="mt-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900"
          >
            <span className="font-semibold">Update Notice: </span>
            {invalidationNotice} (Affected steps: {invalidatedSteps.join(', ')})
          </div>
        )}

        <nav aria-label="Guided workflow steps" className="mt-3.5">
          <ol className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-7">
            {steps.map((stepItem, index) => {
              const isActive = currentStep === stepItem.step;
              const isCompleted = completedSteps.includes(stepItem.step);
              const isInvalidated = invalidatedSteps.includes(stepItem.step);

              return (
                <li key={stepItem.id}>
                  <button
                    id={`workflow-step-${stepItem.id}`}
                    type="button"
                    aria-current={isActive ? 'step' : undefined}
                    onClick={() => goToStep(stepItem.step)}
                    onKeyDown={(event) => handleStepKeyDown(event, index)}
                    className={[
                      'flex w-full flex-col items-start gap-1.5 rounded-lg border px-2.5 py-2 text-left transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                      isActive
                        ? 'border-blue-600 bg-blue-50 text-blue-900'
                        : isCompleted
                          ? 'border-slate-200 bg-white text-slate-900 hover:bg-slate-50'
                          : isInvalidated
                            ? 'border-amber-300 bg-amber-50/70 text-amber-900 hover:bg-amber-50'
                            : 'border-slate-200 bg-slate-50/70 text-slate-700 hover:bg-slate-100',
                    ].join(' ')}
                  >
                    <div className="flex w-full items-center justify-between gap-1.5">
                      <span
                        className={[
                          'inline-flex h-5 min-w-5 items-center justify-center rounded-full px-1 text-[11px] font-semibold',
                          isActive
                            ? 'bg-blue-600 text-white'
                            : isCompleted
                              ? 'bg-emerald-100 text-emerald-800'
                              : isInvalidated
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-slate-200 text-slate-700',
                        ].join(' ')}
                      >
                        {isCompleted ? '✓' : isInvalidated ? '!' : stepItem.step}
                      </span>
                      <span
                        className={[
                          'rounded-full px-1.5 py-0.5 text-[11px] font-medium',
                          isActive
                            ? 'bg-blue-100 text-blue-800'
                            : isInvalidated
                              ? 'bg-amber-100 text-amber-800'
                              : 'bg-slate-100 text-slate-600',
                        ].join(' ')}
                      >
                        {isInvalidated && !isCompleted ? 'Needs Review' : stepItem.badgeText}
                      </span>
                    </div>

                    <span className="text-xs font-medium leading-tight">
                      {stepItem.step}. {stepItem.shortLabel}
                    </span>
                  </button>
                </li>
              );
            })}
          </ol>
        </nav>
      </div>

      <div
        id={`workflow-panel-${activeStepConfig.id}`}
        role="region"
        aria-labelledby={`workflow-step-${activeStepConfig.id}`}
        className="space-y-5"
      >
        {currentStep === 1 && (
          <RequirementsSection
            mode="confirmed"
            confirmedRequirements={activeAnalysis.confirmedRequirements}
            unclearRequirements={activeAnalysis.unclearRequirements}
            missingDecisions={activeAnalysis.missingDecisions}
            originalRequest={activeAnalysis.originalRequest}
            evidence={activeAnalysis.evidence}
          />
        )}

        {currentStep === 2 && (
          <div className="space-y-5">
            <RequirementsSection
              mode="gaps"
              confirmedRequirements={activeAnalysis.confirmedRequirements}
              unclearRequirements={activeAnalysis.unclearRequirements}
              missingDecisions={activeAnalysis.missingDecisions}
              originalRequest={activeAnalysis.originalRequest}
              evidence={activeAnalysis.evidence}
            />
            <ContradictionsPanel
              contradictions={activeAnalysis.contradictions}
              originalRequest={activeAnalysis.originalRequest}
              evidence={activeAnalysis.evidence}
            />
          </div>
        )}

        {currentStep === 3 && (
          <div className="space-y-5">
            {questionnaireState.questionnaire ? (
              <InteractiveQuestionnairePanel
                questionnaire={questionnaireState.questionnaire}
                originalConfirmedRequirements={
                  activeAnalysis.confirmedRequirements
                }
                sessionState={questionnaireSession}
                onSessionStateChange={setQuestionnaireSession}
                focusQuestionTarget={questionFocusTarget}
                onAnswersEdited={handleQuestionnaireAnswersEdited}
                isVerifying={questionnaireState.isVerifying}
                verificationResult={questionnaireState.verificationResult}
                verificationError={questionnaireState.verificationError}
                onVerifyAnswers={handleVerifyQuestionnaire}
                onApplyRefinement={handleApplyQuestionnaireRefinement}
                isRefining={questionnaireState.isRefining}
                refinementResult={questionnaireState.refinementResult}
                refinementError={questionnaireState.refinementError}
                onGenerateFollowUps={(answers) =>
                  handleGenerateFollowUps(answers)
                }
                isGeneratingFollowUps={questionnaireState.isGenerating}
                followUpRound={questionnaireState.followUpRound}
                followUpError={questionnaireState.generationError}
                onRegenerate={() => {
                  setQuestionnaireSession(EMPTY_QUESTIONNAIRE_SESSION);
                  questionnaireState.clearVerificationAndRefinement();
                  blueprintState.reset();
                  invalidateDownstream(
                    [3, 4, 5, 6, 7],
                    'Questions refreshed — answer and apply updated clarifications.',
                    completedSteps,
                  );
                  void questionnaireState.generate(activeAnalysis);
                }}
              />
            ) : (
              <Card
                title="Interactive Clarification Questionnaire"
                subtitle="Primary clarification workflow with MCQs, simple option explanations, custom answers, Skip, Not Sure, and follow-up generation."
                headerAction={
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    isLoading={questionnaireState.isGenerating}
                    loadingText="Generating Questions..."
                    onClick={() =>
                      void questionnaireState.generate(activeAnalysis)
                    }
                  >
                    {questionnaireState.generationError
                      ? 'Retry Questions'
                      : 'Start Interactive Questionnaire'}
                  </Button>
                }
              >
                {questionnaireState.isGenerating ? (
                  <div
                    role="status"
                    aria-live="polite"
                    className="rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-xs text-blue-900"
                  >
                    Building project-specific interactive clarification questions...
                  </div>
                ) : !questionnaireState.generationError ? (
                  <p className="text-xs leading-relaxed text-slate-600">
                    Use interactive questions to answer MCQs directly, read simple option explanations, add custom answers, skip optional items, and generate targeted follow-ups.
                  </p>
                ) : null}
                {questionnaireState.generationError && (
                  <div
                    role="alert"
                    className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
                  >
                    <span>{questionnaireState.generationError}</span>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() =>
                        void questionnaireState.generate(activeAnalysis)
                      }
                    >
                      Retry Questions
                    </Button>
                  </div>
                )}
              </Card>
            )}

            <ClarificationQuestionsPanel
              clarificationQuestions={activeAnalysis.clarificationQuestions}
              onCopyQuestions={() =>
                void handleCopy(
                  'questions',
                  formatQuestionsForCopy(activeAnalysis.clarificationQuestions),
                )
              }
              questionsCopyState={copyStates.questions}
            />
          </div>
        )}

        {currentStep === 4 && (
          <div className="space-y-5">
            <Card
              title="Advisory Technology Stack Guidance"
              subtitle="Configure your experience, budget, timeline, and coding tool, then generate recommendations to select and approve your stack."
              headerAction={
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  isLoading={techGuidanceState.isGenerating}
                  loadingText="Generating Guidance..."
                  onClick={() => {
                    clearInvalidatedFlag(4);
                    clearInvalidatedFlag(5);
                    blueprintState.reset();
                    void techGuidanceState.generate(activeAnalysis);
                  }}
                >
                  {techGuidanceState.guidance
                    ? 'Regenerate Tech Guidance'
                    : 'Get Tech Guidance'}
                </Button>
              }
            >
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <label
                    htmlFor="tech-exp-select"
                    className="block text-xs font-medium text-slate-800"
                  >
                    Experience Level
                  </label>
                  <select
                    id="tech-exp-select"
                    value={techGuidanceState.preferences.experienceLevel}
                    onChange={(e) => {
                      const nextExp = e.target.value as ExperienceLevel;
                      techGuidanceState.setPreferences({
                        ...techGuidanceState.preferences,
                        experienceLevel: nextExp,
                      });
                      blueprintState.reset();
                      if (techGuidanceState.guidance) {
                        techGuidanceState.clearGuidanceResults();
                        invalidateDownstream(
                          [4, 5, 7],
                          'Experience preference changed — regenerate and approve tech guidance.',
                          completedSteps,
                        );
                      }
                    }}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  >
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE">Intermediate</option>
                    <option value="EXPERIENCED">Experienced</option>
                  </select>
                </div>

                <div>
                  <label
                    htmlFor="tech-budget-select"
                    className="block text-xs font-medium text-slate-800"
                  >
                    Budget Tier
                  </label>
                  <select
                    id="tech-budget-select"
                    value={techGuidanceState.preferences.budgetTier}
                    onChange={(e) => {
                      const nextBudget = e.target.value as BudgetTier;
                      techGuidanceState.setPreferences({
                        ...techGuidanceState.preferences,
                        budgetTier: nextBudget,
                      });
                      blueprintState.reset();
                      if (techGuidanceState.guidance) {
                        techGuidanceState.clearGuidanceResults();
                        invalidateDownstream(
                          [4, 5, 7],
                          'Budget tier changed — regenerate and approve tech guidance.',
                          completedSteps,
                        );
                      }
                    }}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  >
                    <option value="LOW">Low / Free Tier</option>
                    <option value="MODERATE">Moderate</option>
                    <option value="HIGH">High</option>
                    <option value="FLEXIBLE">Flexible</option>
                  </select>
                </div>

                <div>
                  <label
                    htmlFor="tech-duration-input"
                    className="block text-xs font-medium text-slate-800"
                  >
                    Target Duration (Days)
                  </label>
                  <input
                    id="tech-duration-input"
                    type="number"
                    min={1}
                    max={1825}
                    value={prefDurationDays}
                    onChange={(e) => {
                      const parsed = Number.parseInt(e.target.value, 10);
                      if (!Number.isFinite(parsed) || parsed < 1) {
                        return;
                      }
                      const clampedDays = Math.min(1825, parsed);
                      const matchesConfirmed =
                        confirmedTimeline !== null &&
                        clampedDays === confirmedTimeline.durationDays;
                      techGuidanceState.setPreferences({
                        ...techGuidanceState.preferences,
                        developmentTimeline: {
                          ...techGuidanceState.preferences.developmentTimeline,
                          durationDays: clampedDays,
                          summary: matchesConfirmed
                            ? buildConfirmedTimelineSummary(clampedDays)
                            : buildCustomTimelineSummary(clampedDays),
                        },
                      });
                      blueprintState.reset();
                      if (techGuidanceState.guidance) {
                        techGuidanceState.clearGuidanceResults();
                        invalidateDownstream(
                          [4, 5, 7],
                          'Target duration changed — regenerate and approve tech guidance.',
                          completedSteps,
                        );
                      }
                    }}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  />
                </div>

                <div>
                  <label
                    htmlFor="tech-tool-select"
                    className="block text-xs font-medium text-slate-800"
                  >
                    AI Coding Tool
                  </label>
                  <select
                    id="tech-tool-select"
                    value={techGuidanceState.preferences.preferredAiTool}
                    onChange={(e) => {
                      techGuidanceState.setPreferences({
                        ...techGuidanceState.preferences,
                        preferredAiTool: e.target.value as AiCodingTool,
                      });
                      blueprintState.reset();
                      invalidateDownstream(
                        [7],
                        'Target AI coding tool changed — regenerate prompts in Step 7.',
                        completedSteps,
                      );
                    }}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
                  >
                    <option value="ANTIGRAVITY">Google Antigravity</option>
                    <option value="CURSOR">Cursor</option>
                    <option value="CLAUDE_CODE">Claude Code</option>
                    <option value="CODEX">OpenAI Codex</option>
                    <option value="GITHUB_COPILOT">GitHub Copilot</option>
                    <option value="GENERIC">Generic AI Coding Tool</option>
                  </select>
                </div>
              </div>

              {confirmedTimeline && !hasTimelineConflict && (
                <p className="mt-2.5 text-xs text-emerald-800">
                  Timeline synced with confirmed client duration:{' '}
                  <strong>
                    {confirmedTimeline.durationDays}{' '}
                    {confirmedTimeline.durationDays === 1 ? 'day' : 'days'}
                  </strong>{' '}
                  (source of truth).
                </p>
              )}

              {confirmedTimeline && hasTimelineConflict && (
                <div
                  role="alert"
                  className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-950"
                >
                  <div>
                    <p className="font-semibold">
                      Timeline conflict detected — explicit approval required
                    </p>
                    <p className="mt-0.5">
                      {hasPrefTimelineConflict
                        ? `Selected developer target (${prefDurationDays} days) conflicts with confirmed client duration (${confirmedTimeline.durationDays} days). `
                        : ''}
                      {hasBriefTimelineConflict
                        ? `Edited brief timeline (${editedBrief.timeline}) differs from confirmed client duration (${confirmedTimeline.durationDays} days). `
                        : ''}
                      Keep the client schedule as source of truth or obtain written approval before overriding.
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      techGuidanceState.syncTimelineFromAnalysis(activeAnalysis);
                      if (hasBriefTimelineConflict) {
                        setEditedBrief((prev) => ({
                          ...prev,
                          timeline: activeAnalysis.draftBrief.timeline,
                        }));
                      }
                    }}
                  >
                    Use Confirmed {confirmedTimeline.durationDays} Days
                  </Button>
                </div>
              )}

              {!confirmedTimeline && (
                <p className="mt-2.5 text-xs text-slate-600">
                  No client duration confirmed yet — using configurable {prefDurationDays}-day planning target until client confirms timeline.
                </p>
              )}

              {techGuidanceState.isGenerating && (
                <div
                  role="status"
                  aria-live="polite"
                  className="mt-3 rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-xs text-blue-900"
                >
                  Preparing beginner-friendly technology recommendations...
                </div>
              )}

              {techGuidanceState.generationError && (
                <div
                  role="alert"
                  className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
                >
                  <span>{techGuidanceState.generationError}</span>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() =>
                      void techGuidanceState.generate(activeAnalysis)
                    }
                  >
                    Retry Guidance
                  </Button>
                </div>
              )}
            </Card>

            {techGuidanceState.guidance && (
              <TechGuidancePanel
                guidance={techGuidanceState.guidance}
                sectionMode="selection"
                onOpenExplanationsStep={() => goToStep(5)}
                selections={techGuidanceState.selections}
                onSelectionChange={(nextSelections) => {
                  clearInvalidatedFlag(4);
                  techGuidanceState.setSelections(nextSelections);
                  blueprintState.reset();
                  invalidateDownstream(
                    [7],
                    'Technology selections updated — regenerate Development Prompts in Step 7.',
                    completedSteps,
                  );
                }}
                selectedPaymentGateway={techGuidanceState.selectedPaymentGateway}
                onSelectPaymentGateway={(gateway) => {
                  clearInvalidatedFlag(4);
                  techGuidanceState.setSelectedPaymentGateway(gateway);
                  blueprintState.reset();
                  invalidateDownstream(
                    [7],
                    'Payment gateway selection updated — regenerate Development Prompts in Step 7.',
                    completedSteps,
                  );
                }}
                onValidateStack={(nextSelections, gateway) => {
                  clearInvalidatedFlag(4);
                  return techGuidanceState.validateSelection(
                    activeAnalysis,
                    nextSelections,
                    gateway,
                  );
                }}
                validationResult={techGuidanceState.validationResult}
                isValidating={techGuidanceState.isValidating}
                validationError={techGuidanceState.validationError}
              />
            )}
          </div>
        )}

        {currentStep === 5 && (
          <div className="space-y-5">
            {techGuidanceState.guidance ? (
              <TechGuidancePanel
                guidance={techGuidanceState.guidance}
                sectionMode="explanations"
                onOpenSelectionStep={() => goToStep(4)}
                selections={techGuidanceState.selections}
                selectedPaymentGateway={techGuidanceState.selectedPaymentGateway}
                onSelectPaymentGateway={(gateway) => {
                  clearInvalidatedFlag(4);
                  techGuidanceState.setSelectedPaymentGateway(gateway);
                  blueprintState.reset();
                  invalidateDownstream(
                    [7],
                    'Payment gateway selection updated — regenerate Development Prompts in Step 7.',
                    completedSteps,
                  );
                }}
              />
            ) : (
              <Card
                title="Technology Explanations & Trade-offs"
                subtitle="Generate advisory recommendations in Step 4 to inspect beginner-friendly explanations, alternatives, and payment gateway comparisons."
                headerAction={
                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      type="button"
                      variant="primary"
                      size="sm"
                      isLoading={techGuidanceState.isGenerating}
                      loadingText="Generating Explanations..."
                      onClick={() => {
                        clearInvalidatedFlag(5);
                        void techGuidanceState.generate(activeAnalysis);
                      }}
                    >
                      Get Tech Guidance
                    </Button>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => goToStep(4)}
                    >
                      Open Technology Selection
                    </Button>
                  </div>
                }
              >
                <p className="text-xs leading-relaxed text-slate-600">
                  No technology guidance has been generated yet. Generate recommendations directly or return to Step 4 to configure your experience, budget, and timeline preferences first.
                </p>
              </Card>
            )}
          </div>
        )}

        {currentStep === 6 && (
          <div className="space-y-5">
            <DraftBriefPanel
              draftBrief={editedBrief}
              isEdited={isBriefEdited}
              userAddedEntries={userAddedBriefEntries}
              onChange={handleBriefChange}
              onAddSectionItem={handleAddBriefSectionItem}
              onRemoveSectionItem={handleRemoveBriefSectionItem}
              onCopyBrief={() =>
                void handleCopy('brief', formatBriefForCopy(editedBrief))
              }
              copyState={copyStates.brief}
              onOpenQuestion={(decision) => {
                setQuestionFocusTarget({
                  id: decision.id,
                  linkedQuestionPrompt: decision.linkedQuestionPrompt,
                  interactiveTopicKey: decision.interactiveTopicKey,
                  nonce: Date.now(),
                });
                goToStep(3);
              }}
            />

            <DeliverablesChecklistPanel
              deliverables={editableDeliverables}
              originalRequest={activeAnalysis.originalRequest}
              evidence={activeAnalysis.evidence}
              onToggleDeliverable={handleToggleDeliverable}
              onUpdateDeliverable={handleUpdateDeliverable}
              onAddDeliverable={handleAddDeliverable}
              onRemoveDeliverable={handleRemoveDeliverable}
              onCopyChecklist={() =>
                void handleCopy(
                  'checklist',
                  formatChecklistForCopy(editableDeliverables),
                )
              }
              checklistCopyState={copyStates.checklist}
            />

            <ReadinessPanel readiness={activeAnalysis.readinessAssessment} />
          </div>
        )}

        {currentStep === 7 && (
          <div className="space-y-5">
            <Card
              title="Final Project Blueprint & AI Coding Prompts"
              subtitle="Generate editable, copyable Master and Phase-Wise AI coding prompts calibrated to your readiness and approved stack."
              headerAction={
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  isLoading={blueprintState.isGeneratingBlueprint}
                  loadingText="Building Blueprint..."
                  onClick={() => {
                    const effectiveAnalysis: BriefAnalysisResponse = {
                      ...activeAnalysis,
                      draftBrief: editedBrief,
                      deliverables: editableDeliverables,
                    };
                    const effectiveTech: SelectedCategoryTech[] =
                      techGuidanceState.selections.length > 0
                        ? techGuidanceState.selections
                        : [
                            {
                              category: 'FRONTEND',
                              selectionSource: 'RECOMMENDED',
                              technologyName: 'React + TypeScript',
                              userApproved: false,
                            },
                            {
                              category: 'BACKEND',
                              selectionSource: 'RECOMMENDED',
                              technologyName: 'Spring Boot (Java 21)',
                              userApproved: false,
                            },
                          ];
                    clearInvalidatedFlag(7);
                    void blueprintState.generateAll(
                      effectiveAnalysis,
                      techGuidanceState.preferences,
                      effectiveTech,
                      techGuidanceState.selectedPaymentGateway,
                    );
                  }}
                >
                  {blueprintState.blueprint
                    ? 'Regenerate Blueprint & Prompts'
                    : 'Generate Blueprint & Prompts'}
                </Button>
              }
            >
              <p className="text-xs leading-relaxed text-slate-600">
                Includes your selected architecture, unresolved decisions, and customizable Master and Phase-Wise prompts without duplicating brief or checklist editors.
              </p>
              {techGuidanceState.selections.filter((s) => s.userApproved).length ===
                0 && (
                <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-amber-200 bg-amber-50/70 px-3 py-2 text-xs text-amber-950">
                  <span>
                    No technologies have been explicitly approved yet — recommended defaults remain unapproved proposals until approved in Step 4.
                  </span>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => goToStep(4)}
                  >
                    Open Technology Selection
                  </Button>
                </div>
              )}
              {blueprintState.isGeneratingBlueprint && (
                <div
                  role="status"
                  aria-live="polite"
                  className="mt-3 rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-xs text-blue-900"
                >
                  Building your structured project blueprint and AI coding prompts...
                </div>
              )}
              {blueprintState.blueprintError && (
                <div
                  role="alert"
                  className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
                >
                  <span>{blueprintState.blueprintError}</span>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      const effectiveAnalysis: BriefAnalysisResponse = {
                        ...activeAnalysis,
                        draftBrief: editedBrief,
                        deliverables: editableDeliverables,
                      };
                      const effectiveTech: SelectedCategoryTech[] =
                        techGuidanceState.selections.length > 0
                          ? techGuidanceState.selections
                          : [
                              {
                                category: 'FRONTEND',
                                selectionSource: 'RECOMMENDED',
                                technologyName: 'React + TypeScript',
                                userApproved: false,
                              },
                              {
                                category: 'BACKEND',
                                selectionSource: 'RECOMMENDED',
                                technologyName: 'Spring Boot (Java 21)',
                                userApproved: false,
                              },
                            ];
                      clearInvalidatedFlag(7);
                      void blueprintState.generateAll(
                        effectiveAnalysis,
                        techGuidanceState.preferences,
                        effectiveTech,
                        techGuidanceState.selectedPaymentGateway,
                      );
                    }}
                  >
                    Retry Blueprint
                  </Button>
                </div>
              )}
            </Card>

            {blueprintState.blueprint && (
              <ProjectBlueprintPanel
                brief={editedBrief}
                deliverables={editableDeliverables}
                readiness={activeAnalysis.readinessAssessment}
                selectedTechnologies={
                  techGuidanceState.selections.length > 0
                    ? techGuidanceState.selections
                    : [
                        {
                          category: 'FRONTEND',
                          selectionSource: 'RECOMMENDED',
                          technologyName: 'React + TypeScript',
                          userApproved: false,
                        },
                        {
                          category: 'BACKEND',
                          selectionSource: 'RECOMMENDED',
                          technologyName: 'Spring Boot (Java 21)',
                          userApproved: false,
                        },
                      ]
                }
                selectedPaymentGateway={techGuidanceState.selectedPaymentGateway}
                blueprint={blueprintState.blueprint}
                sectionMode="prompts"
                masterPromptResponse={blueprintState.masterPromptResponse}
                phasedPromptResponse={blueprintState.phasedPromptResponse}
                isLoadingMasterPrompt={blueprintState.isLoadingMasterPrompt}
                isLoadingPhasedPrompt={blueprintState.isLoadingPhasedPrompt}
                promptError={blueprintState.promptError}
                selectedAiTool={techGuidanceState.preferences.preferredAiTool}
                onSelectAiTool={(tool) =>
                  techGuidanceState.setPreferences({
                    ...techGuidanceState.preferences,
                    preferredAiTool: tool,
                  })
                }
                onRequestPromptMode={(mode, tool) => {
                  const effectiveAnalysis: BriefAnalysisResponse = {
                    ...activeAnalysis,
                    draftBrief: editedBrief,
                    deliverables: editableDeliverables,
                  };
                  return blueprintState.generatePromptMode(
                    effectiveAnalysis,
                    techGuidanceState.preferences,
                    mode,
                    tool,
                  );
                }}
              />
            )}
          </div>
        )}
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-3">
        <Button
          variant="outline"
          size="sm"
          disabled={!prevStepConfig}
          onClick={() => {
            if (prevStepConfig) {
              goToStep(prevStepConfig.step);
            }
          }}
        >
          {prevStepConfig
            ? `Previous: ${prevStepConfig.shortLabel}`
            : 'Previous Step'}
        </Button>

        <span className="text-xs font-medium text-slate-600">
          Step {currentStep} of 7 • {activeStepConfig.shortLabel}
        </span>

        {nextStepConfig ? (
          <Button
            variant="primary"
            size="sm"
            onClick={() => {
              if (isCurrentStepReviewable) {
                markStepReviewed(currentStep);
              }
              goToStep(nextStepConfig.step);
            }}
          >
            {`Next Step: ${nextStepConfig.shortLabel}`}
          </Button>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={isFinalDevelopmentReady ? 'confirmed' : 'unclear'}
              label={
                isFinalDevelopmentReady
                  ? 'Final Step Ready'
                  : 'Draft Preview — Blockers Remain'
              }
            />
            <Button
              variant="outline"
              size="sm"
              onClick={() => goToStep(1)}
            >
              Review from Step 1
            </Button>
          </div>
        )}
      </div>
    </section>
  );
}
