import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import { analyzeBrief } from '../api/briefs';
import { extractApiErrorMessage } from '../api/client';
import type { BriefAnalysisResponse } from '../api/types';

export type AnalysisStatus = 'idle' | 'loading' | 'success' | 'error';

export interface BriefAnalysisState {
  status: AnalysisStatus;
  data: BriefAnalysisResponse | null;
  error: string | null;
  runId: number;
  analyze: (originalRequest: string) => Promise<void>;
  reset: () => void;
}

const MIN_REQUEST_LENGTH = 10;
const MAX_REQUEST_LENGTH = 20_000;

export function useBriefAnalysis(): BriefAnalysisState {
  const [status, setStatus] = useState<AnalysisStatus>('idle');
  const [data, setData] = useState<BriefAnalysisResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [runId, setRunId] = useState(0);
  const abortControllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const reset = useCallback(() => {
    abortControllerRef.current?.abort();
    abortControllerRef.current = null;
    setStatus('idle');
    setData(null);
    setError(null);
    setRunId((prev) => prev + 1);
  }, []);

  const analyze = useCallback(async (originalRequest: string) => {
    const trimmed = originalRequest.trim();
    if (trimmed.length < MIN_REQUEST_LENGTH || trimmed.length > MAX_REQUEST_LENGTH) {
      setStatus('error');
      setData(null);
      setError(
        `Please enter between ${MIN_REQUEST_LENGTH} and ${MAX_REQUEST_LENGTH} characters before analyzing.`,
      );
      return;
    }

    abortControllerRef.current?.abort();
    const controller = new AbortController();
    abortControllerRef.current = controller;

    setStatus('loading');
    setData(null);
    setError(null);
    setRunId((prev) => prev + 1);

    try {
      const response = await analyzeBrief(trimmed, controller.signal);
      if (!controller.signal.aborted) {
        setData(response);
        setStatus('success');
      }
    } catch (err: unknown) {
      if (axios.isCancel(err) || controller.signal.aborted) {
        return;
      }
      setData(null);
      setError(extractApiErrorMessage(err));
      setStatus('error');
    }
  }, []);

  return { status, data, error, runId, analyze, reset };
}
