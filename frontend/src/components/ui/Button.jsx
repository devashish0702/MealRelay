import { Loader2 } from 'lucide-react';

const VARIANT_CLASSES = {
  obsidian: 'bg-ink text-white hover:bg-[#1f2937] focus-visible:ring-ink shadow-sm',
  lime: 'lime-highlight-gradient text-white hover:brightness-95 focus-visible:ring-limebrand-deep shadow-sm',
  blue: 'bg-bluebrand text-white hover:bg-[#1d4ed8] focus-visible:ring-bluebrand shadow-sm',
  secondary: 'bg-surface text-ink border border-line-strong hover:bg-subtle focus-visible:ring-ink',
  ghost: 'bg-transparent text-ink-secondary hover:bg-subtle hover:text-ink focus-visible:ring-ink',
  danger: 'bg-dangerbrand text-white hover:bg-[#dc2626] focus-visible:ring-dangerbrand shadow-sm',
};

const SIZE_CLASSES = {
  sm: 'h-8 px-3 text-xs rounded-lg gap-1.5',
  md: 'h-10 px-4 text-sm rounded-xl gap-2',
  lg: 'h-11 px-5 text-sm rounded-xl gap-2',
  pill: 'h-9 px-4 text-xs font-semibold rounded-full gap-1.5',
};

export function Button({
  children,
  variant = 'obsidian',
  size = 'md',
  type = 'button',
  loading = false,
  disabled = false,
  className = '',
  iconLeft = null,
  iconRight = null,
  ...props
}) {
  const isDisabled = disabled || loading;

  return (
    <button
      type={type}
      disabled={isDisabled}
      className={`inline-flex items-center justify-center font-medium transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:opacity-55 disabled:cursor-not-allowed ${
        VARIANT_CLASSES[variant] || VARIANT_CLASSES.obsidian
      } ${SIZE_CLASSES[size] || SIZE_CLASSES.md} ${className}`}
      {...props}
    >
      {loading ? <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" /> : iconLeft}
      <span>{children}</span>
      {!loading && iconRight}
    </button>
  );
}
