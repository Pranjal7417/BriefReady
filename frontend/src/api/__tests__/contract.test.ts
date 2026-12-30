import type {
  AnalyzeRequest,
  BriefAnalysisResponse,
  DeveloperPreferences,
  Questionnaire,
  QuestionnaireSubmission,
} from '../types';

describe('BriefReady API contract types', () => {
  it('supports strongly typed AnalyzeRequest and BriefAnalysisResponse shapes', () => {
    const request: AnalyzeRequest = {
      originalRequest:
        'Build a client portal MVP in 4 weeks with role-based login.',
    };

    const response: BriefAnalysisResponse = {
      originalRequest: request.originalRequest,
      confirmedRequirements: [
        {
          id: 'REQ-1',
          category: 'Authentication',
          description: 'Role-based login',
          classification: 'CONFIRMED',
          evidence: 'role-based login',
          explanation: 'Explicitly requested.',
        },
      ],
      unclearRequirements: [],
      missingDecisions: [
        {
          id: 'REQ-2',
          category: 'Acceptance Criteria',
          description: 'Sign-off criteria not provided',
          classification: 'MISSING',
          evidence: null,
          explanation: 'No acceptance criteria mentioned.',
        },
      ],
      evidence: [
        {
          id: 'EV-1',
          quote: 'role-based login',
          verified: true,
          startOffset: 43,
          endOffset: 59,
          relatedRequirementIds: ['REQ-1'],
        },
      ],
      deliverables: [
        {
          id: 'DEL-1',
          description: 'Role-based login module',
          source: 'role-based login',
          confirmed: true,
          userAdded: false,
        },
      ],
      clarificationQuestions: [
        {
          id: 'Q-1',
          question: 'Which user roles are required?',
          priority: 'HIGH',
          reason: 'Specific roles were not enumerated.',
        },
      ],
      draftBrief: {
        title: 'Client Portal MVP',
        overview: '4-week portal build with role-based access.',
        inScope: ['Role-based login'],
        outOfScope: [],
        timeline: '4 weeks',
        constraints: [],
        acceptanceCriteria: [],
      },
      contradictions: [],
      readinessAssessment: {
        scope: 'READY',
        deliverables: 'READY',
        timeline: 'READY',
        responsibilities: 'MISSING',
        constraints: 'NEEDS_CLARIFICATION',
        acceptanceCriteria: 'MISSING',
        reasons: {
          scope: 'Scope is ready based on 1 confirmed feature.',
          deliverables: 'Deliverables are ready with 1 confirmed deliverable.',
          timeline: 'Timeline is ready based on explicit deadline.',
          responsibilities: 'Responsibilities are missing from the client request.',
          constraints: 'Constraints need clarification.',
          acceptanceCriteria: 'Acceptance criteria are missing from the request.',
        },
      },
    };

    expect(response.confirmedRequirements[0].classification).toBe('CONFIRMED');
    expect(response.clarificationQuestions[0].priority).toBe('HIGH');
    expect(response.readinessAssessment.acceptanceCriteria).toBe('MISSING');
    expect(response.readinessAssessment.reasons?.scope).toContain('confirmed feature');
  });

  it('supports strongly typed Phase 11.2 Questionnaire and QuestionnaireSubmission shapes', () => {
    const questionnaire: Questionnaire = {
      id: 'QNR-1',
      title: 'Clarification Questionnaire',
      questions: [
        {
          id: 'Q-1',
          question: 'Which billing cadence applies?',
          reason: 'Resolves billing scope.',
          priority: 'HIGH',
          dimension: 'scope',
          inputType: 'SINGLE_CHOICE',
          options: [{ id: 'OPT-M', label: 'Monthly', description: null }],
          relatedRequirementIds: ['REQ-1'],
          allowCustomAnswer: true,
          allowNotSure: true,
          allowSkip: false,
          placeholder: 'Or describe cadence',
          unit: null,
        },
        {
          id: 'Q-2',
          question: 'Expected active users?',
          reason: 'Informs scaling constraints.',
          priority: 'LOW',
          dimension: 'constraints',
          inputType: 'NUMBER',
          options: [],
          relatedRequirementIds: ['REQ-2'],
          allowCustomAnswer: false,
          allowNotSure: true,
          allowSkip: true,
          placeholder: 'Approximate count',
          unit: 'users',
        },
      ],
    };

    const submission: QuestionnaireSubmission = {
      questionnaireId: questionnaire.id,
      answers: [
        {
          questionId: 'Q-1',
          inputType: 'SINGLE_CHOICE',
          status: 'ANSWERED',
          selectedOptionIds: ['OPT-M'],
          textValue: null,
          numberValue: null,
          dateValue: null,
          customAnswer: null,
          note: null,
        },
        {
          questionId: 'Q-2',
          inputType: 'NUMBER',
          status: 'NOT_SURE',
          selectedOptionIds: [],
          textValue: null,
          numberValue: null,
          dateValue: null,
          customAnswer: null,
          note: 'Pending stakeholder reply',
        },
      ],
    };

    expect(questionnaire.questions).toHaveLength(2);
    expect(submission.answers[1].status).toBe('NOT_SURE');
  });

  it('supports strongly typed Phase 12.1 DeveloperPreferences shapes', () => {
    const prefs: DeveloperPreferences = {
      experienceLevel: 'INTERMEDIATE',
      preferredLanguages: ['Java', 'TypeScript'],
      budgetTier: 'MODERATE',
      maxBudgetUsd: 250,
      projectComplexity: 'MODERATE',
      developmentTimeline: {
        durationDays: 15,
        summary: '15-day MVP sprint',
        fixedDeadline: true,
      },
      preferredAiTool: 'CURSOR',
      customAiToolName: null,
      additionalNotes: 'Stateless architecture.',
    };

    expect(prefs.experienceLevel).toBe('INTERMEDIATE');
    expect(prefs.preferredLanguages).toContain('TypeScript');
    expect(prefs.preferredAiTool).toBe('CURSOR');
  });
});
