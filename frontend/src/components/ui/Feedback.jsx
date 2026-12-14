import { AlertCircle, CheckCircle2, ChevronLeft, ChevronRight, Info, Loader2 } from 'lucide-react';
import { Button } from './Button';

export function EmptyState({ icon, title, description, action = null, className = '' }) {
  return (
    <div
      className={`flex flex-col items-center justify-center rounded-2xl border border-dashed border-line-strong bg-surface px-6 py-12 text-center ${className}`}
    >
      {icon && (
        <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-subtle text-ink-secondary">
          {icon}
        </div>
      )}
      <h4 className="text-sm font-semibold text-ink">{title}</h4>
      {description && <p className="mt-1 max-w-md text-xs text-ink-muted">{description}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function AlertBanner({ tone = 'info', title, message, className = '' }) {
  const styles = {
    info: { box: 'bg-bluebrand-soft border-bluebrand/25 text-ink', Icon: Info, iconColor: 'text-bluebrand' },
    success: {
      box: 'bg-limebrand-soft border-limebrand/30 text-ink',
      Icon: CheckCircle2,
      iconColor: 'text-limebrand-deep',
    },
    warning: { box: 'bg-amberbrand-soft border-amberbrand/30 text-ink', Icon: AlertCircle, iconColor: 'text-amberbrand' },
    danger: {
      box: 'bg-dangerbrand-soft border-dangerbrand/30 text-[#991b1b]',
      Icon: AlertCircle,
      iconColor: 'text-dangerbrand',
    },
  }[tone] || { box: 'bg-subtle border-line text-ink', Icon: Info, iconColor: 'text-ink' };

  const { Icon } = styles;
  return (
    <div className={`flex items-start gap-2.5 rounded-xl border px-3.5 py-3 text-xs ${styles.box} ${className}`}>
      <Icon className={`mt-0.5 h-4 w-4 shrink-0 ${styles.iconColor}`} aria-hidden="true" />
      <div className="min-w-0">
        {title && <p className="font-semibold">{title}</p>}
        {message && <p className={title ? 'mt-0.5 opacity-90' : 'font-medium'}>{message}</p>}
      </div>
    </div>
  );
}

export function Spinner({ label = 'Loading...' }) {
  return (
    <div className="flex items-center justify-center gap-2 py-8 text-xs font-medium text-ink-muted">
      <Loader2 className="h-4 w-4 animate-spin text-ink" />
      <span>{label}</span>
    </div>
  );
}

export function Pagination({ page = 0, totalPages = 0, totalElements = 0, onPageChange }) {
  if (totalPages <= 1) return null;

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4 text-xs text-ink-muted">
      <span className="tabular-nums">
        Page {page + 1} of {totalPages} ({totalElements} total)
      </span>
      <div className="flex items-center gap-2">
        <Button
          variant="secondary"
          size="sm"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
          iconLeft={<ChevronLeft className="h-3.5 w-3.5" />}
        >
          Previous
        </Button>
        <Button
          variant="secondary"
          size="sm"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
          iconRight={<ChevronRight className="h-3.5 w-3.5" />}
        >
          Next
        </Button>
      </div>
    </div>
  );
}
