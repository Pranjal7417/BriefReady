import { useEffect, useState, type ReactNode } from 'react';
import type { EvidenceItem } from '../../api/types';
import { Badge, Button } from '../ui';

interface CollapsibleOriginalRequestProps {
  originalRequest: string;
  evidence: EvidenceItem[];
}

function renderHighlightedOriginalRequest(
  originalRequest: string,
  evidence: EvidenceItem[],
): ReactNode {
  const verifiedSpans = evidence
    .filter(
      (item): item is EvidenceItem & { startOffset: number; endOffset: number } =>
        item.verified &&
        typeof item.startOffset === 'number' &&
        typeof item.endOffset === 'number' &&
        item.startOffset >= 0 &&
        item.endOffset > item.startOffset &&
        item.endOffset <= originalRequest.length,
    )
    .sort((a, b) => a.startOffset - b.startOffset);

  if (verifiedSpans.length === 0) {
    return originalRequest;
  }

  const segments: ReactNode[] = [];
  let cursor = 0;

  for (const span of verifiedSpans) {
    if (span.startOffset < cursor) {
      continue;
    }
    if (span.startOffset > cursor) {
      segments.push(
        <span key={`plain-${cursor}`}>
          {originalRequest.slice(cursor, span.startOffset)}
        </span>,
      );
    }
    segments.push(
      <mark
        key={`ev-${span.id}-${span.startOffset}`}
        title={`Verified evidence ${span.id}`}
        className="rounded bg-blue-50 px-1 py-0.5 text-slate-900 ring-1 ring-blue-200"
      >
        {originalRequest.slice(span.startOffset, span.endOffset)}
      </mark>,
    );
    cursor = span.endOffset;
  }

  if (cursor < originalRequest.length) {
    segments.push(
      <span key={`plain-end-${cursor}`}>{originalRequest.slice(cursor)}</span>,
    );
  }

  return segments;
}

export function CollapsibleOriginalRequest({
  originalRequest,
  evidence,
}: CollapsibleOriginalRequestProps) {
  const [isExpanded, setIsExpanded] = useState(false);

  useEffect(() => {
    setIsExpanded(false);
  }, [originalRequest]);

  const verifiedCount = evidence.filter((item) => item.verified).length;

  return (
    <section
      aria-label="Original Client Request"
      className="rounded-xl border border-slate-200 bg-white px-4 py-3 text-slate-900 sm:px-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="text-sm font-semibold text-slate-900">
              Original Client Request
            </h3>
            <Badge
              variant="info"
              label={`${originalRequest.length} Characters`}
            />
            {evidence.length > 0 && (
              <Badge
                variant={verifiedCount === evidence.length ? 'confirmed' : 'info'}
                label={`${verifiedCount} / ${evidence.length} Verified`}
              />
            )}
          </div>
          <p className="mt-0.5 text-xs text-slate-600">
            Collapsed by default. Expand anytime to read your full pasted text with verified spans highlighted.
          </p>
        </div>

        <Button
          variant="outline"
          size="sm"
          aria-expanded={isExpanded}
          aria-controls="collapsible-original-request-body"
          onClick={() => setIsExpanded((prev) => !prev)}
        >
          {isExpanded ? 'Hide Original Request' : 'Show Original Request'}
        </Button>
      </div>

      {isExpanded && (
        <div
          id="collapsible-original-request-body"
          className="mt-3 border-t border-slate-200 pt-3"
        >
          <div
            aria-label="Original client request text"
            className="max-h-[340px] overflow-y-auto whitespace-pre-wrap rounded-lg border border-slate-200 bg-slate-50 p-3.5 text-sm leading-relaxed text-slate-900"
          >
            {renderHighlightedOriginalRequest(originalRequest, evidence)}
          </div>
        </div>
      )}
    </section>
  );
}
