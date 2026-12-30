import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { extractApiErrorMessage } from '../api/client';
import { fetchBackendHealth } from '../api/health';
import type { HealthResponse } from '../api/types';

export type ConnectionStatus = 'loading' | 'connected' | 'error';

export interface BackendHealthState {
  status: ConnectionStatus;
  data: HealthResponse | null;
  error: string | null;
  retry: () => void;
}

export function useBackendHealth(): BackendHealthState {
  const [status, setStatus] = useState<ConnectionStatus>('loading');
  const [data, setData] = useState<HealthResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  const retry = useCallback(() => {
    setAttempt((prev) => prev + 1);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    setStatus('loading');
    setError(null);

    fetchBackendHealth(controller.signal)
      .then((health) => {
        if (!controller.signal.aborted) {
          setData(health);
          setStatus('connected');
        }
      })
      .catch((err: unknown) => {
        if (axios.isCancel(err) || controller.signal.aborted) {
          return;
        }
        setData(null);
        setError(extractApiErrorMessage(err));
        setStatus('error');
      });

    return () => {
      controller.abort();
    };
  }, [attempt]);

  return { status, data, error, retry };
}
