import { apiClient, unwrapData } from './client';

export const organizationsApi = {
  async getMy() {
    const res = await apiClient.get('/organizations/my');
    return unwrapData(res);
  },

  async getById(orgId) {
    const res = await apiClient.get(`/organizations/${orgId}`);
    return unwrapData(res);
  },

  async create(payload) {
    const res = await apiClient.post('/organizations', payload);
    return unwrapData(res);
  },

  async update(orgId, payload) {
    const res = await apiClient.put(`/organizations/${orgId}`, payload);
    return unwrapData(res);
  },

  async getMembers(orgId) {
    const res = await apiClient.get(`/organizations/${orgId}/members`);
    return unwrapData(res);
  },

  async addMember(orgId, payload) {
    const res = await apiClient.post(`/organizations/${orgId}/members`, payload);
    return unwrapData(res);
  },

  async removeMember(orgId, memberId) {
    const res = await apiClient.delete(`/organizations/${orgId}/members/${memberId}`);
    return unwrapData(res);
  },
};
