import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import { generateTechGuidance, validateTechStack } from '../api/briefs';
import { extractApiErrorMessage } from '../api/client';
import {
  buildSyncedDevelopmentTimeline,
  DEFAULT_DEVELOPMENT_TIMELINE,
} from '../utils/timelineUtils';
import type {
  BriefAnalysisResponse,
  DeveloperPreferences,
  SelectedCategoryTech,
  TechGuidanceResponse,
  TechStackValidationResponse,
} from '../api/types';

export const DEFAULT_DEVELOPER_PREFERENCES: DeveloperPreferences = {
  experienceLevel: 'BEGINNER',
  preferredLanguages: ['TypeScript', 'Java'],
  budgetTier: 'LOW',
  maxBudgetUsd: null,
  projectComplexity: 'SIMPLE',
  developmentTimeline: { ...DEFAULT_DEVELOPMENT_TIMELINE },
  preferredAiTool: 'ANTIGRAVITY',
  customAiToolName: null,
  additionalNotes: null,
};

function buildInitialPreferences(
  initialAnalysis?: BriefAnalysisResponse,
): DeveloperPreferences {
  if (!initialAnalysis) {
    return DEFAULT_DEVELOPER_PREFERENCES;
  }
  return {
    ...DEFAULT_DEVELOPER_PREFERENCES,
    developmentTimeline: buildSyncedDevelopmentTimeline(initialAnalysis),
  };
}

export interface UseTechGuidanceState {
  preferences: DeveloperPreferences;
  setPreferences: (prefs: DeveloperPreferences) => void;
  guidance: TechGuidanceResponse | null;
  isGenerating: boolean;
  generationError: string | null;
  selections: SelectedCategoryTech[];
  setSelections: (selections: SelectedCategoryTech[]) => void;
  selectedPaymentGateway: string | null;
  setSelectedPaymentGateway: (gateway: string | null) => void;
  validationResult: TechStackValidationResponse | null;
  isValidating: boolean;
  validationError: string | null;
  generate: (
    briefAnalysis: BriefAnalysisResponse,
    overridePreferences?: DeveloperPreferences,
  ) => Promise<TechGuidanceResponse | null>;
  validateSelection: (
    briefAnalysis: BriefAnalysisResponse,
    nextSelections?: SelectedCategoryTech[],
    gateway?: string | null,
  ) => Promise<TechStackValidationResponse | null>;
  clearGuidanceResults: () => void;
  clearValidation: () => void;
  syncTimelineFromAnalysis: (analysis: BriefAnalysisResponse) => void;
  reset: (nextAnalysis?: BriefAnalysisResponse) => void;
}

function buildDefaultSelections(
  guidance: TechGuidanceResponse,
): SelectedCategoryTech[] {
  return guidance.recommendations.map((rec) => ({
    category: rec.category,
    selectionSource: 'RECOMMENDED',
    technologyName: rec.recommendedChoice,
    userApproved: false,
    rationaleNote: null,
  }));
}

export function useTechGuidance(
  initialAnalysis?: BriefAnalysisResponse,
): UseTechGuidanceState {
  const [preferences, setPreferences] = useState<DeveloperPreferences>(() =>
    buildInitialPreferences(initialAnalysis),
  );
  const [guidance, setGuidance] = useState<TechGuidanceResponse | null>(null);
  const [isGenerating, setIsGenerating] = useState(false);
  const [generationError, setGenerationError] = useState<string | null>(null);

  const [selections, setSelections] = useState<SelectedCategoryTech[]>([]);
  const [selectedPaymentGateway, setSelectedPaymentGateway] = useState<
    string | null
  >(null);

  const [validationResult, setValidationResult] =
    useState<TechStackValidationResponse | null>(null);
  const [isValidating, setIsValidating] = useState(false);
  const [validationError, setValidationError] = useState<string | null>(null);

  const abortControllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const clearValidation = useCallback(() => {
    setValidationResult(null);
    setIsValidating(false);
    setValidationError(null);
  }, []);

  const clearGuidanceResults = useCallback(() => {
    abortControllerRef.current?.abort();
    abortControllerRef.current = null;
    setGuidance(null);
    setIsGenerating(false);
    setGenerationError(null);
    setSelections([]);
    setSelectedPaymentGateway(null);
    clearValidation();
  }, [clearValidation]);

  const syncTimelineFromAnalysis = useCallback(
    (nextAnalysis: BriefAnalysisResponse) => {
      const syncedTimeline = buildSyncedDevelopmentTimeline(nextAnalysis);
      setPreferences((prev) => ({
        ...prev,
        developmentTimeline: syncedTimeline,
      }));
    },
    [],
  );

  const reset = useCallback(
    (nextAnalysis?: BriefAnalysisResponse) => {
      clearGuidanceResults();
      setPreferences(buildInitialPreferences(nextAnalysis));
    },
    [clearGuidanceResults],
  );

  const updateSelections = useCallback(
    (nextSelections: SelectedCategoryTech[]) => {
      setSelections(nextSelections);
      setValidationResult(null);
      setValidationError(null);
    },
    [],
  );

  const updateSelectedPaymentGateway = useCallback(
    (gateway: string | null) => {
      setSelectedPaymentGateway(gateway);
      setValidationResult(null);
      setValidationError(null);
    },
    [],
  );

  const generate = useCallback(
    async (
      briefAnalysis: BriefAnalysisResponse,
      overridePreferences?: DeveloperPreferences,
    ): Promise<TechGuidanceResponse | null> => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      const effectivePreferences = overridePreferences ?? preferences;
      setIsGenerating(true);
      setGenerationError(null);
      setValidationResult(null);
      setValidationError(null);

      try {
        const result = await generateTechGuidance(
          {
            briefAnalysis,
            developerPreferences: effectivePreferences,
          },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setGuidance(result);
          setSelections(buildDefaultSelections(result));
          setSelectedPaymentGateway(null);
          setIsGenerating(false);
        }
        return result;
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return null;
        }
        setGenerationError(extractApiErrorMessage(err));
        setIsGenerating(false);
        return null;
      }
    },
    [preferences],
  );

  const validateSelection = useCallback(
    async (
      briefAnalysis: BriefAnalysisResponse,
      nextSelections?: SelectedCategoryTech[],
      gateway?: string | null,
    ): Promise<TechStackValidationResponse | null> => {
      if (!guidance) {
        return null;
      }

      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      const activeSelections = nextSelections ?? selections;
      const activeGateway =
        gateway !== undefined ? gateway : selectedPaymentGateway;

      setIsValidating(true);
      setValidationError(null);

      try {
        const result = await validateTechStack(
          {
            briefAnalysis,
            developerPreferences: preferences,
            aiGuidance: guidance,
            selections: activeSelections,
            selectedPaymentGateway: activeGateway,
          },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setValidationResult(result);
          setIsValidating(false);
        }
        return result;
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return null;
        }
        setValidationError(extractApiErrorMessage(err));
        setIsValidating(false);
        return null;
      }
    },
    [guidance, preferences, selections, selectedPaymentGateway],
  );

  return {
    preferences,
    setPreferences,
    guidance,
    isGenerating,
    generationError,
    selections,
    setSelections: updateSelections,
    selectedPaymentGateway,
    setSelectedPaymentGateway: updateSelectedPaymentGateway,
    validationResult,
    isValidating,
    validationError,
    generate,
    validateSelection,
    clearGuidanceResults,
    clearValidation,
    syncTimelineFromAnalysis,
    reset,
  };
}
