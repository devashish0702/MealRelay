import { apiClient, unwrapData } from './client';

export const adminApi = {
  async getPlatformStats() {
    const res = await apiClient.get('/admin/analytics/summary');
    return unwrapData(res);
  },

  async getPendingVerifications({ targetType = 'ORGANIZATION', page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/verifications/pending', {
      params: { targetType, page, size },
    });
    return unwrapData(res);
  },

  async approveVerification(targetType, targetId) {
    const res = await apiClient.post(`/admin/verifications/${targetType}/${targetId}/approve`);
    return unwrapData(res);
  },

  async rejectVerification(targetType, targetId, reason) {
    const res = await apiClient.post(`/admin/verifications/${targetType}/${targetId}/reject`, {
      reason: reason.trim(),
    });
    return unwrapData(res);
  },

  async getUsers({ role, accountStatus, search, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/users', {
      params: {
        role: role || undefined,
        accountStatus: accountStatus || undefined,
        search: search?.trim() || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async updateUserStatus(userId, { accountStatus, reason }) {
    const res = await apiClient.patch(`/admin/users/${userId}/status`, {
      accountStatus,
      reason: reason.trim(),
    });
    return unwrapData(res);
  },

  async getOrganizations({ organizationType, verificationStatus, city, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/organizations', {
      params: {
        organizationType: organizationType || undefined,
        verificationStatus: verificationStatus || undefined,
        city: city?.trim() || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async getDonations({ status, city, foodCategory, search, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/donations', {
      params: {
        status: status || undefined,
        city: city?.trim() || undefined,
        foodCategory: foodCategory || undefined,
        search: search?.trim() || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async getClaims({ status, donationId, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/claims', {
      params: {
        status: status || undefined,
        donationId: donationId || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async getAuditLogs({ entityType, entityId, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/admin/audit-logs', {
      params: {
        entityType: entityType || undefined,
        entityId: entityId || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },
};
