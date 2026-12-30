import { useState } from 'react';
import type {
  ClarificationQuestion,
  QuestionPriority,
} from '../../api/types';
import { Badge, Button, Card } from '../ui';

export interface ClarificationQuestionsPanelProps {
  clarificationQuestions: ClarificationQuestion[];
  onCopyQuestions: () => void;
  questionsCopyState: 'idle' | 'copied' | 'error';
}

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

export function ClarificationQuestionsPanel({
  clarificationQuestions,
  onCopyQuestions,
  questionsCopyState,
}: ClarificationQuestionsPanelProps) {
  const [isExpanded, setIsExpanded] = useState(false);

  return (
    <Card
      title="Clarification Questions"
      subtitle="Legacy text-only question list (collapsed by default — use the Interactive Questionnaire above as your primary clarification workflow)."
      headerAction={
        <div className="flex flex-wrap items-center gap-2">
          <Badge variant="info" label="Legacy Text-Only" />
          <Badge
            variant="neutral"
            label={`${clarificationQuestions.length} Questions`}
          />
          <Button variant="secondary" size="sm" onClick={onCopyQuestions}>
            {questionsCopyState === 'copied'
              ? 'Copied Questions'
              : questionsCopyState === 'error'
                ? 'Copy Failed'
                : 'Copy Questions'}
          </Button>
          {clarificationQuestions.length > 0 && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              aria-expanded={isExpanded}
              aria-controls="legacy-clarification-questions-list"
              onClick={() => setIsExpanded((prev) => !prev)}
            >
              {isExpanded ? 'Hide Legacy Questions' : 'Show Legacy Questions'}
            </Button>
          )}
        </div>
      }
    >
      {clarificationQuestions.length === 0 ? (
        <p className="rounded-xl border border-emerald-200 bg-emerald-50/60 px-3.5 py-3 text-xs text-emerald-900">
          No clarification questions required for this request.
        </p>
      ) : !isExpanded ? (
        <p className="text-xs text-slate-600">
          Collapsed to keep focus on the interactive questionnaire above. Use{' '}
          <strong>Copy Questions</strong> anytime or click{' '}
          <strong>Show Legacy Questions</strong> to view the plain text list.
        </p>
      ) : (
        <ul id="legacy-clarification-questions-list" className="space-y-2.5">
          {clarificationQuestions.map((q) => (
            <li
              key={q.id}
              className="rounded-lg border border-slate-200 bg-slate-50/70 p-3"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                {renderPriorityBadge(q.priority)}
                <span className="font-mono text-[11px] text-slate-500">
                  {q.id}
                </span>
              </div>

              <p className="mt-2 text-sm font-medium text-slate-900">
                {q.question}
              </p>

              <p className="mt-1 text-xs leading-relaxed text-slate-600">
                {q.reason}
              </p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
