import { apiClient, unwrapData } from './client';

export const claimsApi = {
  async getForDonation(donationId, { page = 0, size = 20 } = {}) {
    const res = await apiClient.get(`/donations/${donationId}/claims`, {
      params: { page, size },
    });
    return unwrapData(res);
  },

  async getById(claimId) {
    const res = await apiClient.get(`/claims/${claimId}`);
    return unwrapData(res);
  },

  async approve(claimId) {
    const res = await apiClient.post(`/claims/${claimId}/approve`);
    return unwrapData(res);
  },

  async reject(claimId, reason) {
    const res = await apiClient.post(`/claims/${claimId}/reject`, { reason });
    return unwrapData(res);
  },

  async create(donationId, { organizationId, claimedQuantity, notes }) {
    const res = await apiClient.post(`/donations/${donationId}/claims`, {
      organizationId: organizationId || null,
      claimedQuantity: Number(claimedQuantity),
      notes: notes?.trim() || null,
    });
    return unwrapData(res);
  },

  async getMyClaims({ organizationId, status, page = 0, size = 20 } = {}) {
    const params = { page, size };
    if (organizationId) params.organizationId = organizationId;
    if (status) params.status = status;
    const res = await apiClient.get('/claims/my', { params });
    return unwrapData(res);
  },

  async cancel(claimId, reason) {
    const res = await apiClient.post(`/claims/${claimId}/cancel`, { reason });
    return unwrapData(res);
  },
};
