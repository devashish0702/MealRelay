import { useCallback, useEffect, useState } from 'react';
import { Bell, CheckCheck } from 'lucide-react';
import { notificationsApi } from '../api/notificationsApi';
import { AppShell } from '../components/layout';
import {
  AlertBanner,
  Badge,
  Button,
  Card,
  EmptyState,
  Pagination,
  Spinner,
} from '../components/ui';
import { formatDateTime } from '../utils/formatters';

export function NotificationsPage() {
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [feedback, setFeedback] = useState(null);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [listData, countData] = await Promise.all([
        notificationsApi.list({ unreadOnly, page, size: 15 }),
        notificationsApi.unreadCount(),
      ]);
      setPageData(listData);
      setUnreadCount(countData?.unreadCount || 0);
    } catch (err) {
      setError(err.message || 'Unable to load notifications');
    } finally {
      setLoading(false);
    }
  }, [unreadOnly, page]);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  const handleMarkRead = async (id) => {
    setFeedback(null);
    try {
      await notificationsApi.markAsRead(id);
      await loadNotifications();
    } catch (err) {
      setError(err.message || 'Failed to mark notification as read');
    }
  };

  const handleMarkAllRead = async () => {
    setFeedback(null);
    try {
      const res = await notificationsApi.markAllAsRead();
      setFeedback(`Marked ${res?.markedCount ?? 0} notification(s) as read.`);
      await loadNotifications();
    } catch (err) {
      setError(err.message || 'Failed to mark all notifications as read');
    }
  };

  const items = pageData?.content || [];

  return (
    <AppShell
      title="Notifications"
      subtitle="Stay updated on claims, volunteer assignments, pickup/delivery status, and verifications."
      primaryAction={
        unreadCount > 0 ? (
          <Button
            variant="obsidian"
            size="sm"
            className="h-10 rounded-full px-4"
            iconLeft={<CheckCheck className="h-4 w-4" />}
            onClick={handleMarkAllRead}
          >
            Mark All Read ({unreadCount})
          </Button>
        ) : null
      }
    >
      {feedback && <AlertBanner tone="success" message={feedback} />}
      {error && <AlertBanner tone="danger" message={error} />}

      <Card>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3 border-b border-line pb-3">
          <div className="flex items-center gap-2">
            <Button
              variant={!unreadOnly ? 'obsidian' : 'secondary'}
              size="sm"
              onClick={() => {
                setUnreadOnly(false);
                setPage(0);
              }}
            >
              All History
            </Button>
            <Button
              variant={unreadOnly ? 'obsidian' : 'secondary'}
              size="sm"
              onClick={() => {
                setUnreadOnly(true);
                setPage(0);
              }}
            >
              Unread Only ({unreadCount})
            </Button>
          </div>
          <Badge tone={unreadCount > 0 ? 'amber' : 'lime'}>
            {unreadCount} unread
          </Badge>
        </div>

        {loading ? (
          <Spinner label="Loading notifications..." />
        ) : items.length === 0 ? (
          <EmptyState
            icon={<Bell className="h-6 w-6" />}
            title={unreadOnly ? 'No unread notifications' : 'No notifications yet'}
            description={
              unreadOnly
                ? 'You are all caught up!'
                : 'Notifications from your MealRelay rescue activity will appear here.'
            }
          />
        ) : (
          <>
            <div className="space-y-2.5">
              {items.map((item) => (
                <div
                  key={item.id}
                  className={`flex flex-wrap items-start justify-between gap-3 rounded-2xl border p-4 ${
                    item.isRead ? 'border-line bg-surface' : 'border-limebrand/35 bg-limebrand-soft/35'
                  }`}
                >
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="text-sm font-semibold text-ink">{item.title}</p>
                      <Badge tone={item.isRead ? 'neutral' : 'lime'}>
                        {item.isRead ? 'Read' : 'Unread'}
                      </Badge>
                    </div>
                    <p className="text-xs text-ink-secondary">{item.message}</p>
                    <p className="text-[11px] text-ink-muted">{formatDateTime(item.createdAt)}</p>
                  </div>

                  {!item.isRead && (
                    <Button variant="secondary" size="sm" onClick={() => handleMarkRead(item.id)}>
                      Mark as Read
                    </Button>
                  )}
                </div>
              ))}
            </div>

            <Pagination
              page={pageData?.page ?? 0}
              totalPages={pageData?.totalPages ?? 0}
              totalElements={pageData?.totalElements ?? 0}
              onPageChange={setPage}
            />
          </>
        )}
      </Card>
    </AppShell>
  );
}
