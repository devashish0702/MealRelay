const TONES = {
  neutral: 'bg-subtle text-ink-secondary border-line',
  lime: 'bg-limebrand-soft text-limebrand-deep border-limebrand/30',
  amber: 'bg-amberbrand-soft text-[#b45309] border-amberbrand/30',
  blue: 'bg-bluebrand-soft text-bluebrand border-bluebrand/25',
  danger: 'bg-dangerbrand-soft text-[#b91c1c] border-dangerbrand/25',
  obsidian: 'bg-ink text-white border-ink',
};

const STATUS_TONE_MAP = {
  VERIFIED: 'lime',
  AVAILABLE: 'lime',
  COMPLETED: 'lime',
  ACTIVE: 'lime',
  ACCEPTED: 'lime',

  PENDING: 'amber',
  PENDING_APPROVAL: 'amber',
  PENDING_ASSIGNMENT: 'amber',
  PARTIALLY_CLAIMED: 'amber',
  OFFLINE: 'neutral',

  ASSIGNED: 'blue',
  VOLUNTEER_ASSIGNED: 'blue',
  PICKED_UP: 'blue',
  IN_PROGRESS: 'blue',
  IN_TRANSIT: 'blue',
  DELIVERED: 'blue',
  FULLY_CLAIMED: 'blue',
  CLAIMED: 'blue',
  BUSY: 'amber',

  REJECTED: 'danger',
  EXPIRED: 'danger',
  CANCELLED: 'danger',
  FAILED: 'danger',
  RELEASED: 'neutral',
  SUSPENDED: 'danger',
};

export function Badge({ children, tone = 'neutral', className = '' }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold tracking-tight ${
        TONES[tone] || TONES.neutral
      } ${className}`}
    >
      {children}
    </span>
  );
}

export function StatusBadge({ status, className = '' }) {
  if (!status) return null;
  const label = String(status).replaceAll('_', ' ');
  const tone = STATUS_TONE_MAP[status] || 'neutral';
  return (
    <Badge tone={tone} className={className}>
      {label}
    </Badge>
  );
}
