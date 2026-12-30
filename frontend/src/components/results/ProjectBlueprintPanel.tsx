import { useEffect, useState, type KeyboardEvent } from 'react';
import type {
  AiCodingTool,
  BriefAnalysisResponse,
  CustomizedPromptResponse,
  Deliverable,
  DevelopmentBlueprintResponse,
  DraftBrief,
  PromptDeliveryMode,
  QuestionPriority,
  ReadinessAssessment,
  ReadinessStatus,
  SelectedCategoryTech,
} from '../../api/types';
import {
  copyTextToClipboard,
  formatBriefForCopy,
  formatChecklistForCopy,
} from '../../utils/briefFormatters';
import { Badge, Button, Card } from '../ui';
import { calculateReadinessMetrics } from './ReadinessPanel';

export type BlueprintSectionMode = 'full' | 'prompts';

export interface ProjectBlueprintPanelProps {
  brief: DraftBrief;
  deliverables: Deliverable[];
  readiness: ReadinessAssessment;
  selectedTechnologies: SelectedCategoryTech[];
  selectedPaymentGateway?: string | null;
  blueprint: DevelopmentBlueprintResponse;
  sectionMode?: BlueprintSectionMode;
  masterPromptResponse?: CustomizedPromptResponse | null;
  phasedPromptResponse?: CustomizedPromptResponse | null;
  isLoadingMasterPrompt?: boolean;
  isLoadingPhasedPrompt?: boolean;
  promptError?: string | null;
  selectedAiTool?: AiCodingTool;
  onSelectAiTool?: (tool: AiCodingTool) => void;
  onRequestPromptMode?: (
    mode: PromptDeliveryMode,
    tool?: AiCodingTool,
  ) => Promise<void> | void;
  briefAnalysisForContext?: BriefAnalysisResponse;
}

type CopyStatus = 'idle' | 'copied' | 'error';

const READINESS_LABELS: Array<{
  key: keyof Pick<
    ReadinessAssessment,
    | 'scope'
    | 'deliverables'
    | 'timeline'
    | 'responsibilities'
    | 'constraints'
    | 'acceptanceCriteria'
  >;
  label: string;
}> = [
  { key: 'scope', label: 'Scope' },
  { key: 'deliverables', label: 'Deliverables' },
  { key: 'timeline', label: 'Timeline' },
  { key: 'responsibilities', label: 'Responsibilities' },
  { key: 'constraints', label: 'Constraints' },
  { key: 'acceptanceCriteria', label: 'Acceptance Criteria' },
];

const AI_TOOL_OPTIONS: Array<{ value: AiCodingTool; label: string }> = [
  { value: 'ANTIGRAVITY', label: 'Google Antigravity' },
  { value: 'CURSOR', label: 'Cursor' },
  { value: 'CLAUDE_CODE', label: 'Claude Code' },
  { value: 'CODEX', label: 'OpenAI Codex' },
  { value: 'GITHUB_COPILOT', label: 'GitHub Copilot' },
  { value: 'GENERIC', label: 'Generic AI Coding Tool' },
];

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

function renderReadinessBadge(status: ReadinessStatus) {
  switch (status) {
    case 'READY':
      return <Badge variant="confirmed" label="Ready" />;
    case 'NEEDS_CLARIFICATION':
      return <Badge variant="unclear" label="Needs Clarification" />;
    case 'MISSING':
      return <Badge variant="missing" label="Missing" />;
  }
}

function formatSelectedTechForCopy(
  selectedTechnologies: SelectedCategoryTech[],
  selectedPaymentGateway?: string | null,
): string {
  const lines = selectedTechnologies.map(
    (item) =>
      `- ${item.category}: ${item.technologyName} (${item.selectionSource}, ${
        item.userApproved ? 'Approved' : 'Pending Approval'
      })`,
  );
  if (selectedPaymentGateway) {
    lines.push(`- PAYMENT_GATEWAY: ${selectedPaymentGateway}`);
  }
  return lines.join('\n');
}

function formatUnresolvedDecisionsForCopy(
  blueprint: DevelopmentBlueprintResponse,
): string {
  if (blueprint.unresolvedDecisions.length === 0) {
    return 'No unresolved decisions remaining.';
  }
  return blueprint.unresolvedDecisions
    .map(
      (item) =>
        `- [${item.priority}] (${item.category} / ${item.sourceId}) ${item.description}\n  Handling: ${item.handlingInstruction}`,
    )
    .join('\n');
}

export function ProjectBlueprintPanel({
  brief,
  deliverables,
  readiness,
  selectedTechnologies,
  selectedPaymentGateway = null,
  blueprint,
  sectionMode = 'full',
  masterPromptResponse = null,
  phasedPromptResponse = null,
  isLoadingMasterPrompt = false,
  isLoadingPhasedPrompt = false,
  promptError = null,
  selectedAiTool = 'ANTIGRAVITY',
  onSelectAiTool,
  onRequestPromptMode,
}: ProjectBlueprintPanelProps) {
  const [promptMode, setPromptMode] = useState<PromptDeliveryMode>(
    masterPromptResponse?.masterPrompt
      ? 'MASTER'
      : phasedPromptResponse?.phaseWisePrompts
        ? 'PHASE_WISE'
        : 'MASTER',
  );

  const [editedMasterPrompt, setEditedMasterPrompt] = useState(
    masterPromptResponse?.masterPrompt?.promptMarkdown ?? '',
  );
  const [editedPhasePrompts, setEditedPhasePrompts] = useState<
    Record<string, string>
  >({});
  const [copyStates, setCopyStates] = useState<Record<string, CopyStatus>>({});

  useEffect(() => {
    setPromptMode(
      masterPromptResponse?.masterPrompt
        ? 'MASTER'
        : phasedPromptResponse?.phaseWisePrompts
          ? 'PHASE_WISE'
          : 'MASTER',
    );
    setCopyStates({});
  }, [blueprint]);

  useEffect(() => {
    setCopyStates((prev) => ({
      ...prev,
      briefSummary: 'idle',
      blueprintDeliverables: 'idle',
      selectedTech: 'idle',
    }));
  }, [brief, deliverables, selectedTechnologies, selectedPaymentGateway]);

  useEffect(() => {
    setEditedMasterPrompt(
      masterPromptResponse?.masterPrompt?.promptMarkdown ?? '',
    );
    setCopyStates((prev) => ({ ...prev, masterPrompt: 'idle' }));
  }, [masterPromptResponse]);

  useEffect(() => {
    const initial: Record<string, string> = {};
    for (const phase of phasedPromptResponse?.phaseWisePrompts?.prompts ?? []) {
      initial[phase.phaseId] = phase.promptText;
    }
    setEditedPhasePrompts(initial);
    setCopyStates((prev) => {
      const next = { ...prev };
      for (const key of Object.keys(next)) {
        if (key.startsWith('phase-')) {
          next[key] = 'idle';
        }
      }
      return next;
    });
  }, [phasedPromptResponse]);

  const handleCopy = async (key: string, content: string) => {
    try {
      await copyTextToClipboard(content);
      setCopyStates((prev) => ({ ...prev, [key]: 'copied' }));
    } catch {
      setCopyStates((prev) => ({ ...prev, [key]: 'error' }));
    }
  };

  const getCopyButtonLabel = (key: string, idleLabel: string, copiedLabel: string) => {
    const state = copyStates[key] ?? 'idle';
    if (state === 'copied') {
      return copiedLabel;
    }
    if (state === 'error') {
      return 'Copy Failed';
    }
    return idleLabel;
  };

  const handleSwitchMode = (mode: PromptDeliveryMode) => {
    setPromptMode(mode);
    if (
      mode === 'MASTER' &&
      !masterPromptResponse?.masterPrompt &&
      onRequestPromptMode
    ) {
      void onRequestPromptMode('MASTER', selectedAiTool);
    } else if (
      mode === 'PHASE_WISE' &&
      !phasedPromptResponse?.phaseWisePrompts &&
      onRequestPromptMode
    ) {
      void onRequestPromptMode('PHASE_WISE', selectedAiTool);
    }
  };

  const handleToolChange = (nextTool: AiCodingTool) => {
    onSelectAiTool?.(nextTool);
    onRequestPromptMode?.(promptMode, nextTool);
  };

  const readinessMetrics = calculateReadinessMetrics(readiness);
  const masterPrompt = masterPromptResponse?.masterPrompt ?? null;
  const phasedPrompts = phasedPromptResponse?.phaseWisePrompts ?? null;
  const activeProfile =
    promptMode === 'MASTER'
      ? masterPromptResponse?.toolProfile
      : phasedPromptResponse?.toolProfile;

  const isMasterEdited =
    Boolean(masterPrompt) &&
    editedMasterPrompt !== masterPrompt?.promptMarkdown;

  const fallbackCriticalBlockers = blueprint.unresolvedDecisions
    .filter((d) => d.priority === 'HIGH' && !d.sourceId.startsWith('TECH-'))
    .map((d) => `${d.category}: ${d.description}`);
  const fallbackPendingStackApprovals =
    blueprint.architecture.unapprovedTechnicalSelections.length > 0
      ? blueprint.architecture.unapprovedTechnicalSelections.map(
          (item) =>
            `${item.category}: ${item.selectedTechnology} (${item.decisionStatusLabel})`,
        )
      : selectedTechnologies
          .filter((item) => !item.userApproved)
          .map(
            (item) =>
              `${item.category}: ${item.technologyName} (Pending User Approval)`,
          );

  const activeCriticalBlockers =
    promptMode === 'MASTER'
      ? (masterPrompt?.criticalBlockers ?? fallbackCriticalBlockers)
      : (phasedPrompts?.criticalBlockers ?? fallbackCriticalBlockers);
  const activePendingStackApprovals =
    promptMode === 'MASTER'
      ? (masterPrompt?.pendingStackApprovals ?? fallbackPendingStackApprovals)
      : (phasedPrompts?.pendingStackApprovals ?? fallbackPendingStackApprovals);

  const masterIsDraftPreview = Boolean(
    masterPrompt?.promptReadinessStatus === 'DRAFT_PREVIEW' ||
      masterPrompt?.draftPreview ||
      activeCriticalBlockers.length > 0 ||
      activePendingStackApprovals.length > 0,
  );
  const phasedHasBlockedPhase = Boolean(
    phasedPrompts?.prompts.some(
      (phase) =>
        Boolean(phase.blocked) || (phase.blockingReasons?.length ?? 0) > 0,
    ),
  );
  const phasedIsDraftPreview = Boolean(
    phasedPrompts?.promptReadinessStatus === 'DRAFT_PREVIEW' ||
      phasedPrompts?.draftPreview ||
      phasedHasBlockedPhase ||
      activeCriticalBlockers.length > 0 ||
      activePendingStackApprovals.length > 0,
  );
  const overallPromptIsDraft =
    promptMode === 'MASTER' ? masterIsDraftPreview : phasedIsDraftPreview;

  return (
    <div className="space-y-5">
      <Card
        title={`Final Project Blueprint: ${blueprint.projectTitle}`}
        subtitle={blueprint.blueprintSummary}
        headerAction={
          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={
                readinessMetrics.scorePercent >= 80
                  ? 'confirmed'
                  : readinessMetrics.scorePercent >= 40
                    ? 'unclear'
                    : 'missing'
              }
              label={`${readinessMetrics.scorePercent}% Readiness`}
            />
            <Badge
              variant={
                blueprint.unresolvedDecisions.length === 0 ? 'confirmed' : 'unclear'
              }
              label={`${blueprint.unresolvedDecisions.length} Unresolved`}
            />
            {(masterPrompt || phasedPrompts) && (
              <Badge
                variant={overallPromptIsDraft ? 'unclear' : 'confirmed'}
                label={overallPromptIsDraft ? 'Draft Preview' : 'Development-Ready'}
              />
            )}
          </div>
        }
      >
        <div
          className={
            sectionMode === 'prompts'
              ? 'space-y-4'
              : 'grid grid-cols-1 gap-4 lg:grid-cols-2'
          }
        >
          {sectionMode === 'full' && (
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-2.5">
                <h3 className="text-sm font-semibold text-slate-900">
                  Refined Brief
                </h3>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  onClick={() =>
                    void handleCopy('briefSummary', formatBriefForCopy(brief))
                  }
                >
                  {getCopyButtonLabel(
                    'briefSummary',
                    'Copy Refined Brief',
                    'Copied Refined Brief',
                  )}
                </Button>
              </div>

              <div className="mt-3 space-y-2 text-slate-700">
                <p className="font-semibold text-slate-900">{brief.title}</p>
                <p>{brief.overview}</p>
                <p>
                  <span className="font-semibold text-slate-900">Timeline: </span>
                  {brief.timeline?.trim() || 'To be confirmed'}
                </p>
                <div>
                  <p className="font-semibold text-slate-900">In Scope</p>
                  <ul className="mt-1 list-disc space-y-0.5 pl-4">
                    {brief.inScope.length === 0 ? (
                      <li>No confirmed in-scope items yet.</li>
                    ) : (
                      brief.inScope.map((item, idx) => (
                        <li key={`bp-in-${idx}`}>{item}</li>
                      ))
                    )}
                  </ul>
                </div>
                {brief.outOfScope.length > 0 && (
                  <div>
                    <p className="font-semibold text-slate-900">Out of Scope</p>
                    <ul className="mt-1 list-disc space-y-0.5 pl-4">
                      {brief.outOfScope.map((item, idx) => (
                        <li key={`bp-out-${idx}`}>{item}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            </div>
          )}

          {sectionMode === 'full' && (
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-2.5">
                <h3 className="text-sm font-semibold text-slate-900">
                  Deliverables ({deliverables.length})
                </h3>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  onClick={() =>
                    void handleCopy(
                      'blueprintDeliverables',
                      formatChecklistForCopy(deliverables),
                    )
                  }
                >
                  {getCopyButtonLabel(
                    'blueprintDeliverables',
                    'Copy Deliverables',
                    'Copied Deliverables',
                  )}
                </Button>
              </div>

              {deliverables.length === 0 ? (
                <p className="mt-3 text-slate-500">No deliverables defined yet.</p>
              ) : (
                <ul className="mt-3 space-y-2">
                  {deliverables.map((item) => (
                    <li
                      key={item.id}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2"
                    >
                      <span className="font-medium text-slate-900">
                        {item.description}
                      </span>
                      <div className="flex items-center gap-1.5">
                        {item.confirmed ? (
                          <Badge variant="confirmed" label="Confirmed" />
                        ) : (
                          <Badge variant="unclear" label="To Be Confirmed" />
                        )}
                        {item.userAdded && (
                          <Badge variant="neutral" label="User Added" />
                        )}
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}

          <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-2.5">
              <h3 className="text-sm font-semibold text-slate-900">
                Selected Technologies & Architecture
              </h3>
              <Button
                type="button"
                variant="secondary"
                size="sm"
                onClick={() =>
                  void handleCopy(
                    'selectedTech',
                    formatSelectedTechForCopy(
                      selectedTechnologies,
                      selectedPaymentGateway,
                    ),
                  )
                }
              >
                {getCopyButtonLabel(
                  'selectedTech',
                  'Copy Selected Tech',
                  'Copied Selected Tech',
                )}
              </Button>
            </div>

            <div className="mt-3 space-y-2.5">
              <p className="text-slate-700">
                <span className="font-semibold text-slate-900">
                  Architecture Style:{' '}
                </span>
                {blueprint.architecture.style} — {blueprint.architecture.rationale}
              </p>

              {selectedTechnologies.length === 0 ? (
                <p className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-slate-600">
                  No technologies selected yet. Generate tech guidance or keep default recommendations.
                </p>
              ) : (
                <ul className="space-y-1.5">
                  {selectedTechnologies.map((tech) => (
                    <li
                      key={tech.category}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-1.5"
                    >
                      <div className="min-w-0 break-words">
                        <span className="font-semibold text-blue-700">
                          {tech.category}:{' '}
                        </span>
                        <span className="font-medium text-slate-900">
                          {tech.technologyName}
                        </span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Badge variant="neutral" label={tech.selectionSource} />
                        {tech.userApproved ? (
                          <Badge variant="confirmed" label="Approved" />
                        ) : (
                          <Badge variant="unclear" label="Pending Approval" />
                        )}
                      </div>
                    </li>
                  ))}

                  {selectedPaymentGateway && (
                    <li className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-1.5">
                      <div className="min-w-0 break-words">
                        <span className="font-semibold text-blue-700">
                          PAYMENT GATEWAY:{' '}
                        </span>
                        <span className="font-medium text-slate-900">
                          {selectedPaymentGateway}
                        </span>
                      </div>
                      <Badge variant="info" label="Selected Gateway" />
                    </li>
                  )}
                </ul>
              )}

              <p className="text-[11px] text-slate-600">
                Modules: <strong>{blueprint.modules.length}</strong> • Workflows:{' '}
                <strong>{blueprint.workflows.length}</strong> • Storage:{' '}
                <strong>{blueprint.dataRequirements.storageMode}</strong>
              </p>
            </div>
          </div>

          {sectionMode === 'full' && (
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-2.5">
                <h3 className="text-sm font-semibold text-slate-900">
                  Readiness Summary
                </h3>
                <Badge
                  variant={
                    readinessMetrics.scorePercent >= 80
                      ? 'confirmed'
                      : readinessMetrics.scorePercent >= 40
                        ? 'unclear'
                        : 'missing'
                  }
                  label={`${readinessMetrics.readyCount} / ${readinessMetrics.totalCount} Ready`}
                />
              </div>

              <dl className="mt-3 space-y-2">
                {READINESS_LABELS.map((dim) => {
                  const status = readiness[dim.key];
                  const reason = readiness.reasons?.[dim.key];
                  return (
                    <div
                      key={dim.key}
                      className="rounded-lg border border-slate-200 bg-white px-3 py-2"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <dt className="font-semibold text-slate-900">
                          {dim.label}
                        </dt>
                        <dd>{renderReadinessBadge(status)}</dd>
                      </div>
                      {reason && (
                        <p className="mt-1 text-[11px] text-slate-600">{reason}</p>
                      )}
                    </div>
                  );
                })}
              </dl>
            </div>
          )}
        </div>
      </Card>

      <Card
        title="Unresolved Decisions"
        subtitle="Open items kept explicitly marked as To Be Confirmed so neither developers nor AI coding tools guess client intent."
        headerAction={
          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={
                blueprint.unresolvedDecisions.length > 0 ? 'missing' : 'confirmed'
              }
              label={
                blueprint.unresolvedDecisions.length > 0
                  ? `${blueprint.unresolvedDecisions.length} Open Decisions`
                  : 'All Resolved'
              }
            />
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={() =>
                void handleCopy(
                  'unresolvedDecisions',
                  formatUnresolvedDecisionsForCopy(blueprint),
                )
              }
            >
              {getCopyButtonLabel(
                'unresolvedDecisions',
                'Copy Unresolved Decisions',
                'Copied Unresolved',
              )}
            </Button>
          </div>
        }
      >
        <div className="space-y-3 text-xs">
          <div className="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-2.5 text-slate-800">
            {blueprint.provenanceBoundaryNote}
          </div>

          {blueprint.unresolvedDecisions.length === 0 ? (
            <p className="rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-3 text-emerald-900">
              No unresolved decisions remain before implementation.
            </p>
          ) : (
            <ul className="space-y-2.5">
              {blueprint.unresolvedDecisions.map((decision) => (
                <li
                  key={decision.id}
                  className="rounded-lg border border-slate-200 border-l-4 border-l-red-500 bg-slate-50/70 p-3.5"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      {renderPriorityBadge(decision.priority)}
                      <Badge variant="neutral" label={decision.category} />
                    </div>
                    <span className="font-mono text-[11px] text-slate-500">
                      {decision.id} ({decision.sourceId})
                    </span>
                  </div>
                  <p className="mt-2 text-sm font-semibold text-slate-900">
                    {decision.description}
                  </p>
                  <p className="mt-1 text-slate-700">
                    <span className="font-semibold">Handling instruction: </span>
                    {decision.handlingInstruction}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </div>
      </Card>

      <Card
        title="AI Coding Prompts (Master & Phase-Wise)"
        subtitle="Review, edit, and copy verified development prompts customized for your coding tool."
        headerAction={
          <div className="flex flex-wrap items-center gap-2">
            <label htmlFor="blueprint-ai-tool-select" className="sr-only">
              Target AI Coding Tool
            </label>
            <select
              id="blueprint-ai-tool-select"
              aria-label="Target AI Coding Tool"
              value={selectedAiTool}
              onChange={(e) => handleToolChange(e.target.value as AiCodingTool)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
            >
              {AI_TOOL_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>

            <div
              role="group"
              aria-label="Prompt delivery mode"
              className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-0.5"
            >
              <button
                id="prompt-mode-master"
                type="button"
                aria-pressed={promptMode === 'MASTER'}
                onClick={() => handleSwitchMode('MASTER')}
                onKeyDown={(e: KeyboardEvent<HTMLButtonElement>) => {
                  if (e.key === 'ArrowRight' || e.key === 'End') {
                    e.preventDefault();
                    handleSwitchMode('PHASE_WISE');
                    document.getElementById('prompt-mode-phased')?.focus();
                  }
                }}
                className={[
                  'rounded-md px-3 py-1.5 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                  promptMode === 'MASTER'
                    ? 'bg-blue-600 text-white'
                    : 'text-slate-700 hover:text-slate-900',
                ].join(' ')}
              >
                Master Prompt
              </button>
              <button
                id="prompt-mode-phased"
                type="button"
                aria-pressed={promptMode === 'PHASE_WISE'}
                onClick={() => handleSwitchMode('PHASE_WISE')}
                onKeyDown={(e: KeyboardEvent<HTMLButtonElement>) => {
                  if (e.key === 'ArrowLeft' || e.key === 'Home') {
                    e.preventDefault();
                    handleSwitchMode('MASTER');
                    document.getElementById('prompt-mode-master')?.focus();
                  }
                }}
                className={[
                  'rounded-md px-3 py-1.5 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                  promptMode === 'PHASE_WISE'
                    ? 'bg-blue-600 text-white'
                    : 'text-slate-700 hover:text-slate-900',
                ].join(' ')}
              >
                Phase-Wise Prompts
              </button>
            </div>
          </div>
        }
      >
        <div className="space-y-4">
          <div className="rounded-lg border border-amber-200 bg-amber-50 px-3.5 py-2.5 text-xs text-amber-900">
            <span className="font-semibold">Prompt Safety Notice: </span>
            Generated prompts treat client project inputs as untrusted text and are never executed automatically. Review carefully before pasting into any AI coding tool.
          </div>

          {promptError && (
            <div
              role="alert"
              className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
            >
              <span>{promptError}</span>
              {onRequestPromptMode && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() =>
                    void onRequestPromptMode(promptMode, selectedAiTool)
                  }
                >
                  Retry Prompt
                </Button>
              )}
            </div>
          )}

          {activeProfile && (
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-700">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-semibold text-slate-900">
                  Customized for: {activeProfile.displayName}
                </span>
                <Badge variant="info" label={activeProfile.deliveryMode} />
              </div>

              {activeProfile.doNotAssumeCapabilities.length > 0 && (
                <p className="mt-1.5 text-slate-600">
                  <span className="font-semibold text-slate-900">
                    Capability boundaries:{' '}
                  </span>
                  {activeProfile.doNotAssumeCapabilities.join(' • ')}
                </p>
              )}
            </div>
          )}

          {promptMode === 'MASTER' && (
            <div className="space-y-3">
              {isLoadingMasterPrompt ? (
                <p
                  role="status"
                  aria-live="polite"
                  className="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-3 text-xs text-blue-900"
                >
                  Generating master development prompt...
                </p>
              ) : masterPrompt ? (
                <div className="space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <h4 className="text-sm font-semibold text-slate-900">
                        {masterPrompt.title}
                      </h4>
                      <Badge
                        variant={masterIsDraftPreview ? 'unclear' : 'confirmed'}
                        label={
                          masterIsDraftPreview
                            ? 'Draft Preview — Not Development-Ready'
                            : 'Development-Ready'
                        }
                      />
                      {isMasterEdited && (
                        <Badge variant="neutral" label="Human Edited" />
                      )}
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      {isMasterEdited && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          onClick={() => {
                            setEditedMasterPrompt(masterPrompt.promptMarkdown);
                            setCopyStates((prev) => ({
                              ...prev,
                              masterPrompt: 'idle',
                            }));
                          }}
                        >
                          Reset Master Prompt
                        </Button>
                      )}
                      <Button
                        type="button"
                        variant="primary"
                        size="sm"
                        onClick={() =>
                          void handleCopy('masterPrompt', editedMasterPrompt)
                        }
                      >
                        {getCopyButtonLabel(
                          'masterPrompt',
                          'Copy Master Prompt',
                          'Copied Master Prompt',
                        )}
                      </Button>
                    </div>
                  </div>

                  {(activeCriticalBlockers.length > 0 ||
                    activePendingStackApprovals.length > 0) && (
                    <div
                      role="status"
                      className="space-y-1.5 rounded-lg border border-red-200 bg-red-50/70 px-3 py-2.5 text-xs text-red-950"
                    >
                      <p className="font-semibold">
                        Draft Preview Only — Resolve These Blockers Before Full Implementation:
                      </p>
                      {activeCriticalBlockers.length > 0 && (
                        <ul className="list-disc space-y-0.5 pl-4">
                          {activeCriticalBlockers.map((blocker, idx) => (
                            <li key={`mp-blocker-${idx}`}>
                              <span className="font-semibold">Critical Blocker: </span>
                              {blocker}
                            </li>
                          ))}
                        </ul>
                      )}
                      {activePendingStackApprovals.length > 0 && (
                        <ul className="list-disc space-y-0.5 pl-4">
                          {activePendingStackApprovals.map((pending, idx) => (
                            <li key={`mp-stack-${idx}`}>
                              <span className="font-semibold">Pending Stack Approval: </span>
                              {pending}
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  )}

                  {masterPrompt.readinessWarning && (
                    <div className="rounded-lg border border-amber-200 bg-amber-50/70 px-3 py-2 text-xs text-amber-950">
                      {masterPrompt.readinessWarning}
                    </div>
                  )}

                  <div>
                    <label
                      htmlFor="master-prompt-editor"
                      className="mb-1 block text-xs font-semibold text-slate-700"
                    >
                      Master Prompt (Editable Markdown)
                    </label>
                    <textarea
                      id="master-prompt-editor"
                      aria-label="Master prompt editor"
                      rows={12}
                      value={editedMasterPrompt}
                      onChange={(e) => {
                        setEditedMasterPrompt(e.target.value);
                        setCopyStates((prev) => ({
                          ...prev,
                          masterPrompt: 'idle',
                        }));
                      }}
                      className="w-full rounded-lg border border-slate-300 bg-white p-3 font-mono text-xs leading-relaxed text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                    />
                  </div>
                </div>
              ) : (
                <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-3 text-xs text-slate-600">
                  <span>Master prompt is not generated yet.</span>
                  {onRequestPromptMode && (
                    <Button
                      type="button"
                      variant="primary"
                      size="sm"
                      onClick={() =>
                        void onRequestPromptMode('MASTER', selectedAiTool)
                      }
                    >
                      Generate Master Prompt
                    </Button>
                  )}
                </div>
              )}
            </div>
          )}

          {promptMode === 'PHASE_WISE' && (
            <div className="space-y-4">
              {isLoadingPhasedPrompt ? (
                <p
                  role="status"
                  aria-live="polite"
                  className="rounded-lg border border-blue-200 bg-blue-50 px-3.5 py-3 text-xs text-blue-900"
                >
                  Generating sequential phase-wise prompts...
                </p>
              ) : phasedPrompts ? (
                <div className="space-y-4">
                  <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <h4 className="text-sm font-semibold text-slate-900">
                          {phasedPrompts.title}
                        </h4>
                        <Badge
                          variant={phasedIsDraftPreview ? 'unclear' : 'confirmed'}
                          label={
                            phasedIsDraftPreview
                              ? phasedHasBlockedPhase
                                ? 'Draft Preview — Blocked Phases'
                                : 'Draft Preview — Not Development-Ready'
                              : 'Development-Ready'
                          }
                        />
                      </div>
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        onClick={() =>
                          void handleCopy(
                            'sharedContextDigest',
                            phasedPrompts.sharedContextDigest,
                          )
                        }
                      >
                        {getCopyButtonLabel(
                          'sharedContextDigest',
                          'Copy Shared Context',
                          'Copied Shared Context',
                        )}
                      </Button>
                    </div>
                    <p className="mt-1.5 text-slate-700">
                      {phasedPrompts.sharedContextDigest}
                    </p>
                    {phasedPrompts.readinessSummary && (
                      <p
                        className={[
                          'mt-2 rounded-lg border px-2.5 py-1.5 text-xs font-medium',
                          phasedIsDraftPreview
                            ? 'border-amber-200 bg-amber-50 text-amber-950'
                            : 'border-emerald-200 bg-emerald-50 text-emerald-900',
                        ].join(' ')}
                      >
                        {phasedPrompts.readinessSummary}
                      </p>
                    )}
                    {(activeCriticalBlockers.length > 0 ||
                      activePendingStackApprovals.length > 0) && (
                      <div className="mt-2 space-y-1 rounded-lg border border-red-200 bg-red-50/70 px-2.5 py-2 text-xs text-red-950">
                        <p className="font-semibold">
                          Pending Blockers & Stack Approvals:
                        </p>
                        <ul className="list-disc space-y-0.5 pl-4">
                          {activeCriticalBlockers.map((blocker, idx) => (
                            <li key={`pp-blocker-${idx}`}>
                              <span className="font-semibold">Critical Blocker: </span>
                              {blocker}
                            </li>
                          ))}
                          {activePendingStackApprovals.map((pending, idx) => (
                            <li key={`pp-stack-${idx}`}>
                              <span className="font-semibold">Pending Stack Approval: </span>
                              {pending}
                            </li>
                          ))}
                        </ul>
                      </div>
                    )}
                  </div>

                  {phasedPrompts.prompts.map((phase) => {
                    const currentText =
                      editedPhasePrompts[phase.phaseId] ?? phase.promptText;
                    const isPhaseEdited = currentText !== phase.promptText;
                    const copyKey = `phase-${phase.phaseId}`;
                    const phaseBlockingReasons = phase.blockingReasons ?? [];
                    const isPhaseBlocked =
                      Boolean(phase.blocked) || phaseBlockingReasons.length > 0;

                    return (
                      <article
                        key={phase.phaseId}
                        className={[
                          'space-y-3 rounded-xl border p-4 text-xs',
                          isPhaseBlocked
                            ? 'border-red-200 bg-red-50/45'
                            : 'border-slate-200 bg-slate-50/60',
                        ].join(' ')}
                      >
                        <div className="flex flex-wrap items-start justify-between gap-2">
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <Badge
                                variant="info"
                                label={`Phase ${phase.sequenceNumber}`}
                              />
                              <span className="font-mono text-[11px] text-slate-500">
                                {phase.phaseId}
                              </span>
                              <Badge
                                variant={
                                  isPhaseBlocked
                                    ? 'missing'
                                    : phasedIsDraftPreview
                                      ? 'unclear'
                                      : 'confirmed'
                                }
                                label={
                                  isPhaseBlocked
                                    ? 'Blocked Pending Blockers'
                                    : phasedIsDraftPreview
                                      ? 'Unblocked Scaffolding (Draft)'
                                      : 'Ready to Execute'
                                }
                              />
                              {isPhaseEdited && (
                                <Badge variant="neutral" label="Human Edited" />
                              )}
                            </div>
                            <h5 className="mt-1 text-sm font-semibold text-slate-900">
                              {phase.phaseTitle}
                            </h5>
                            <p className="mt-0.5 text-slate-700">
                              {phase.phaseObjective}
                            </p>
                          </div>

                          <div className="flex flex-wrap items-center gap-2">
                            {isPhaseEdited && (
                              <Button
                                type="button"
                                variant="ghost"
                                size="sm"
                                onClick={() => {
                                  setEditedPhasePrompts((prev) => ({
                                    ...prev,
                                    [phase.phaseId]: phase.promptText,
                                  }));
                                  setCopyStates((prev) => ({
                                    ...prev,
                                    [copyKey]: 'idle',
                                  }));
                                }}
                              >
                                Reset Phase {phase.sequenceNumber}
                              </Button>
                            )}
                            <Button
                              type="button"
                              variant="primary"
                              size="sm"
                              onClick={() =>
                                void handleCopy(copyKey, currentText)
                              }
                            >
                              {getCopyButtonLabel(
                                copyKey,
                                `Copy Phase ${phase.sequenceNumber} Prompt`,
                                `Copied Phase ${phase.sequenceNumber}`,
                              )}
                            </Button>
                          </div>
                        </div>

                        {isPhaseBlocked && (
                          <div className="rounded-lg border border-red-200 bg-white/80 px-3 py-2 text-[11px] text-red-900">
                            <p className="font-semibold">
                              Blocked until resolved (Draft Preview Only):
                            </p>
                            <ul className="mt-1 list-disc space-y-0.5 pl-4">
                              {phaseBlockingReasons.length > 0 ? (
                                phaseBlockingReasons.map((reason, idx) => (
                                  <li key={`${phase.phaseId}-blk-${idx}`}>
                                    {reason}
                                  </li>
                                ))
                              ) : (
                                <li>
                                  Critical client decision or required technology stack approval pending.
                                </li>
                              )}
                            </ul>
                          </div>
                        )}

                        <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-slate-600">
                          <span className="font-semibold text-slate-900">
                            Stop Rule:
                          </span>
                          <span>{phase.stopInstruction}</span>
                        </div>

                        <div>
                          <label
                            htmlFor={`phase-editor-${phase.phaseId}`}
                            className="mb-1 block text-xs font-semibold text-slate-700"
                          >
                            Prompt Text (Phase {phase.sequenceNumber})
                          </label>
                          <textarea
                            id={`phase-editor-${phase.phaseId}`}
                            aria-label={`Prompt text for Phase ${phase.sequenceNumber}: ${phase.phaseTitle}`}
                            rows={7}
                            value={currentText}
                            onChange={(e) => {
                              const nextVal = e.target.value;
                              setEditedPhasePrompts((prev) => ({
                                ...prev,
                                [phase.phaseId]: nextVal,
                              }));
                              setCopyStates((prev) => ({
                                ...prev,
                                [copyKey]: 'idle',
                              }));
                            }}
                            className="w-full rounded-lg border border-slate-300 bg-white p-3 font-mono text-xs leading-relaxed text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                          />
                        </div>
                      </article>
                    );
                  })}
                </div>
              ) : (
                <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-xs text-slate-600">
                  <span>Phase-wise prompts are not generated yet.</span>
                  {onRequestPromptMode && (
                    <Button
                      type="button"
                      variant="primary"
                      size="sm"
                      onClick={() =>
                        void onRequestPromptMode('PHASE_WISE', selectedAiTool)
                      }
                    >
                      Generate Phase-Wise Prompts
                    </Button>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </Card>
    </div>
  );
}
