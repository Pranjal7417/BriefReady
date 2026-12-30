import { useId, useState } from 'react';
import type { EvidenceItem } from '../../api/types';
import { Badge } from '../ui';

interface InlineSourceViewerProps {
  quote: string | null | undefined;
  originalRequest?: string;
  evidenceItems?: EvidenceItem[];
  relatedId?: string;
  itemLabel?: string;
}

interface ResolvedSourceInfo {
  quote: string;
  evidenceItem?: EvidenceItem;
  startOffset: number | null;
  endOffset: number | null;
  excerptBefore: string;
  excerptMatch: string;
  excerptAfter: string;
  hasExcerpt: boolean;
}

function resolveSourceInfo(
  quote: string,
  originalRequest?: string,
  evidenceItems: EvidenceItem[] = [],
  relatedId?: string,
): ResolvedSourceInfo {
  const trimmedQuote = quote.trim();
  const normalizedQuote = trimmedQuote.toLowerCase();

  const matchedByRelationAndQuote = relatedId
    ? evidenceItems.find(
        (item) =>
          item.relatedRequirementIds.includes(relatedId) &&
          item.quote.trim().toLowerCase() === normalizedQuote,
      )
    : undefined;

  const matchedEvidence =
    matchedByRelationAndQuote ??
    evidenceItems.find(
      (item) => item.quote.trim().toLowerCase() === normalizedQuote,
    ) ??
    (relatedId
      ? evidenceItems.find((item) =>
          item.relatedRequirementIds.includes(relatedId),
        )
      : undefined);

  let startOffset: number | null =
    typeof matchedEvidence?.startOffset === 'number'
      ? matchedEvidence.startOffset
      : null;
  let endOffset: number | null =
    typeof matchedEvidence?.endOffset === 'number'
      ? matchedEvidence.endOffset
      : null;

  if (
    (startOffset === null || endOffset === null) &&
    originalRequest &&
    trimmedQuote.length > 0
  ) {
    const foundIndex = originalRequest
      .toLowerCase()
      .indexOf(normalizedQuote);
    if (foundIndex >= 0) {
      startOffset = foundIndex;
      endOffset = foundIndex + trimmedQuote.length;
    }
  }

  let excerptBefore = '';
  let excerptMatch = '';
  let excerptAfter = '';
  let hasExcerpt = false;

  if (
    originalRequest &&
    startOffset !== null &&
    endOffset !== null &&
    startOffset >= 0 &&
    endOffset > startOffset &&
    endOffset <= originalRequest.length
  ) {
    const contextRadius = 45;
    const windowStart = Math.max(0, startOffset - contextRadius);
    const windowEnd = Math.min(originalRequest.length, endOffset + contextRadius);
    excerptBefore =
      (windowStart > 0 ? '…' : '') +
      originalRequest.slice(windowStart, startOffset);
    excerptMatch = originalRequest.slice(startOffset, endOffset);
    excerptAfter =
      originalRequest.slice(endOffset, windowEnd) +
      (windowEnd < originalRequest.length ? '…' : '');
    hasExcerpt =
      excerptBefore.length > 0 || excerptAfter.length > 0;
  }

  return {
    quote: trimmedQuote,
    evidenceItem: matchedEvidence,
    startOffset,
    endOffset,
    excerptBefore,
    excerptMatch,
    excerptAfter,
    hasExcerpt,
  };
}

export function InlineSourceViewer({
  quote,
  originalRequest,
  evidenceItems,
  relatedId,
  itemLabel,
}: InlineSourceViewerProps) {
  const [isOpen, setIsOpen] = useState(false);
  const panelId = useId();

  if (!quote || quote.trim().length === 0) {
    return null;
  }

  const info = resolveSourceInfo(
    quote,
    originalRequest,
    evidenceItems,
    relatedId,
  );

  const actionLabel = isOpen ? 'Hide Source' : 'View Source';
  const ariaLabel = itemLabel
    ? `${actionLabel} for ${itemLabel}`
    : actionLabel;

  return (
    <div className="mt-2">
      <button
        type="button"
        aria-expanded={isOpen}
        aria-controls={panelId}
        aria-label={ariaLabel}
        onClick={() => setIsOpen((prev) => !prev)}
        className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-blue-700 transition-colors hover:border-blue-200 hover:bg-blue-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
      >
        <span aria-hidden="true" className="text-[11px]">
          {isOpen ? '▾' : '▸'}
        </span>
        <span>{actionLabel}</span>
      </button>

      {isOpen && (
        <div
          id={panelId}
          className="mt-2 rounded-lg border border-slate-200 bg-white p-3 text-xs text-slate-800"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="font-semibold text-slate-900">Source Quote</span>
              {info.evidenceItem && (
                <>
                  <span className="font-mono text-[11px] font-semibold text-slate-600">
                    {info.evidenceItem.id}
                  </span>
                  {info.evidenceItem.verified ? (
                    <Badge variant="confirmed" label="Verified" />
                  ) : (
                    <Badge variant="missing" label="Unverified" />
                  )}
                </>
              )}
              {!info.evidenceItem && info.startOffset !== null && (
                <Badge variant="confirmed" label="Matched in Request" />
              )}
            </div>

            {info.startOffset !== null && info.endOffset !== null && (
              <span className="font-mono text-[11px] text-slate-500">
                chars {info.startOffset}–{info.endOffset}
              </span>
            )}
          </div>

          <blockquote className="mt-2 rounded-md border border-slate-200 bg-slate-50 px-3 py-2 italic text-slate-800">
            “{info.quote}”
          </blockquote>

          {info.hasExcerpt && (
            <p className="mt-2 text-[11px] leading-relaxed text-slate-600">
              <span className="font-semibold text-slate-700">
                Context in original request:{' '}
              </span>
              <span>{info.excerptBefore}</span>
              <mark className="rounded bg-blue-50 px-1 py-0.5 text-slate-900 ring-1 ring-blue-200">
                {info.excerptMatch}
              </mark>
              <span>{info.excerptAfter}</span>
            </p>
          )}
        </div>
      )}
    </div>
  );
}
