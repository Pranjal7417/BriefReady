import { act, renderHook } from '@testing-library/react';
import * as briefsApi from '../../api/briefs';
import type { BriefAnalysisResponse } from '../../api/types';
import { useQuestionnaire } from '../useQuestionnaire';

vi.mock('../../api/briefs', () => ({
  analyzeBrief: vi.fn(),
  generateQuestionnaire: vi.fn(),
  validateQuestionnaireAnswers: vi.fn(),
  refineBrief: vi.fn(),
  generateTechGuidance: vi.fn(),
  validateTechStack: vi.fn(),
  generateBlueprint: vi.fn(),
  generateCustomizedPrompts: vi.fn(),
}));

describe('useQuestionnaire projectType forwarding', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('infers and forwards projectType from analysis so domain discovery triggers automatically', async () => {
    vi.mocked(briefsApi.generateQuestionnaire).mockResolvedValue({
      originalRequest: 'Build a modern e-commerce website in 15 days.',
      questionnaire: {
        id: 'QNR-1',
        title: 'Project Clarification Questionnaire',
        questions: [],
      },
      preservedEvidence: [],
    });

    const analysis: BriefAnalysisResponse = {
      originalRequest: 'Build a modern e-commerce website in 15 days.',
      confirmedRequirements: [
        {
          id: 'REQ-1',
          category: 'Project Type',
          description: 'E-commerce website',
          classification: 'CONFIRMED',
          evidence: 'e-commerce website',
          explanation: 'Confirmed.',
        },
      ],
      unclearRequirements: [],
      missingDecisions: [],
      evidence: [],
      deliverables: [],
      clarificationQuestions: [],
      draftBrief: {
        title: 'Mock Project Brief (Development Sample)',
        overview: 'Overview',
        inScope: ['E-commerce website'],
        outOfScope: [],
        timeline: '15 days',
        constraints: [],
        acceptanceCriteria: [],
      },
      contradictions: [],
      readinessAssessment: {
        scope: 'READY',
        deliverables: 'READY',
        timeline: 'NEEDS_CLARIFICATION',
        responsibilities: 'MISSING',
        constraints: 'MISSING',
        acceptanceCriteria: 'MISSING',
      },
    };

    const { result } = renderHook(() => useQuestionnaire());

    await act(async () => {
      await result.current.generate(analysis);
    });

    expect(briefsApi.generateQuestionnaire).toHaveBeenCalledTimes(1);
    expect(vi.mocked(briefsApi.generateQuestionnaire).mock.calls[0][0].projectType).toBe(
      'E-commerce website',
    );
  });
});
