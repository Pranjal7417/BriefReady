import type { EvidenceItem, Requirement } from '../../api/types';
import { Badge, Card } from '../ui';
import { InlineSourceViewer } from './InlineSourceViewer';

export type RequirementsViewMode = 'all' | 'confirmed' | 'gaps';

interface RequirementsSectionProps {
  confirmedRequirements: Requirement[];
  unclearRequirements: Requirement[];
  missingDecisions: Requirement[];
  originalRequest?: string;
  evidence?: EvidenceItem[];
  mode?: RequirementsViewMode;
}

interface BucketConfig {
  key: 'confirmed' | 'unclear' | 'missing';
  title: string;
  subtitle: string;
  variant: 'confirmed' | 'unclear' | 'missing';
  badgeLabel: string;
  emptyText: string;
  items: Requirement[];
  containerBorder: string;
}

export function RequirementsSection({
  confirmedRequirements,
  unclearRequirements,
  missingDecisions,
  originalRequest,
  evidence = [],
  mode = 'all',
}: RequirementsSectionProps) {
  const allBuckets: BucketConfig[] = [
    {
      key: 'confirmed',
      title: 'Confirmed Requirements',
      subtitle: 'Explicitly stated and verified against the original client request.',
      variant: 'confirmed',
      badgeLabel: `${confirmedRequirements.length} Confirmed`,
      emptyText: 'No confirmed requirements were identified in the request.',
      items: confirmedRequirements,
      containerBorder: 'border-slate-200 border-l-4 border-l-emerald-500 bg-slate-50/70',
    },
    {
      key: 'unclear',
      title: 'Unclear Requirements',
      subtitle: 'Mentioned in the request, but ambiguous, incomplete, or unverified.',
      variant: 'unclear',
      badgeLabel: `${unclearRequirements.length} Unclear`,
      emptyText: 'No unclear requirements flagged.',
      items: unclearRequirements,
      containerBorder: 'border-slate-200 border-l-4 border-l-amber-500 bg-slate-50/70',
    },
    {
      key: 'missing',
      title: 'Missing Decisions',
      subtitle: 'Relevant project decisions absent from the client request.',
      variant: 'missing',
      badgeLabel: `${missingDecisions.length} Missing`,
      emptyText: 'No missing decisions flagged.',
      items: missingDecisions,
      containerBorder: 'border-slate-200 border-l-4 border-l-red-500 bg-slate-50/70',
    },
  ];

  const buckets =
    mode === 'confirmed'
      ? allBuckets.filter((b) => b.key === 'confirmed')
      : mode === 'gaps'
        ? allBuckets.filter((b) => b.key !== 'confirmed')
        : allBuckets;

  const gridClass =
    buckets.length === 1
      ? 'grid grid-cols-1 gap-6'
      : buckets.length === 2
        ? 'grid grid-cols-1 gap-6 lg:grid-cols-2'
        : 'grid grid-cols-1 gap-6 xl:grid-cols-3';

  return (
    <div className={gridClass}>
      {buckets.map((bucket) => (
        <Card
          key={bucket.title}
          title={bucket.title}
          subtitle={bucket.subtitle}
          headerAction={<Badge variant={bucket.variant} label={bucket.badgeLabel} />}
        >
          {bucket.items.length === 0 ? (
            <p className="rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-xs text-slate-600">
              {bucket.emptyText}
            </p>
          ) : (
            <ul className="space-y-3">
              {bucket.items.map((item) => (
                <li
                  key={item.id}
                  className={`rounded-xl border p-3.5 ${bucket.containerBorder}`}
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="text-[11px] font-semibold uppercase tracking-wider text-blue-700">
                      {item.category}
                    </span>
                    <span className="font-mono text-[11px] text-slate-500">
                      {item.id}
                    </span>
                  </div>

                  <p className="mt-1.5 text-sm font-medium text-slate-900">
                    {item.description}
                  </p>

                  <p className="mt-1 text-xs leading-relaxed text-slate-600">
                    {item.explanation}
                  </p>

                  {item.evidence ? (
                    <InlineSourceViewer
                      quote={item.evidence}
                      originalRequest={originalRequest}
                      evidenceItems={evidence}
                      relatedId={item.id}
                      itemLabel={item.description}
                    />
                  ) : (
                    <p className="mt-2 text-[11px] font-medium text-slate-500">
                      No direct source quote attached.
                    </p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </Card>
      ))}
    </div>
  );
}
