import { AxiosError, AxiosHeaders } from 'axios';
import {
  analyzeBrief,
  generateBlueprint,
  generateCustomizedPrompts,
  generateQuestionnaire,
  generateTechGuidance,
  validateQuestionnaireAnswers,
  validateTechStack,
} from '../briefs';
import { apiClient, extractApiErrorMessage } from '../client';
import type {
  BriefAnalysisResponse,
  CustomizedPromptResponse,
  DeveloperPreferences,
  DevelopmentBlueprintResponse,
  QuestionnaireGenerationResponse,
  QuestionnaireValidationResponse,
  TechGuidanceResponse,
  TechStackValidationResponse,
} from '../types';

describe('briefs API client', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('posts originalRequest to /api/v1/briefs/analyze with extended timeout', async () => {
    const mockResponse: BriefAnalysisResponse = {
      originalRequest: 'Build a client portal with role-based login.',
      confirmedRequirements: [],
      unclearRequirements: [],
      missingDecisions: [],
      evidence: [],
      deliverables: [],
      clarificationQuestions: [],
      draftBrief: {
        title: 'Client Portal',
        overview: 'Summary',
        inScope: [],
        outOfScope: [],
        timeline: 'To be confirmed',
        constraints: ['To be confirmed'],
        acceptanceCriteria: ['To be confirmed'],
      },
      contradictions: [],
      readinessAssessment: {
        scope: 'READY',
        deliverables: 'MISSING',
        timeline: 'MISSING',
        responsibilities: 'MISSING',
        constraints: 'MISSING',
        acceptanceCriteria: 'MISSING',
      },
    };

    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce({ data: mockResponse });

    const controller = new AbortController();
    const result = await analyzeBrief(
      'Build a client portal with role-based login.',
      controller.signal,
    );

    expect(postSpy).toHaveBeenCalledWith(
      '/api/v1/briefs/analyze',
      { originalRequest: 'Build a client portal with role-based login.' },
      { signal: controller.signal, timeout: 45_000 },
    );
    expect(result).toEqual(mockResponse);
  });

  it('extracts field validation errors from backend ApiErrorResponse', () => {
    const headers = new AxiosHeaders();
    const error = new AxiosError(
      'Request failed with status code 400',
      'ERR_BAD_REQUEST',
      undefined,
      undefined,
      {
        status: 400,
        statusText: 'Bad Request',
        headers,
        config: { headers },
        data: {
          status: 400,
          error: 'Bad Request',
          message: 'Request validation failed',
          validationErrors: {
            originalRequest: 'originalRequest must be between 10 and 20000 characters',
          },
        },
      },
    );

    expect(extractApiErrorMessage(error)).toBe(
      'originalRequest must be between 10 and 20000 characters',
    );
  });

  it('posts questionnaire generation and answer validation payloads', async () => {
    const mockGenResponse: QuestionnaireGenerationResponse = {
      originalRequest: 'Build an e-commerce store.',
      questionnaire: {
        id: 'QNR-1',
        title: 'Clarification Questionnaire',
        questions: [],
      },
      preservedEvidence: [],
    };
    const mockValResponse: QuestionnaireValidationResponse = {
      valid: true,
      errors: [],
      originalClientConfirmed: [],
      userProvidedDecisions: [],
      clientApprovedDecisions: [],
      aiRecommendations: [],
      unresolvedDecisions: [],
    };

    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce({ data: mockGenResponse })
      .mockResolvedValueOnce({ data: mockValResponse });

    const gen = await generateQuestionnaire({
      originalRequest: 'Build an e-commerce store.',
      confirmedRequirements: [],
      unclearRequirements: [],
      missingDecisions: [],
      evidence: [],
      contradictions: [],
    });
    expect(gen).toEqual(mockGenResponse);

    const val = await validateQuestionnaireAnswers({
      questionnaire: mockGenResponse.questionnaire,
      submission: { questionnaireId: 'QNR-1', answers: [] },
      originalConfirmedRequirements: [],
    });
    expect(val).toEqual(mockValResponse);
    expect(postSpy).toHaveBeenNthCalledWith(
      1,
      '/api/v1/briefs/questionnaire',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
    expect(postSpy).toHaveBeenNthCalledWith(
      2,
      '/api/v1/briefs/questionnaire/validate',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
  });

  it('posts tech guidance and stack validation payloads', async () => {
    const prefs: DeveloperPreferences = {
      experienceLevel: 'BEGINNER',
      preferredLanguages: ['TypeScript'],
      budgetTier: 'LOW',
      projectComplexity: 'SIMPLE',
      developmentTimeline: {
        durationDays: 30,
        summary: '30 days',
        fixedDeadline: false,
      },
      preferredAiTool: 'ANTIGRAVITY',
    };
    const mockAnalysis: BriefAnalysisResponse = {
      originalRequest: 'Build a simple portfolio website.',
      confirmedRequirements: [],
      unclearRequirements: [],
      missingDecisions: [],
      evidence: [],
      deliverables: [],
      clarificationQuestions: [],
      draftBrief: {
        title: 'Portfolio',
        overview: 'Portfolio website',
        inScope: [],
        outOfScope: [],
        timeline: null,
        constraints: [],
        acceptanceCriteria: [],
      },
      contradictions: [],
      readinessAssessment: {
        scope: 'READY',
        deliverables: 'READY',
        timeline: 'MISSING',
        responsibilities: 'MISSING',
        constraints: 'MISSING',
        acceptanceCriteria: 'MISSING',
      },
    };
    const mockGuidance = {
      advisoryDisclaimer: 'Advisory only.',
    } as TechGuidanceResponse;
    const mockValidation = {
      compatible: true,
    } as TechStackValidationResponse;

    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce({ data: mockGuidance })
      .mockResolvedValueOnce({ data: mockValidation });

    const guidance = await generateTechGuidance({
      briefAnalysis: mockAnalysis,
      developerPreferences: prefs,
    });
    expect(guidance).toEqual(mockGuidance);

    const validation = await validateTechStack({
      briefAnalysis: mockAnalysis,
      developerPreferences: prefs,
      aiGuidance: mockGuidance,
      selections: [
        {
          category: 'FRONTEND',
          selectionSource: 'RECOMMENDED',
          technologyName: 'React',
          userApproved: true,
        },
      ],
    });
    expect(validation).toEqual(mockValidation);
    expect(postSpy).toHaveBeenNthCalledWith(
      1,
      '/api/v1/briefs/guidance',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
    expect(postSpy).toHaveBeenNthCalledWith(
      2,
      '/api/v1/briefs/guidance/validate-stack',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
  });

  it('posts blueprint and customized prompt generation payloads', async () => {
    const prefs: DeveloperPreferences = {
      experienceLevel: 'BEGINNER',
      preferredLanguages: ['TypeScript'],
      budgetTier: 'LOW',
      projectComplexity: 'SIMPLE',
      developmentTimeline: {
        durationDays: 30,
        summary: '30 days',
        fixedDeadline: false,
      },
      preferredAiTool: 'CURSOR',
    };
    const mockAnalysis = {
      originalRequest: 'Build a simple portfolio website.',
    } as BriefAnalysisResponse;
    const mockBlueprint = {
      projectTitle: 'Portfolio',
    } as DevelopmentBlueprintResponse;
    const mockPrompt = {
      deliveryMode: 'MASTER',
    } as CustomizedPromptResponse;

    const postSpy = vi
      .spyOn(apiClient, 'post')
      .mockResolvedValueOnce({ data: mockBlueprint })
      .mockResolvedValueOnce({ data: mockPrompt });

    const bp = await generateBlueprint({
      briefAnalysis: mockAnalysis,
      developerPreferences: prefs,
      selectedTechnologies: [
        {
          category: 'FRONTEND',
          selectionSource: 'RECOMMENDED',
          technologyName: 'React',
          userApproved: true,
        },
      ],
    });
    expect(bp).toEqual(mockBlueprint);

    const promptRes = await generateCustomizedPrompts({
      briefAnalysis: mockAnalysis,
      developerPreferences: prefs,
      blueprint: mockBlueprint,
      deliveryMode: 'MASTER',
      targetMode: 'MASTER',
    });
    expect(promptRes).toEqual(mockPrompt);
    expect(postSpy).toHaveBeenNthCalledWith(
      1,
      '/api/v1/briefs/blueprint',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
    expect(postSpy).toHaveBeenNthCalledWith(
      2,
      '/api/v1/briefs/prompts/customized',
      expect.any(Object),
      { signal: undefined, timeout: 45_000 },
    );
  });
});
