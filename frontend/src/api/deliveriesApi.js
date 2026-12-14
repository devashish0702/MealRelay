import { apiClient, unwrapData } from './client';

export const deliveriesApi = {
  async getMyDeliveries({ status, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/deliveries/my', {
      params: {
        status: status || undefined,
        page,
        size,
      },
    });
    return unwrapData(res);
  },

  async getById(deliveryId) {
    const res = await apiClient.get(`/deliveries/${deliveryId}`);
    return unwrapData(res);
  },

  async issuePickupOtp(deliveryId) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/pickup-otp`);
    return unwrapData(res);
  },

  async issueDeliveryOtp(deliveryId) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/delivery-otp`);
    return unwrapData(res);
  },

  async verifyPickup(deliveryId, { pickupOtp, pickupNotes }) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/pickup`, {
      pickupOtp,
      pickupNotes: pickupNotes?.trim() || null,
    });
    return unwrapData(res);
  },

  async markInTransit(deliveryId) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/in-transit`);
    return unwrapData(res);
  },

  async markDelivered(deliveryId, { deliveryNotes } = {}) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/deliver`, {
      deliveryNotes: deliveryNotes?.trim() || null,
    });
    return unwrapData(res);
  },

  async verifyDelivery(deliveryId, { deliveryOtp, notes }) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/verify`, {
      deliveryOtp,
      notes: notes?.trim() || null,
    });
    return unwrapData(res);
  },

  async failDelivery(deliveryId, failureReason) {
    const res = await apiClient.post(`/deliveries/${deliveryId}/fail`, {
      failureReason: failureReason.trim(),
    });
    return unwrapData(res);
  },
};
