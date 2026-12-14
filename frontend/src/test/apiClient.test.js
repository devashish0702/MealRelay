import axios, { AxiosError } from 'axios';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiClient, subscribeUnauthorized } from '../api/client';
import { tokenStore } from '../api/tokenStore';

function unauthorizedResponse(config) {
  const response = {
    config,
    data: {
      success: false,
      errorCode: 'UNAUTHORIZED',
      message: 'Authentication is required or token is invalid',
    },
    headers: {},
    status: 401,
    statusText: 'Unauthorized',
  };
  return new AxiosError('Request failed with status code 401', 'ERR_BAD_REQUEST', config, null, response);
}

afterEach(() => {
  tokenStore.clear();
  vi.restoreAllMocks();
  apiClient.defaults.adapter = undefined;
});

describe('API authentication handling', () => {
  it('refreshes an expired access token and retries the original request', async () => {
    tokenStore.setTokens('expired-access', 'valid-refresh');
    const refresh = vi.spyOn(axios, 'post').mockResolvedValue({
      data: { data: { accessToken: 'new-access', refreshToken: 'rotated-refresh' } },
    });
    const requestAuthorization = [];
    apiClient.defaults.adapter = vi.fn(async (config) => {
      requestAuthorization.push(config.headers.Authorization);
      if (requestAuthorization.length === 1) {
        throw unauthorizedResponse(config);
      }
      return {
        config,
        data: { success: true, data: { userId: 'user-1' } },
        headers: {},
        status: 200,
        statusText: 'OK',
      };
    });

    const response = await apiClient.get('/auth/me');

    expect(refresh).toHaveBeenCalledWith(
      expect.stringMatching(/\/auth\/refresh$/),
      { refreshToken: 'valid-refresh' },
      expect.any(Object)
    );
    expect(requestAuthorization).toEqual(['Bearer expired-access', 'Bearer new-access']);
    expect(response.data.data.userId).toBe('user-1');
    expect(tokenStore.getAccessToken()).toBe('new-access');
    expect(tokenStore.getRefreshToken()).toBe('rotated-refresh');
  });

  it('clears tokens and notifies the auth provider when refresh is rejected', async () => {
    tokenStore.setTokens('expired-access', 'revoked-refresh');
    vi.spyOn(axios, 'post').mockRejectedValue(new Error('Refresh rejected'));
    const onUnauthorized = vi.fn();
    const unsubscribe = subscribeUnauthorized(onUnauthorized);
    apiClient.defaults.adapter = vi.fn(async (config) => {
      throw unauthorizedResponse(config);
    });

    await expect(apiClient.get('/auth/me')).rejects.toMatchObject({
      name: 'ApiClientError',
      status: 401,
      errorCode: 'UNAUTHORIZED',
    });

    expect(tokenStore.getAccessToken()).toBeNull();
    expect(tokenStore.getRefreshToken()).toBeNull();
    expect(onUnauthorized).toHaveBeenCalledOnce();
    unsubscribe();
  });

  it('preserves standardized backend validation errors', async () => {
    const config = {};
    const response = {
      config,
      data: {
        success: false,
        errorCode: 'VALIDATION_ERROR',
        message: 'Request validation failed',
        validationErrors: { claimedQuantity: 'must be at least 1' },
      },
      headers: {},
      status: 400,
      statusText: 'Bad Request',
    };
    apiClient.defaults.adapter = vi.fn(async () => {
      throw new AxiosError('Request failed with status code 400', 'ERR_BAD_REQUEST', config, null, response);
    });

    await expect(apiClient.post('/donations/food-id/claims', { claimedQuantity: 0 })).rejects.toMatchObject({
      name: 'ApiClientError',
      status: 400,
      errorCode: 'VALIDATION_ERROR',
      validationErrors: { claimedQuantity: 'must be at least 1' },
      message: 'Request validation failed (claimedQuantity: must be at least 1)',
    });
  });
});
