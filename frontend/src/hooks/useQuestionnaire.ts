import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  generateQuestionnaire,
  refineBrief,
  validateQuestionnaireAnswers,
} from '../api/briefs';
import { extractApiErrorMessage } from '../api/client';
import type {
  BriefAnalysisResponse,
  Questionnaire,
  QuestionnaireAnswer,
  QuestionnaireGenerationResponse,
  QuestionnaireSubmission,
  QuestionnaireValidationResponse,
  RefineBriefResponse,
} from '../api/types';

export interface UseQuestionnaireState {
  questionnaireResponse: QuestionnaireGenerationResponse | null;
  questionnaire: Questionnaire | null;
  isGenerating: boolean;
  generationError: string | null;
  isVerifying: boolean;
  verificationResult: QuestionnaireValidationResponse | null;
  verificationError: string | null;
  isRefining: boolean;
  refinementResult: RefineBriefResponse | null;
  refinementError: string | null;
  followUpRound: number;
  generate: (
    analysis: BriefAnalysisResponse,
    previousAnswers?: QuestionnaireAnswer[],
  ) => Promise<QuestionnaireGenerationResponse | null>;
  generateFollowUps: (
    analysis: BriefAnalysisResponse,
    answers: QuestionnaireAnswer[],
  ) => Promise<QuestionnaireGenerationResponse | null>;
  verify: (
    questionnaire: Questionnaire,
    submission: QuestionnaireSubmission,
    analysis: BriefAnalysisResponse,
  ) => Promise<QuestionnaireValidationResponse | null>;
  applyRefinement: (
    analysis: BriefAnalysisResponse,
    questionnaire: Questionnaire,
    submission: QuestionnaireSubmission,
  ) => Promise<RefineBriefResponse | null>;
  clearVerificationAndRefinement: () => void;
  reset: () => void;
}

function inferProjectTypeForQuestionnaire(
  analysis: BriefAnalysisResponse,
): string | undefined {
  const explicit = analysis.confirmedRequirements.find(
    (req) =>
      req.category.trim().toLowerCase() === 'project type' &&
      req.description.trim().length > 0,
  );
  if (explicit) {
    return explicit.description.trim().slice(0, 120);
  }
  const draftTitle = analysis.draftBrief?.title?.trim();
  if (
    draftTitle &&
    !draftTitle.toLowerCase().includes('mock project brief')
  ) {
    return draftTitle.slice(0, 120);
  }
  const raw = analysis.originalRequest.toLowerCase();
  if (/\b(?:e-?commerce|online store|web store|marketplace)\b/.test(raw)) {
    return 'E-commerce website';
  }
  if (/\b(?:hospital|clinic|healthcare|patient|medical)\b/.test(raw)) {
    return 'Healthcare management system';
  }
  if (/\b(?:learning platform|lms|course portal|courses)\b/.test(raw)) {
    return 'Learning platform';
  }
  if (/\b(?:portfolio|marketing site|brochure)\b/.test(raw)) {
    return 'Portfolio website';
  }
  if (/\b(?:booking|appointment|reservation|scheduler)\b/.test(raw)) {
    return 'Booking platform';
  }
  if (/\b(?:saas|portal|dashboard|crm)\b/.test(raw)) {
    return 'Web portal';
  }
  return undefined;
}

export function useQuestionnaire(): UseQuestionnaireState {
  const [questionnaireResponse, setQuestionnaireResponse] =
    useState<QuestionnaireGenerationResponse | null>(null);
  const [isGenerating, setIsGenerating] = useState(false);
  const [generationError, setGenerationError] = useState<string | null>(null);

  const [isVerifying, setIsVerifying] = useState(false);
  const [verificationResult, setVerificationResult] =
    useState<QuestionnaireValidationResponse | null>(null);
  const [verificationError, setVerificationError] = useState<string | null>(
    null,
  );

  const [isRefining, setIsRefining] = useState(false);
  const [refinementResult, setRefinementResult] =
    useState<RefineBriefResponse | null>(null);
  const [refinementError, setRefinementError] = useState<string | null>(null);
  const [previousAnswersHistory, setPreviousAnswersHistory] = useState<
    QuestionnaireAnswer[]
  >([]);
  const [followUpRound, setFollowUpRound] = useState(0);

  const abortControllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const clearVerificationAndRefinement = useCallback(() => {
    setVerificationResult(null);
    setVerificationError(null);
    setRefinementResult(null);
    setRefinementError(null);
  }, []);

  const reset = useCallback(() => {
    abortControllerRef.current?.abort();
    abortControllerRef.current = null;
    setQuestionnaireResponse(null);
    setIsGenerating(false);
    setGenerationError(null);
    setIsVerifying(false);
    setVerificationResult(null);
    setVerificationError(null);
    setIsRefining(false);
    setRefinementResult(null);
    setRefinementError(null);
    setPreviousAnswersHistory([]);
    setFollowUpRound(0);
  }, []);

  const generate = useCallback(
    async (
      analysis: BriefAnalysisResponse,
      previousAnswers: QuestionnaireAnswer[] = [],
    ): Promise<QuestionnaireGenerationResponse | null> => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      setIsGenerating(true);
      setGenerationError(null);
      setVerificationResult(null);
      setVerificationError(null);
      setRefinementResult(null);
      setRefinementError(null);
      if (previousAnswers.length === 0) {
        setPreviousAnswersHistory([]);
        setFollowUpRound(0);
      }

      try {
        const result = await generateQuestionnaire(
          {
            originalRequest: analysis.originalRequest,
            confirmedRequirements: analysis.confirmedRequirements,
            unclearRequirements: analysis.unclearRequirements,
            missingDecisions: analysis.missingDecisions,
            evidence: analysis.evidence,
            contradictions: analysis.contradictions,
            projectType: inferProjectTypeForQuestionnaire(analysis),
            previousAnswers,
          },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setQuestionnaireResponse(result);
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
    [],
  );

  const generateFollowUps = useCallback(
    async (
      analysis: BriefAnalysisResponse,
      answers: QuestionnaireAnswer[],
    ): Promise<QuestionnaireGenerationResponse | null> => {
      const mergedMap = new Map<string, QuestionnaireAnswer>();
      for (const prev of previousAnswersHistory) {
        mergedMap.set(prev.questionId, prev);
      }
      for (const ans of answers) {
        mergedMap.set(ans.questionId, ans);
      }
      const merged = Array.from(mergedMap.values());
      setPreviousAnswersHistory(merged);
      const result = await generate(analysis, merged);
      if (result) {
        setFollowUpRound((prev) => prev + 1);
      }
      return result;
    },
    [generate, previousAnswersHistory],
  );

  const verify = useCallback(
    async (
      questionnaire: Questionnaire,
      submission: QuestionnaireSubmission,
      analysis: BriefAnalysisResponse,
    ): Promise<QuestionnaireValidationResponse | null> => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      setIsVerifying(true);
      setVerificationError(null);

      try {
        const result = await validateQuestionnaireAnswers(
          {
            questionnaire,
            submission,
            originalConfirmedRequirements: analysis.confirmedRequirements,
          },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setVerificationResult(result);
          setIsVerifying(false);
        }
        return result;
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return null;
        }
        setVerificationError(extractApiErrorMessage(err));
        setIsVerifying(false);
        return null;
      }
    },
    [],
  );

  const applyRefinement = useCallback(
    async (
      analysis: BriefAnalysisResponse,
      questionnaire: Questionnaire,
      submission: QuestionnaireSubmission,
    ): Promise<RefineBriefResponse | null> => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      setIsRefining(true);
      setRefinementError(null);

      try {
        const result = await refineBrief(
          {
            currentBriefAnalysis: analysis,
            questionnaire,
            submission,
          },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setRefinementResult(result);
          setVerificationResult(result.validationSummary);
          setIsRefining(false);
        }
        return result;
      } catch (err: unknown) {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return null;
        }
        setRefinementError(extractApiErrorMessage(err));
        setIsRefining(false);
        return null;
      }
    },
    [],
  );

  return {
    questionnaireResponse,
    questionnaire: questionnaireResponse?.questionnaire ?? null,
    isGenerating,
    generationError,
    isVerifying,
    verificationResult,
    verificationError,
    isRefining,
    refinementResult,
    refinementError,
    followUpRound,
    generate,
    generateFollowUps,
    verify,
    applyRefinement,
    clearVerificationAndRefinement,
    reset,
  };
}
