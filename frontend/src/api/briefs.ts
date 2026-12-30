import { apiClient } from './client';
import type {
  AnalyzeRequest,
  BriefAnalysisResponse,
  CodingPromptRequest,
  CodingPromptResponse,
  CustomizedPromptRequest,
  CustomizedPromptResponse,
  DevelopmentBlueprintRequest,
  DevelopmentBlueprintResponse,
  PaymentGuidance,
  PhasedPromptRequest,
  PhasedPromptResponse,
  QuestionnaireGenerationRequest,
  QuestionnaireGenerationResponse,
  QuestionnaireValidationRequest,
  QuestionnaireValidationResponse,
  RefineBriefRequest,
  RefineBriefResponse,
  TechExplanationRequest,
  TechExplanationResponse,
  TechGuidanceRequest,
  TechGuidanceResponse,
  TechStackSelectionRequest,
  TechStackValidationResponse,
} from './types';

const ANALYZE_TIMEOUT_MS = 45_000;

export async function analyzeBrief(
  originalRequest: string,
  signal?: AbortSignal,
): Promise<BriefAnalysisResponse> {
  const payload: AnalyzeRequest = { originalRequest };
  const response = await apiClient.post<BriefAnalysisResponse>(
    '/api/v1/briefs/analyze',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generateQuestionnaire(
  payload: QuestionnaireGenerationRequest,
  signal?: AbortSignal,
): Promise<QuestionnaireGenerationResponse> {
  const response = await apiClient.post<QuestionnaireGenerationResponse>(
    '/api/v1/briefs/questionnaire',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function validateQuestionnaireAnswers(
  payload: QuestionnaireValidationRequest,
  signal?: AbortSignal,
): Promise<QuestionnaireValidationResponse> {
  const response = await apiClient.post<QuestionnaireValidationResponse>(
    '/api/v1/briefs/questionnaire/validate',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function refineBrief(
  payload: RefineBriefRequest,
  signal?: AbortSignal,
): Promise<RefineBriefResponse> {
  const response = await apiClient.post<RefineBriefResponse>(
    '/api/v1/briefs/refine',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generateTechGuidance(
  payload: TechGuidanceRequest,
  signal?: AbortSignal,
): Promise<TechGuidanceResponse> {
  const response = await apiClient.post<TechGuidanceResponse>(
    '/api/v1/briefs/guidance',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function explainTechnologies(
  payload: TechExplanationRequest,
  signal?: AbortSignal,
): Promise<TechExplanationResponse> {
  const response = await apiClient.post<TechExplanationResponse>(
    '/api/v1/briefs/guidance/explain',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function advisePayments(
  payload: TechGuidanceRequest,
  signal?: AbortSignal,
): Promise<PaymentGuidance> {
  const response = await apiClient.post<PaymentGuidance>(
    '/api/v1/briefs/guidance/payments',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function validateTechStack(
  payload: TechStackSelectionRequest,
  signal?: AbortSignal,
): Promise<TechStackValidationResponse> {
  const response = await apiClient.post<TechStackValidationResponse>(
    '/api/v1/briefs/guidance/validate-stack',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generateBlueprint(
  payload: DevelopmentBlueprintRequest,
  signal?: AbortSignal,
): Promise<DevelopmentBlueprintResponse> {
  const response = await apiClient.post<DevelopmentBlueprintResponse>(
    '/api/v1/briefs/blueprint',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generateCodingPrompt(
  payload: CodingPromptRequest,
  signal?: AbortSignal,
): Promise<CodingPromptResponse> {
  const response = await apiClient.post<CodingPromptResponse>(
    '/api/v1/briefs/prompt',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generatePhasedPrompts(
  payload: PhasedPromptRequest,
  signal?: AbortSignal,
): Promise<PhasedPromptResponse> {
  const response = await apiClient.post<PhasedPromptResponse>(
    '/api/v1/briefs/prompts/phased',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}

export async function generateCustomizedPrompts(
  payload: CustomizedPromptRequest,
  signal?: AbortSignal,
): Promise<CustomizedPromptResponse> {
  const response = await apiClient.post<CustomizedPromptResponse>(
    '/api/v1/briefs/prompts/customized',
    payload,
    {
      signal,
      timeout: ANALYZE_TIMEOUT_MS,
    },
  );
  return response.data;
}
