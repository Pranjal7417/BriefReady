import axios from 'axios';
import type { ApiErrorResponse } from './types';

const DEFAULT_API_BASE_URL = 'http://localhost:8080';

export const apiBaseUrl =
  (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim() ||
  DEFAULT_API_BASE_URL;

export const apiClient = axios.create({
  baseURL: apiBaseUrl,
  timeout: 10_000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

export function extractApiErrorMessage(error: unknown): string {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    const validationErrors = error.response?.data?.validationErrors;
    if (validationErrors) {
      const firstValidationMessage = Object.values(validationErrors).find(Boolean);
      if (firstValidationMessage) {
        return firstValidationMessage;
      }
    }
    const serverMessage = error.response?.data?.message;
    if (serverMessage) {
      return serverMessage;
    }
    if (error.response?.status) {
      return `Backend returned HTTP ${error.response.status}`;
    }
    if (error.code === 'ECONNABORTED') {
      return 'Request timed out while waiting for the backend.';
    }
    return error.message || 'Unable to reach the backend service.';
  }

  if (error instanceof Error) {
    return error.message;
  }

  return 'An unexpected error occurred.';
}
