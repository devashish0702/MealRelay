import { Search, X } from 'lucide-react';

export function Input({
  label,
  id,
  error,
  hint,
  className = '',
  required = false,
  ...props
}) {
  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={id} className="block text-xs font-semibold text-ink">
          {label}
          {required && <span className="ml-0.5 text-dangerbrand">*</span>}
        </label>
      )}
      <input
        id={id}
        required={required}
        className={`h-10 w-full rounded-xl border bg-surface px-3.5 text-sm text-ink placeholder:text-ink-muted transition focus:outline-none focus:ring-2 ${
          error
            ? 'border-dangerbrand focus:ring-dangerbrand/20'
            : 'border-line-strong focus:border-ink focus:ring-ink/10'
        } ${className}`}
        {...props}
      />
      {error ? (
        <p className="text-xs font-medium text-dangerbrand">{error}</p>
      ) : (
        hint && <p className="text-xs text-ink-muted">{hint}</p>
      )}
    </div>
  );
}

export function Select({ label, id, error, children, required = false, className = '', ...props }) {
  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={id} className="block text-xs font-semibold text-ink">
          {label}
          {required && <span className="ml-0.5 text-dangerbrand">*</span>}
        </label>
      )}
      <select
        id={id}
        required={required}
        className={`h-10 w-full rounded-xl border bg-surface px-3 text-sm text-ink transition focus:outline-none focus:ring-2 ${
          error
            ? 'border-dangerbrand focus:ring-dangerbrand/20'
            : 'border-line-strong focus:border-ink focus:ring-ink/10'
        } ${className}`}
        {...props}
      >
        {children}
      </select>
      {error && <p className="text-xs font-medium text-dangerbrand">{error}</p>}
    </div>
  );
}

export function Textarea({ label, id, error, rows = 3, required = false, className = '', ...props }) {
  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={id} className="block text-xs font-semibold text-ink">
          {label}
          {required && <span className="ml-0.5 text-dangerbrand">*</span>}
        </label>
      )}
      <textarea
        id={id}
        rows={rows}
        required={required}
        className={`w-full rounded-xl border bg-surface p-3 text-sm text-ink placeholder:text-ink-muted transition focus:outline-none focus:ring-2 ${
          error
            ? 'border-dangerbrand focus:ring-dangerbrand/20'
            : 'border-line-strong focus:border-ink focus:ring-ink/10'
        } ${className}`}
        {...props}
      />
      {error && <p className="text-xs font-medium text-dangerbrand">{error}</p>}
    </div>
  );
}

export function SearchInput({ value, onChange, onClear, placeholder = 'Quick search...', className = '' }) {
  return (
    <div className={`relative flex items-center ${className}`}>
      <Search className="pointer-events-none absolute left-3.5 h-4 w-4 text-ink-muted" aria-hidden="true" />
      <input
        type="search"
        value={value}
        onChange={onChange}
        placeholder={placeholder}
        className="h-10 w-full rounded-xl border border-line bg-surface pl-10 pr-8 text-sm text-ink placeholder:text-ink-muted transition focus:border-line-strong focus:outline-none focus:ring-2 focus:ring-ink/5"
      />
      {value && onClear && (
        <button
          type="button"
          onClick={onClear}
          aria-label="Clear search"
          className="absolute right-2.5 rounded-full p-1 text-ink-muted hover:bg-subtle hover:text-ink"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      )}
    </div>
  );
}
