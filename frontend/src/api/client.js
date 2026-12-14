import axios from 'axios';
import { tokenStore } from './tokenStore';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export class ApiClientError extends Error {
  constructor(message, { status = 0, errorCode = 'REQUEST_FAILED', validationErrors = null } = {}) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.errorCode = errorCode;
    this.validationErrors = validationErrors;
  }
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
  timeout: 15000,
});

apiClient.interceptors.request.use((config) => {
  const token = tokenStore.getAccessToken();
  if (token) {
    config.headers = config.headers || {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshPromise = null;
const unauthorizedListeners = new Set();

export function subscribeUnauthorized(listener) {
  unauthorizedListeners.add(listener);
  return () => unauthorizedListeners.delete(listener);
}

function notifyUnauthorized() {
  unauthorizedListeners.forEach((fn) => fn());
}

function formatErrorMessage(payload, fallbackMessage) {
  const baseMessage = payload?.message || fallbackMessage || 'Unable to reach MealRelay API';
  const fieldErrors = payload?.validationErrors;
  if (fieldErrors && typeof fieldErrors === 'object') {
    const entries = Object.entries(fieldErrors);
    if (entries.length > 0 && baseMessage === 'Request validation failed') {
      const details = entries.map(([field, msg]) => `${field}: ${msg}`).join('; ');
      return `${baseMessage} (${details})`;
    }
  }
  return baseMessage;
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;

    const requestUrl = originalRequest?.url || '';
    const isAuthEndpoint =
      requestUrl.includes('/auth/login') ||
      requestUrl.includes('/auth/register') ||
      requestUrl.includes('/auth/refresh');

    if (status === 401 && !isAuthEndpoint) {
      const refreshToken = tokenStore.getRefreshToken();
      if (!originalRequest?._retry && refreshToken) {
        originalRequest._retry = true;
        try {
          if (!refreshPromise) {
            refreshPromise = axios
              .post(
                `${API_BASE_URL}/auth/refresh`,
                { refreshToken },
                {
                  headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
                  timeout: 15000,
                }
              )
              .then((res) => {
                const data = res.data?.data;
                if (!data?.accessToken) {
                  throw new Error('Refresh response did not include an access token');
                }
                tokenStore.setTokens(data.accessToken, data.refreshToken);
                return data.accessToken;
              })
              .finally(() => {
                refreshPromise = null;
              });
          }
          const nextAccessToken = await refreshPromise;
          originalRequest.headers = originalRequest.headers || {};
          originalRequest.headers.Authorization = `Bearer ${nextAccessToken}`;
          return apiClient(originalRequest);
        } catch {
          tokenStore.clear();
          notifyUnauthorized();
        }
      } else {
        tokenStore.clear();
        notifyUnauthorized();
      }
    }

    const payload = error.response?.data;
    const normalized = new ApiClientError(formatErrorMessage(payload, error.message), {
      status: status || 0,
      errorCode: payload?.errorCode || (status ? `HTTP_${status}` : 'NETWORK_ERROR'),
      validationErrors: payload?.validationErrors || null,
    });
    return Promise.reject(normalized);
  }
);

export function unwrapData(response) {
  return response.data?.data;
}
