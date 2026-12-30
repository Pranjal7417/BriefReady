import type { Contradiction, EvidenceItem } from '../../api/types';
import { Badge, Card } from '../ui';
import { InlineSourceViewer } from './InlineSourceViewer';

interface ContradictionsPanelProps {
  contradictions: Contradiction[];
  originalRequest?: string;
  evidence?: EvidenceItem[];
}

export function ContradictionsPanel({
  contradictions,
  originalRequest,
  evidence = [],
}: ContradictionsPanelProps) {
  const conflictCount = contradictions.length;

  return (
    <Card
      title="Contradictions & Scope Risks"
      subtitle="Conflicting statements flagged neutrally for client clarification without picking a winner."
      headerAction={
        <Badge
          variant={conflictCount > 0 ? 'missing' : 'confirmed'}
          label={
            conflictCount > 0
              ? `${conflictCount} Conflict${conflictCount === 1 ? '' : 's'}`
              : 'No Conflicts'
          }
        />
      }
    >
      {conflictCount === 0 ? (
        <p className="rounded-xl border border-emerald-200 bg-emerald-50/60 px-3.5 py-3 text-xs text-emerald-900">
          No conflicting statements detected in this client request.
        </p>
      ) : (
        <ul className="space-y-4">
          {contradictions.map((conflict) => (
            <li
              key={conflict.id}
              className="rounded-lg border border-slate-200 border-l-4 border-l-red-500 bg-slate-50/70 p-3.5"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <Badge variant="missing" label="Conflict Detected" />
                <span className="font-mono text-[11px] text-slate-500">
                  {conflict.id}
                </span>
              </div>

              <p className="mt-2 text-sm font-semibold text-slate-900">
                {conflict.description}
              </p>

              <p className="mt-1 text-xs leading-relaxed text-slate-600">
                Impact: {conflict.impact}
              </p>

              <div className="mt-3 grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                {conflict.conflictingStatements.map((statement, index) => (
                  <div
                    key={`${conflict.id}-stmt-${index}`}
                    className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs text-slate-900"
                  >
                    <span className="mb-1 block text-[11px] font-semibold uppercase tracking-wider text-red-700">
                      Statement {index + 1}
                    </span>
                    <blockquote className="italic">“{statement}”</blockquote>
                    <InlineSourceViewer
                      quote={statement}
                      originalRequest={originalRequest}
                      evidenceItems={evidence}
                      itemLabel={`${conflict.id} Statement ${index + 1}`}
                    />
                  </div>
                ))}
              </div>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
