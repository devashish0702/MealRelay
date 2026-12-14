import { apiClient, unwrapData } from './client';

export const volunteersApi = {
  async getMyProfile() {
    const res = await apiClient.get('/volunteers/me');
    return unwrapData(res);
  },

  async updateMyProfile(payload) {
    const res = await apiClient.put('/volunteers/me', {
      city: payload.city.trim(),
      pincode: payload.pincode.trim(),
      latitude:
        payload.latitude !== '' && payload.latitude != null ? Number(payload.latitude) : null,
      longitude:
        payload.longitude !== '' && payload.longitude != null ? Number(payload.longitude) : null,
      vehicleType: payload.vehicleType,
      maxCapacityKg: Number(payload.maxCapacityKg),
    });
    return unwrapData(res);
  },

  async updateAvailability(availabilityStatus) {
    const res = await apiClient.patch('/volunteers/me/availability', { availabilityStatus });
    return unwrapData(res);
  },

  async getAvailable(city) {
    const params = city ? { city } : {};
    const res = await apiClient.get('/volunteers/available', { params });
    return unwrapData(res);
  },

  async getOpenTasks({ city, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/volunteers/tasks/open', {
      params: {
        city: city?.trim() || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async acceptTask(targetId) {
    const res = await apiClient.post(`/volunteers/assignments/${targetId}/accept`);
    return unwrapData(res);
  },

  async assignToClaim(claimId, volunteerUserId) {
    const res = await apiClient.post(`/volunteers/assignments/${claimId}/assign`, {
      volunteerUserId,
    });
    return unwrapData(res);
  },

  async rejectAssignment(assignmentId, reason) {
    const res = await apiClient.post(`/volunteers/assignments/${assignmentId}/reject`, {
      reason: reason.trim(),
    });
    return unwrapData(res);
  },

  async releaseAssignment(assignmentId, reason) {
    const res = await apiClient.post(`/volunteers/assignments/${assignmentId}/release`, {
      reason: reason.trim(),
    });
    return unwrapData(res);
  },

  async getActiveAssignments({ page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/volunteers/assignments/active', { params: { page, size } });
    return unwrapData(res);
  },

  async getCompletedAssignments({ page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/volunteers/assignments/completed', { params: { page, size } });
    return unwrapData(res);
  },

  async getAllAssignments({ page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/volunteers/assignments', { params: { page, size } });
    return unwrapData(res);
  },
};
