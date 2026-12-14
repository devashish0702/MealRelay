export function Card({
  children,
  variant = 'default',
  padding = 'p-5',
  className = '',
  ...props
}) {
  const base =
    variant === 'highlight'
      ? 'lime-highlight-gradient text-white shadow-card border border-transparent'
      : 'bg-surface text-ink border border-line shadow-card';

  return (
    <section className={`rounded-2xl ${base} ${padding} ${className}`} {...props}>
      {children}
    </section>
  );
}

export function CardHeader({ title, subtitle, action = null, className = '' }) {
  return (
    <div className={`flex items-start justify-between gap-3 ${className}`}>
      <div className="min-w-0">
        {title && <h3 className="text-[15px] font-semibold leading-snug text-ink truncate">{title}</h3>}
        {subtitle && <p className="mt-0.5 text-xs font-medium text-ink-muted">{subtitle}</p>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  );
}
