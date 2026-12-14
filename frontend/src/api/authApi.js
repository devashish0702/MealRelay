import { apiClient, unwrapData } from './client';

export const authApi = {
  async login(credentials) {
    const res = await apiClient.post('/auth/login', credentials);
    return unwrapData(res);
  },

  async register(payload) {
    const res = await apiClient.post('/auth/register', payload);
    return unwrapData(res);
  },

  async refresh(refreshToken) {
    const res = await apiClient.post('/auth/refresh', { refreshToken });
    return unwrapData(res);
  },

  async logout(refreshToken) {
    const res = await apiClient.post('/auth/logout', refreshToken ? { refreshToken } : {});
    return unwrapData(res);
  },

  async me() {
    const res = await apiClient.get('/auth/me');
    return unwrapData(res);
  },

  async health() {
    const res = await apiClient.get('/health');
    return unwrapData(res);
  },
};
