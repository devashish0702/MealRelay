import { apiClient, unwrapData } from './client';

export const donationsApi = {
  async create(payload) {
    const res = await apiClient.post('/donations', payload);
    return unwrapData(res);
  },

  async update(donationId, payload) {
    const res = await apiClient.put(`/donations/${donationId}`, payload);
    return unwrapData(res);
  },

  async cancel(donationId, reason) {
    const res = await apiClient.post(`/donations/${donationId}/cancel`, { reason });
    return unwrapData(res);
  },

  async getMyDonations({ organizationId, status, page = 0, size = 20, sortBy = 'createdAt', sortDir = 'desc' } = {}) {
    const params = { page, size, sortBy, sortDir };
    if (organizationId) params.organizationId = organizationId;
    if (status) params.status = status;
    const res = await apiClient.get('/donations/my', { params });
    return unwrapData(res);
  },

  async getById(donationId) {
    const res = await apiClient.get(`/donations/${donationId}`);
    return unwrapData(res);
  },

  async discover({
    city,
    state,
    foodCategory,
    dietaryType,
    minQuantity,
    q,
    status,
    page = 0,
    size = 12,
    sortBy = 'expiryAt',
    sortDir = 'asc',
  } = {}) {
    const params = { page, size, sortBy, sortDir };
    if (city) params.city = city;
    if (state) params.state = state;
    if (foodCategory) params.foodCategory = foodCategory;
    if (dietaryType) params.dietaryType = dietaryType;
    if (minQuantity) params.minQuantity = minQuantity;
    if (q) params.q = q;
    if (status) params.status = status;
    const res = await apiClient.get('/donations/discover', { params });
    return unwrapData(res);
  },
};
