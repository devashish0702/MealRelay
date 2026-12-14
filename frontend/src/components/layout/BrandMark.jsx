export function BrandMark({ size = 'md', showText = true }) {
  const iconBox = size === 'sm' ? 'h-6 w-6 rounded-lg' : 'h-7 w-7 rounded-xl';
  const dot = size === 'sm' ? 'h-1.5 w-1.5' : 'h-2 w-2';
  const textSize = size === 'sm' ? 'text-base' : 'text-lg';

  return (
    <span className="inline-flex items-center gap-2.5 select-none">
      <span
        className={`inline-grid grid-cols-2 gap-1 border border-line bg-surface p-1.5 shadow-card ${iconBox}`}
        aria-hidden="true"
      >
        <span className={`${dot} rounded-full bg-limebrand`} />
        <span className={`${dot} rounded-full bg-ink`} />
        <span className={`${dot} rounded-full bg-ink`} />
        <span className={`${dot} rounded-full bg-ink`} />
      </span>
      {showText && (
        <span className={`font-bold tracking-tight text-ink ${textSize}`}>MealRelay</span>
      )}
    </span>
  );
}
