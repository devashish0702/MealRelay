import { ArrowDownRight, ArrowUpRight } from 'lucide-react';
import { Card } from './Card';

export function StatCard({
  label,
  value,
  subtitle,
  deltaText,
  deltaTone = 'positive',
  icon = null,
  footer = null,
  className = '',
}) {
  const deltaColor =
    deltaTone === 'warning'
      ? 'text-amberbrand'
      : deltaTone === 'danger'
        ? 'text-dangerbrand'
        : 'text-limebrand-deep';

  return (
    <Card className={`flex flex-col justify-between gap-3 ${className}`}>
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium text-ink-muted">{label}</p>
          <p className="mt-1.5 text-[28px] font-bold leading-tight tracking-tight text-ink tabular-nums">
            {value}
          </p>
          {subtitle && <p className="mt-0.5 text-xs text-ink-muted">{subtitle}</p>}
        </div>
        {icon && (
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-subtle text-ink">
            {icon}
          </div>
        )}
      </div>

      {deltaText && (
        <div className={`flex items-center gap-1 text-xs font-semibold ${deltaColor}`}>
          {deltaTone === 'danger' || deltaTone === 'warning' ? (
            <ArrowDownRight className="h-3.5 w-3.5" aria-hidden="true" />
          ) : (
            <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
          )}
          <span>{deltaText}</span>
        </div>
      )}

      {footer}
    </Card>
  );
}
