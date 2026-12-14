import { apiClient, unwrapData } from './client';

export const notificationsApi = {
  async list({ unreadOnly = false, page = 0, size = 20 } = {}) {
    const res = await apiClient.get('/notifications', {
      params: { unreadOnly, page, size },
    });
    return unwrapData(res);
  },

  async unreadCount() {
    const res = await apiClient.get('/notifications/unread-count');
    return unwrapData(res);
  },

  async markAsRead(notificationId) {
    const res = await apiClient.patch(`/notifications/${notificationId}/read`);
    return unwrapData(res);
  },

  async markAllAsRead() {
    const res = await apiClient.patch('/notifications/read-all');
    return unwrapData(res);
  },
};
