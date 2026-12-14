export function ProgressBar({ value = 0, max = 100, tone = 'lime', leftLabel, rightLabel, className = '' }) {
  const safeMax = max > 0 ? max : 100;
  const pct = Math.max(0, Math.min(100, Math.round((value / safeMax) * 100)));
  const fillClass =
    tone === 'amber' ? 'bg-amberbrand' : tone === 'blue' ? 'bg-bluebrand' : 'bg-limebrand';

  return (
    <div className={className}>
      <div className="h-2.5 w-full overflow-hidden rounded-full bg-subtle">
        <div
          className={`h-full rounded-full transition-all duration-300 ${fillClass}`}
          style={{ width: `${pct}%` }}
        />
      </div>
      {(leftLabel || rightLabel) && (
        <div className="mt-2 flex items-center justify-between text-xs font-medium text-ink-muted tabular-nums">
          <span>{leftLabel}</span>
          <span>{rightLabel}</span>
        </div>
      )}
    </div>
  );
}

export function SegmentedBar({ segments = [], className = '' }) {
  return (
    <div className={`flex h-6 w-full items-center gap-1 ${className}`}>
      {segments.map((seg, idx) => (
        <div
          key={seg.label || idx}
          title={seg.label ? `${seg.label}: ${seg.value}%` : undefined}
          className="h-full rounded-md transition-all"
          style={{
            width: `${Math.max(seg.value || 0, 6)}%`,
            backgroundColor: seg.color || '#84cc16',
          }}
        />
      ))}
    </div>
  );
}

export function SemiGauge({ percentage = 0, label = 'Completion rate', caption }) {
  const clamped = Math.max(0, Math.min(100, Number(percentage) || 0));
  const radius = 70;
  const circumference = Math.PI * radius;
  const offset = circumference - (clamped / 100) * circumference;

  return (
    <div className="flex flex-col items-center">
      <div className="relative h-[108px] w-[180px]">
        <svg viewBox="0 0 180 104" className="h-full w-full overflow-visible">
          <path
            d="M 20 90 A 70 70 0 0 1 160 90"
            fill="none"
            stroke="var(--bg-subtle)"
            strokeWidth="18"
            strokeLinecap="round"
          />
          <path
            d="M 20 90 A 70 70 0 0 1 160 90"
            fill="none"
            stroke="url(#mealrelayLimeArc)"
            strokeWidth="18"
            strokeLinecap="round"
            strokeDasharray={circumference}
            strokeDashoffset={offset}
            className="transition-all duration-500"
          />
          <defs>
            <linearGradient id="mealrelayLimeArc" x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="#bef264" />
              <stop offset="60%" stopColor="#84cc16" />
              <stop offset="100%" stopColor="#65a30d" />
            </linearGradient>
          </defs>
        </svg>
        <div className="absolute inset-x-0 bottom-1 text-center">
          <p className="text-2xl font-bold text-ink tabular-nums">{clamped}%</p>
          <p className="text-[11px] font-medium text-ink-muted">{label}</p>
        </div>
      </div>
      {caption && <p className="mt-2 text-center text-xs text-ink-muted">{caption}</p>}
    </div>
  );
}
