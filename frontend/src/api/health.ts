import { apiClient } from './client';
import type { HealthResponse } from './types';

export async function fetchBackendHealth(
  signal?: AbortSignal,
): Promise<HealthResponse> {
  const response = await apiClient.get<HealthResponse>('/api/v1/health', {
    signal,
  });
  return response.data;
}
