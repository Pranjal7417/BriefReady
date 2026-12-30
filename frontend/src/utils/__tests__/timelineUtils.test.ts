import { describe, expect, it } from 'vitest';
import type { BriefAnalysisResponse } from '../../api/types';
import {
  buildSyncedDevelopmentTimeline,
  extractConfirmedClientTimeline,
  parseTimelineDurationDays,
} from '../timelineUtils';

const BASE_BRIEF: BriefAnalysisResponse = {
  originalRequest: 'Build a modern e-commerce website in 15 days.',
  confirmedRequirements: [],
  unclearRequirements: [],
  missingDecisions: [],
  evidence: [],
  deliverables: [],
  clarificationQuestions: [],
  draftBrief: {
    title: 'E-Commerce Storefront',
    overview: 'Storefront overview.',
    inScope: ['E-commerce website'],
    outOfScope: [],
    timeline: 'To be confirmed',
    constraints: [],
    acceptanceCriteria: [],
  },
  contradictions: [],
  readinessAssessment: {
    scope: 'READY',
    deliverables: 'READY',
    timeline: 'NEEDS_CLARIFICATION',
    responsibilities: 'READY',
    constraints: 'READY',
    acceptanceCriteria: 'READY',
  },
};

describe('timelineUtils', () => {
  it('extracts confirmed 15-day client duration and never overrides with 30-day default', () => {
    const analysis: BriefAnalysisResponse = {
      ...BASE_BRIEF,
      confirmedRequirements: [
        {
          id: 'REQ-2',
          category: 'Dates & Deadlines',
          description: '15-day duration',
          classification: 'CONFIRMED',
          evidence: '15 days',
          explanation: 'Explicit duration.',
        },
      ],
      draftBrief: {
        ...BASE_BRIEF.draftBrief,
        timeline: '15-day duration (To be confirmed: Start date and deadline details)',
      },
    };

    const extracted = extractConfirmedClientTimeline(analysis);
    expect(extracted?.durationDays).toBe(15);

    const synced = buildSyncedDevelopmentTimeline(analysis);
    expect(synced.durationDays).toBe(15);
    expect(synced.summary).toContain('15 days');
    expect(synced.summary).not.toContain('30');
  });

  it('ignores unconfirmed To be confirmed proposals when parsing confirmed duration', () => {
    const analysis: BriefAnalysisResponse = {
      ...BASE_BRIEF,
      draftBrief: {
        ...BASE_BRIEF.draftBrief,
        timeline: 'To be confirmed: Proposed 20 days',
      },
    };

    expect(extractConfirmedClientTimeline(analysis)).toBeNull();
    expect(buildSyncedDevelopmentTimeline(analysis).durationDays).toBe(30);
    expect(parseTimelineDurationDays('2 weeks')).toBe(14);
  });
});
