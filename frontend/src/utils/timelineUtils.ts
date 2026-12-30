import type { BriefAnalysisResponse, DevelopmentTimeline } from '../api/types';

export interface ConfirmedClientTimeline {
  durationDays: number;
  sourceLabel: string;
  fixedDeadline: boolean;
}

export const DEFAULT_DEVELOPMENT_TIMELINE: DevelopmentTimeline = {
  durationDays: 30,
  summary: '30 days target',
  fixedDeadline: false,
};

const MAX_TIMELINE_DAYS = 1825;

const DURATION_REGEX =
  /\b(\d{1,4})\s*(?:-|\s)\s*(?:(?:calendar|business|working)\s+)?(days?|weeks?|months?)\b/i;

const FIXED_DEADLINE_REGEX =
  /\b(?:fixed\s+deadline|hard\s+deadline|strict\s+deadline|firm\s+deadline|non-negotiable|no\s+later\s+than|must\s+(?:launch|deliver|ship)\s+by)\b/i;

const NEGATIVE_POLARITY_REGEX =
  /\b(?:no|not|without|never|exclude|excluded|outside)\b/i;

function isTimelineCategory(category: string | null | undefined): boolean {
  if (!category) {
    return false;
  }
  const norm = category.trim().toLowerCase();
  return norm === 'dates & deadlines' || norm === 'timeline';
}

function stripToBeConfirmedSuffix(rawTimeline: string): string {
  const trimmed = rawTimeline.trim();
  const lower = trimmed.toLowerCase();
  if (lower.startsWith('to be confirmed')) {
    return '';
  }
  const parenIdx = lower.indexOf('(to be confirmed');
  if (parenIdx >= 0) {
    return trimmed.slice(0, parenIdx).trim();
  }
  const colonIdx = lower.indexOf('to be confirmed:');
  if (colonIdx >= 0) {
    return trimmed.slice(0, colonIdx).trim();
  }
  return trimmed;
}

export function parseTimelineDurationDays(
  text: string | null | undefined,
): number | null {
  if (!text || !text.trim()) {
    return null;
  }
  const match = DURATION_REGEX.exec(text);
  if (!match) {
    return null;
  }
  const rawValue = Number.parseInt(match[1], 10);
  if (!Number.isFinite(rawValue) || rawValue <= 0) {
    return null;
  }
  const unit = match[2].toLowerCase();
  let days: number;
  if (unit.startsWith('week')) {
    days = rawValue * 7;
  } else if (unit.startsWith('month')) {
    days = rawValue * 30;
  } else {
    days = rawValue;
  }
  return Math.max(1, Math.min(MAX_TIMELINE_DAYS, days));
}

export function extractConfirmedClientTimeline(
  analysis: BriefAnalysisResponse | null | undefined,
): ConfirmedClientTimeline | null {
  if (!analysis) {
    return null;
  }

  for (const req of analysis.confirmedRequirements ?? []) {
    if (!req || !isTimelineCategory(req.category)) {
      continue;
    }
    if (NEGATIVE_POLARITY_REGEX.test(req.description ?? '')) {
      continue;
    }
    const days =
      parseTimelineDurationDays(req.description) ??
      parseTimelineDurationDays(req.evidence);
    if (days !== null) {
      return {
        durationDays: days,
        sourceLabel: req.description?.trim() || `${days} days`,
        fixedDeadline:
          FIXED_DEADLINE_REGEX.test(req.description ?? '') ||
          FIXED_DEADLINE_REGEX.test(req.evidence ?? ''),
      };
    }
  }

  const rawDraftTimeline = analysis.draftBrief?.timeline;
  if (rawDraftTimeline && rawDraftTimeline.trim()) {
    const confirmedPrefix = stripToBeConfirmedSuffix(rawDraftTimeline);
    const days = parseTimelineDurationDays(confirmedPrefix);
    if (days !== null) {
      return {
        durationDays: days,
        sourceLabel: confirmedPrefix,
        fixedDeadline: FIXED_DEADLINE_REGEX.test(confirmedPrefix),
      };
    }
  }

  return null;
}

export function buildConfirmedTimelineSummary(days: number): string {
  return `${days} ${days === 1 ? 'day' : 'days'} (confirmed client duration)`;
}

export function buildCustomTimelineSummary(days: number): string {
  return `${days} ${days === 1 ? 'day' : 'days'} (custom user selection)`;
}

export function buildSyncedDevelopmentTimeline(
  analysis: BriefAnalysisResponse | null | undefined,
): DevelopmentTimeline {
  const confirmed = extractConfirmedClientTimeline(analysis);
  if (!confirmed) {
    return { ...DEFAULT_DEVELOPMENT_TIMELINE };
  }
  return {
    durationDays: confirmed.durationDays,
    summary: buildConfirmedTimelineSummary(confirmed.durationDays),
    fixedDeadline: confirmed.fixedDeadline,
  };
}
