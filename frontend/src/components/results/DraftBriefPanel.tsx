import { useState, type FormEvent } from 'react';
import type { DraftBrief, OpenBriefDecision, QuestionPriority } from '../../api/types';
import { Badge, Button, Card, Textarea } from '../ui';

export type BriefListSectionKey =
  | 'inScope'
  | 'outOfScope'
  | 'constraints'
  | 'acceptanceCriteria'
  | 'responsibilities'
  | 'designAndPerformance';

interface DraftBriefPanelProps {
  draftBrief: DraftBrief;
  isEdited: boolean;
  userAddedEntries: Record<BriefListSectionKey, string[]>;
  onChange: (updated: DraftBrief) => void;
  onAddSectionItem: (section: BriefListSectionKey, value: string) => void;
  onRemoveSectionItem: (section: BriefListSectionKey, index: number) => void;
  onCopyBrief: () => void;
  copyState: 'idle' | 'copied' | 'error';
  onOpenQuestion?: (decision: OpenBriefDecision) => void;
}

function isToBeConfirmed(text: string | null | undefined): boolean {
  if (!text) {
    return true;
  }
  return text.trim().toLowerCase().startsWith('to be confirmed');
}

const LIST_SECTIONS: Array<{
  key: BriefListSectionKey;
  title: string;
  emptyLabel: string;
  addPlaceholder: string;
}> = [
  {
    key: 'inScope',
    title: 'In Scope',
    emptyLabel: 'No confirmed in-scope items yet.',
    addPlaceholder: 'Add in-scope item...',
  },
  {
    key: 'outOfScope',
    title: 'Out of Scope',
    emptyLabel: 'No explicit exclusions specified.',
    addPlaceholder: 'Add out-of-scope exclusion...',
  },
  {
    key: 'constraints',
    title: 'Constraints',
    emptyLabel: 'To be confirmed',
    addPlaceholder: 'Add constraint...',
  },
  {
    key: 'acceptanceCriteria',
    title: 'Acceptance Criteria',
    emptyLabel: 'To be confirmed',
    addPlaceholder: 'Add acceptance criterion...',
  },
  {
    key: 'responsibilities',
    title: 'Responsibilities',
    emptyLabel: 'To be confirmed',
    addPlaceholder: 'Add client or team responsibility...',
  },
  {
    key: 'designAndPerformance',
    title: 'Design & Performance',
    emptyLabel: 'To be confirmed',
    addPlaceholder: 'Add design or performance expectation...',
  },
];

function renderDecisionPriorityBadge(priority: QuestionPriority) {
  switch (priority) {
    case 'HIGH':
      return <Badge variant="missing" label="High Priority" />;
    case 'MEDIUM':
      return <Badge variant="unclear" label="Medium Priority" />;
    case 'LOW':
      return <Badge variant="info" label="Low Priority" />;
  }
}

export function DraftBriefPanel({
  draftBrief,
  isEdited,
  userAddedEntries,
  onChange,
  onAddSectionItem,
  onRemoveSectionItem,
  onCopyBrief,
  copyState,
  onOpenQuestion,
}: DraftBriefPanelProps) {
  const [isEditing, setIsEditing] = useState(false);
  const [newItems, setNewItems] = useState<Record<BriefListSectionKey, string>>({
    inScope: '',
    outOfScope: '',
    constraints: '',
    acceptanceCriteria: '',
    responsibilities: '',
    designAndPerformance: '',
  });

  const timelineValue = draftBrief.timeline || 'To be confirmed';

  const handleListItemUpdate = (
    section: BriefListSectionKey,
    index: number,
    value: string,
  ) => {
    const nextList = [...(draftBrief[section] ?? [])];
    nextList[index] = value;
    onChange({
      ...draftBrief,
      [section]: nextList,
    });
  };

  const handleAddSubmit = (
    event: FormEvent,
    section: BriefListSectionKey,
  ) => {
    event.preventDefault();
    const trimmed = newItems[section].trim();
    if (!trimmed) {
      return;
    }
    onAddSectionItem(section, trimmed);
    setNewItems((prev) => ({ ...prev, [section]: '' }));
  };

  return (
    <Card
      title="Draft Project Brief"
      subtitle="Editable structured brief synthesized from validated requirements."
      headerAction={
        <div className="flex flex-wrap items-center gap-2">
          <Badge variant="confirmed" label="Draft Ready" />
          {isEdited && <Badge variant="neutral" label="Human Edited" />}
          <Button
            variant="outline"
            size="sm"
            onClick={() => setIsEditing((prev) => !prev)}
          >
            {isEditing ? 'Done Editing' : 'Edit Brief'}
          </Button>
          <Button variant="secondary" size="sm" onClick={onCopyBrief}>
            {copyState === 'copied'
              ? 'Copied Brief'
              : copyState === 'error'
                ? 'Copy Failed'
                : 'Copy Brief'}
          </Button>
        </div>
      }
    >
      <div className="space-y-4">
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
          {isEditing ? (
            <div className="space-y-3">
              <div className="space-y-1">
                <label
                  htmlFor="brief-title-input"
                  className="block text-xs font-semibold uppercase tracking-wider text-slate-600"
                >
                  Brief Title
                </label>
                <input
                  id="brief-title-input"
                  type="text"
                  value={draftBrief.title}
                  onChange={(e) =>
                    onChange({ ...draftBrief, title: e.target.value })
                  }
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
                />
              </div>

              <Textarea
                label="Brief Overview"
                value={draftBrief.overview}
                rows={3}
                onChange={(e) =>
                  onChange({ ...draftBrief, overview: e.target.value })
                }
              />
            </div>
          ) : (
            <>
              <h3 className="text-base font-semibold text-slate-900">
                {draftBrief.title}
              </h3>
              <p className="mt-1 text-sm leading-relaxed text-slate-700">
                {draftBrief.overview}
              </p>
            </>
          )}
        </div>

        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <label
              htmlFor={isEditing ? 'brief-timeline-input' : undefined}
              className="text-xs font-semibold uppercase tracking-wider text-slate-600"
            >
              Timeline
            </label>
            {isToBeConfirmed(timelineValue) && (
              <Badge variant="unclear" label="To Be Confirmed" />
            )}
          </div>
          {isEditing ? (
            <input
              id="brief-timeline-input"
              type="text"
              value={draftBrief.timeline ?? ''}
              placeholder="To be confirmed"
              onChange={(e) =>
                onChange({ ...draftBrief, timeline: e.target.value })
              }
              className="mt-2 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          ) : (
            <p className="mt-1.5 text-sm font-medium text-slate-900">
              {timelineValue}
            </p>
          )}
        </div>

        <div className="grid grid-cols-1 gap-3.5 md:grid-cols-2">
          {LIST_SECTIONS.map((section) => {
            const items = draftBrief[section.key] ?? [];
            const userAddedSet = new Set(userAddedEntries[section.key] ?? []);

            return (
              <div
                key={section.key}
                className="rounded-lg border border-slate-200 bg-slate-50 p-3.5"
              >
                <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                  {section.title}
                </h3>

                {items.length === 0 ? (
                  <p className="mt-2 text-xs text-slate-500">
                    {section.emptyLabel}
                  </p>
                ) : (
                  <ul className="mt-2 space-y-2">
                    {items.map((item, idx) => {
                      const isUserAdded = userAddedSet.has(item);
                      return (
                        <li
                          key={`${section.key}-${idx}`}
                          className={[
                            'flex flex-wrap items-center justify-between gap-2 rounded-lg text-sm text-slate-800',
                            isUserAdded
                              ? 'border border-blue-200 bg-blue-50/50 px-2.5 py-1.5'
                              : '',
                          ]
                            .filter(Boolean)
                            .join(' ')}
                        >
                          {isEditing ? (
                            <div className="flex w-full items-center gap-2">
                              <input
                                type="text"
                                aria-label={`${section.title} item ${idx + 1}`}
                                value={item}
                                onChange={(e) =>
                                  handleListItemUpdate(
                                    section.key,
                                    idx,
                                    e.target.value,
                                  )
                                }
                                className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs text-slate-900 focus:border-blue-600 focus:outline-none"
                              />
                              <Button
                                variant="ghost"
                                size="sm"
                                aria-label={`Remove ${section.title} item ${idx + 1}`}
                                onClick={() =>
                                  onRemoveSectionItem(section.key, idx)
                                }
                              >
                                Remove
                              </Button>
                            </div>
                          ) : (
                            <>
                              <span>• {item}</span>
                              <div className="flex items-center gap-1.5">
                                {isUserAdded && (
                                  <Badge variant="neutral" label="User Added" />
                                )}
                                {isToBeConfirmed(item) && (
                                  <Badge
                                    variant="unclear"
                                    label="To Be Confirmed"
                                  />
                                )}
                              </div>
                            </>
                          )}
                        </li>
                      );
                    })}
                  </ul>
                )}

                {isEditing && (
                  <form
                    onSubmit={(e) => handleAddSubmit(e, section.key)}
                    className="mt-3 flex flex-wrap items-center gap-2"
                  >
                    <input
                      type="text"
                      aria-label={`Add ${section.title}`}
                      placeholder={section.addPlaceholder}
                      value={newItems[section.key]}
                      onChange={(e) =>
                        setNewItems((prev) => ({
                          ...prev,
                          [section.key]: e.target.value,
                        }))
                      }
                      className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 focus:border-blue-600 focus:outline-none"
                    />
                    <Button type="submit" variant="outline" size="sm">
                      Add
                    </Button>
                  </form>
                )}
              </div>
            );
          })}
        </div>
        {(draftBrief.openDecisions?.length ?? 0) > 0 && (
          <div
            aria-label="Open Brief Decisions"
            className="rounded-lg border border-slate-200 bg-slate-50 p-3.5"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                Open Decisions ({draftBrief.openDecisions?.length ?? 0})
              </h3>
              <Badge
                variant="unclear"
                label="Linked to Interactive Questions"
              />
            </div>

            <ul className="mt-2.5 space-y-2">
              {draftBrief.openDecisions?.map((decision) => (
                <li
                  key={decision.id}
                  className="flex flex-col gap-2 rounded-lg border border-slate-200 bg-white p-3 sm:flex-row sm:items-center sm:justify-between"
                >
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-1.5">
                      {renderDecisionPriorityBadge(decision.priority)}
                      <Badge
                        variant={
                          decision.classification === 'MISSING'
                            ? 'missing'
                            : 'unclear'
                        }
                        label={
                          decision.classification === 'MISSING'
                            ? 'Missing'
                            : 'Unclear'
                        }
                      />
                      <Badge variant="neutral" label={decision.category} />
                      {decision.linkedQuestionId && (
                        <span className="font-mono text-[11px] font-medium text-blue-700">
                          {decision.linkedQuestionId}
                        </span>
                      )}
                    </div>
                    <p className="text-sm font-medium text-slate-900">
                      {decision.description}
                    </p>
                    {decision.linkedQuestionPrompt && (
                      <p className="text-xs text-slate-600">
                        <span className="font-medium text-slate-700">
                          Interactive question:{' '}
                        </span>
                        {decision.linkedQuestionPrompt}
                      </p>
                    )}
                  </div>

                  {onOpenQuestion && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => onOpenQuestion(decision)}
                    >
                      Answer in Questionnaire
                    </Button>
                  )}
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </Card>
  );
}
