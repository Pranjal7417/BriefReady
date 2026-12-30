import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  generateBlueprint,
  generateCustomizedPrompts,
} from '../api/briefs';
import { extractApiErrorMessage } from '../api/client';
import type {
  AiCodingTool,
  BriefAnalysisResponse,
  CustomizedPromptResponse,
  DeveloperPreferences,
  DevelopmentBlueprintResponse,
  PromptDeliveryMode,
  SelectedCategoryTech,
} from '../api/types';

export interface UseDevelopmentBlueprintState {
  blueprint: DevelopmentBlueprintResponse | null;
  masterPromptResponse: CustomizedPromptResponse | null;
  phasedPromptResponse: CustomizedPromptResponse | null;
  isGeneratingBlueprint: boolean;
  blueprintError: string | null;
  isLoadingMasterPrompt: boolean;
  isLoadingPhasedPrompt: boolean;
  promptError: string | null;
  generateAll: (
    briefAnalysis: BriefAnalysisResponse,
    developerPreferences: DeveloperPreferences,
    selectedTechnologies: SelectedCategoryTech[],
    selectedPaymentGateway?: string | null,
    initialMode?: PromptDeliveryMode,
  ) => Promise<void>;
  generatePromptMode: (
    briefAnalysis: BriefAnalysisResponse,
    developerPreferences: DeveloperPreferences,
    mode: PromptDeliveryMode,
    overrideTool?: AiCodingTool,
  ) => Promise<void>;
  reset: () => void;
}

export function useDevelopmentBlueprint(): UseDevelopmentBlueprintState {
  const [blueprint, setBlueprint] =
    useState<DevelopmentBlueprintResponse | null>(null);
  const [masterPromptResponse, setMasterPromptResponse] =
    useState<CustomizedPromptResponse | null>(null);
  const [phasedPromptResponse, setPhasedPromptResponse] =
    useState<CustomizedPromptResponse | null>(null);

  const [isGeneratingBlueprint, setIsGeneratingBlueprint] = useState(false);
  const [blueprintError, setBlueprintError] = useState<string | null>(null);
  const [isLoadingMasterPrompt, setIsLoadingMasterPrompt] = useState(false);
  const [isLoadingPhasedPrompt, setIsLoadingPhasedPrompt] = useState(false);
  const [promptError, setPromptError] = useState<string | null>(null);

  const abortControllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const reset = useCallback(() => {
    abortControllerRef.current?.abort();
    abortControllerRef.current = null;
    setBlueprint(null);
    setMasterPromptResponse(null);
    setPhasedPromptResponse(null);
    setIsGeneratingBlueprint(false);
    setBlueprintError(null);
    setIsLoadingMasterPrompt(false);
    setIsLoadingPhasedPrompt(false);
    setPromptError(null);
  }, []);

  const generateAll = useCallback(
    async (
      briefAnalysis: BriefAnalysisResponse,
      developerPreferences: DeveloperPreferences,
      selectedTechnologies: SelectedCategoryTech[],
      selectedPaymentGateway?: string | null,
      initialMode: PromptDeliveryMode = 'MASTER',
    ) => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      setIsGeneratingBlueprint(true);
      setBlueprintError(null);
      setPromptError(null);
      setMasterPromptResponse(null);
      setPhasedPromptResponse(null);
      let generatedBp: DevelopmentBlueprintResponse | null = null;

      try {
        const bp = await generateBlueprint(
          {
            briefAnalysis,
            developerPreferences,
            selectedTechnologies,
            selectedPaymentGateway: selectedPaymentGateway ?? null,
          },
          controller.signal,
        );
        if (controller.signal.aborted) {
          return;
        }
        generatedBp = bp;
        setBlueprint(bp);
        setIsGeneratingBlueprint(false);

        if (initialMode === 'MASTER') {
          setIsLoadingMasterPrompt(true);
        } else {
          setIsLoadingPhasedPrompt(true);
        }

        const customized = await generateCustomizedPrompts(
          {
            briefAnalysis,
            developerPreferences,
            blueprint: bp,
            deliveryMode: initialMode,
            targetMode: initialMode,
          },
          controller.signal,
        );
        if (controller.signal.aborted) {
          return;
        }
        if (initialMode === 'MASTER') {
          setMasterPromptResponse(customized);
          setIsLoadingMasterPrompt(false);
        } else {
          setPhasedPromptResponse(customized);
          setIsLoadingPhasedPrompt(false);
        }
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return;
        }
        const message = extractApiErrorMessage(err);
        setIsGeneratingBlueprint(false);
        setIsLoadingMasterPrompt(false);
        setIsLoadingPhasedPrompt(false);
        if (!generatedBp) {
          setBlueprintError(message);
        } else {
          setPromptError(message);
        }
      }
    },
    [],
  );

  const generatePromptMode = useCallback(
    async (
      briefAnalysis: BriefAnalysisResponse,
      developerPreferences: DeveloperPreferences,
      mode: PromptDeliveryMode,
      overrideTool?: AiCodingTool,
    ) => {
      if (!blueprint) {
        return;
      }

      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      const effectivePrefs: DeveloperPreferences = overrideTool
        ? { ...developerPreferences, preferredAiTool: overrideTool }
        : developerPreferences;

      setPromptError(null);
      if (mode === 'MASTER') {
        setIsLoadingMasterPrompt(true);
      } else {
        setIsLoadingPhasedPrompt(true);
      }

      try {
        const customized = await generateCustomizedPrompts(
          {
            briefAnalysis,
            developerPreferences: effectivePrefs,
            blueprint,
            deliveryMode: mode,
            targetMode: mode,
          },
          controller.signal,
        );
        if (controller.signal.aborted) {
          return;
        }
        if (mode === 'MASTER') {
          setMasterPromptResponse(customized);
          setIsLoadingMasterPrompt(false);
        } else {
          setPhasedPromptResponse(customized);
          setIsLoadingPhasedPrompt(false);
        }
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return;
        }
        setPromptError(extractApiErrorMessage(err));
        setIsLoadingMasterPrompt(false);
        setIsLoadingPhasedPrompt(false);
      }
    },
    [blueprint],
  );

  return {
    blueprint,
    masterPromptResponse,
    phasedPromptResponse,
    isGeneratingBlueprint,
    blueprintError,
    isLoadingMasterPrompt,
    isLoadingPhasedPrompt,
    promptError,
    generateAll,
    generatePromptMode,
    reset,
  };
}
