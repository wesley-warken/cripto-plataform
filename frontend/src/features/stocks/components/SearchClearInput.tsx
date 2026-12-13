import { Search, X } from 'lucide-react';
import { useState } from 'react';
import { cn } from '@/shared/utils/cn';

export interface SearchClearInputProps {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  ariaLabel: string;
  id?: string;
  className?: string;
  onSubmit?: () => void;
  onFocus?: () => void;
  onBlur?: () => void;
}

export function SearchClearInput({
  value,
  onChange,
  placeholder,
  ariaLabel,
  id,
  className,
  onSubmit,
  onFocus,
  onBlur,
}: SearchClearInputProps) {
  const [clearing, setClearing] = useState(false);

  const handleClear = () => {
    setClearing(true);
    onChange('');
    window.setTimeout(() => setClearing(false), 180);
  };

  return (
    <div
      className={cn(
        'relative flex min-h-[44px] items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 transition-colors focus-within:border-action md:min-h-[40px]',
        clearing && 'is-clearing',
        className,
      )}
    >
      <Search
        className="mr-2 h-4 w-4 shrink-0 text-muted"
        strokeWidth={1.5}
        aria-hidden="true"
      />
      <input
        id={id}
        type="search"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        onFocus={onFocus}
        onBlur={onBlur}
        onKeyDown={(event) => {
          if (event.key === 'Enter' && onSubmit) {
            event.preventDefault();
            onSubmit();
          }
        }}
        placeholder={placeholder}
        aria-label={ariaLabel}
        className="w-full min-w-0 bg-transparent text-[14px] text-ink placeholder:text-muted focus:outline-none"
      />
      {value.length > 0 ? (
        <button
          type="button"
          onClick={handleClear}
          aria-label="Limpar busca"
          className="ml-1.5 inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-surface hover:text-ink"
        >
          <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
        </button>
      ) : null}
    </div>
  );
}
