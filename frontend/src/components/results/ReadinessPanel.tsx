import type { ReadinessAssessment, ReadinessStatus } from '../../api/types';
import { Badge, Card } from '../ui';

interface ReadinessPanelProps {
  readiness: ReadinessAssessment;
}

type ReadinessDimensionKey =
  | 'scope'
  | 'deliverables'
  | 'timeline'
  | 'responsibilities'
  | 'constraints'
  | 'acceptanceCriteria';

const READINESS_DIMENSIONS: Array<{
  key: ReadinessDimensionKey;
  label: string;
}> = [
  { key: 'scope', label: 'Scope' },
  { key: 'deliverables', label: 'Deliverables' },
  { key: 'timeline', label: 'Timeline' },
  { key: 'responsibilities', label: 'Responsibilities' },
  { key: 'constraints', label: 'Constraints' },
  { key: 'acceptanceCriteria', label: 'Acceptance Criteria' },
];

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

function getStatusAccentClass(status: ReadinessStatus): string {
  switch (status) {
    case 'READY':
      return 'border-l-emerald-500';
    case 'NEEDS_CLARIFICATION':
      return 'border-l-amber-500';
    case 'MISSING':
      return 'border-l-red-500';
  }
}

function getSegmentBarClass(status: ReadinessStatus): string {
  switch (status) {
    case 'READY':
      return 'bg-emerald-500';
    case 'NEEDS_CLARIFICATION':
      return 'bg-amber-500';
    case 'MISSING':
      return 'bg-red-500';
  }
}

function getDimensionReason(
  label: string,
  status: ReadinessStatus,
  providedReason?: string,
): string {
  const trimmed = providedReason?.trim();
  if (trimmed) {
    return trimmed;
  }
  switch (status) {
    case 'READY':
      return `${label} is ready with confirmed details.`;
    case 'NEEDS_CLARIFICATION':
      return `${label} needs clarification before execution.`;
    case 'MISSING':
      return `${label} is missing from the client request.`;
  }
}

export function calculateReadinessMetrics(readiness: ReadinessAssessment): {
  readyCount: number;
  clarifyCount: number;
  missingCount: number;
  totalCount: number;
  scorePercent: number;
} {
  const readyCount = READINESS_DIMENSIONS.filter(
    (dim) => readiness[dim.key] === 'READY',
  ).length;
  const clarifyCount = READINESS_DIMENSIONS.filter(
    (dim) => readiness[dim.key] === 'NEEDS_CLARIFICATION',
  ).length;
  const missingCount = READINESS_DIMENSIONS.filter(
    (dim) => readiness[dim.key] === 'MISSING',
  ).length;
  const totalCount = READINESS_DIMENSIONS.length;
  const scorePercent = Math.round(
    ((readyCount * 1 + clarifyCount * 0.5) / totalCount) * 100,
  );

  return {
    readyCount,
    clarifyCount,
    missingCount,
    totalCount,
    scorePercent,
  };
}

export function ReadinessPanel({ readiness }: ReadinessPanelProps) {
  const { readyCount, clarifyCount, missingCount, scorePercent } =
    calculateReadinessMetrics(readiness);

  return (
    <Card
      title="Readiness Assessment"
      subtitle="Kickoff readiness scored across six core project dimensions."
      headerAction={
        <div className="flex flex-wrap items-center gap-2">
          <Badge
            variant={scorePercent >= 80 ? 'confirmed' : scorePercent >= 40 ? 'unclear' : 'missing'}
            label={`${scorePercent}% Readiness`}
          />
          <Badge
            variant={readyCount === READINESS_DIMENSIONS.length ? 'confirmed' : 'info'}
            label={`${readyCount} / ${READINESS_DIMENSIONS.length} Ready`}
          />
        </div>
      }
    >
      <div className="mb-4 rounded-lg border border-slate-200 bg-slate-50 p-3">
        <div className="mb-2 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
          <span className="font-medium text-slate-900">Dimension Breakdown</span>
          <div className="flex flex-wrap items-center gap-3">
            <span className="inline-flex items-center gap-1.5">
              <span aria-hidden="true" className="h-2 w-2 rounded-full bg-emerald-500" />
              {readyCount} Ready
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span aria-hidden="true" className="h-2 w-2 rounded-full bg-amber-500" />
              {clarifyCount} Needs Clarification
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span aria-hidden="true" className="h-2 w-2 rounded-full bg-red-500" />
              {missingCount} Missing
            </span>
          </div>
        </div>

        <div
          role="img"
          aria-label={`Readiness breakdown: ${readyCount} ready, ${clarifyCount} needs clarification, ${missingCount} missing`}
          className="grid grid-cols-6 gap-1.5"
        >
          {READINESS_DIMENSIONS.map((dimension) => {
            const status = readiness[dimension.key];
            return (
              <div
                key={`bar-${dimension.key}`}
                title={`${dimension.label}: ${status}`}
                className={`h-2 rounded-full ${getSegmentBarClass(status)}`}
              />
            );
          })}
        </div>
      </div>

      <dl className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
        {READINESS_DIMENSIONS.map((dimension) => {
          const status = readiness[dimension.key];
          const reason = getDimensionReason(
            dimension.label,
            status,
            readiness.reasons?.[dimension.key],
          );

          return (
            <div
              key={dimension.key}
              className={`flex flex-col justify-between gap-1.5 rounded-lg border border-slate-200 border-l-4 ${getStatusAccentClass(status)} bg-white px-3.5 py-2.5`}
            >
              <div className="flex items-center justify-between gap-2">
                <dt className="text-xs font-semibold text-slate-900">
                  {dimension.label}
                </dt>
                <dd>{renderReadinessBadge(status)}</dd>
              </div>
              <p className="text-xs leading-relaxed text-slate-600">{reason}</p>
            </div>
          );
        })}
      </dl>
    </Card>
  );
}
