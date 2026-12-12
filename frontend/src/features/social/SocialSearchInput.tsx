import { Search, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { cn } from '@/shared/utils/cn';

export interface SocialSearchInputProps {
  value: string;
  onChange: (nextValue: string) => void;
  placeholder?: string;
  disabled?: boolean;
  className?: string;
}

/**
 * Search field using the curated transitions.dev `input-clear-dissolve` recipe
 * while preserving native input editing, caret behavior, and prefers-reduced-motion.
 */
export function SocialSearchInput({
  value,
  onChange,
  placeholder = 'Buscar criptoativo por ticker ou nome (ex.: POPCAT, DOGE, SUI)',
  disabled = false,
  className,
}: SocialSearchInputProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const clearTimerRef = useRef<number | null>(null);
  const [clearingText, setClearingText] = useState<string | null>(null);

  useEffect(() => {
    return () => {
      if (clearTimerRef.current !== null) {
        window.clearTimeout(clearTimerRef.current);
      }
    };
  }, []);

  const isClearing = clearingText !== null;

  function handleClear() {
    if (!value) {
      return;
    }

    const prefersReducedMotion =
      typeof window !== 'undefined' &&
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const previousText = value;
    onChange('');

    if (!prefersReducedMotion) {
      setClearingText(previousText);
      if (clearTimerRef.current !== null) {
        window.clearTimeout(clearTimerRef.current);
      }
      clearTimerRef.current = window.setTimeout(() => {
        setClearingText(null);
      }, 280);
    }

    inputRef.current?.focus({ preventScroll: true });
  }

  return (
    <div
      className={cn(
        't-clear flex min-h-[44px] w-full items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated transition-colors focus-within:border-action md:min-h-[40px]',
        isClearing && 'is-clearing',
        disabled && 'opacity-50',
        className,
      )}
    >
      <Search
        className="pointer-events-none ml-3 h-4 w-4 shrink-0 text-muted"
        strokeWidth={1.5}
        aria-hidden="true"
      />

      <label htmlFor="social-ranking-search" className="sr-only">
        Buscar criptoativo no ranking social
      </label>

      <input
        ref={inputRef}
        id="social-ranking-search"
        type="search"
        value={value}
        onChange={(event) => {
          if (isClearing) {
            setClearingText(null);
          }
          onChange(event.target.value);
        }}
        placeholder={placeholder}
        maxLength={60}
        disabled={disabled}
        autoComplete="off"
        spellCheck={false}
        className="h-full w-full bg-transparent py-2 pl-2.5 pr-11 text-[14px] text-ink placeholder:text-muted focus:outline-none disabled:cursor-not-allowed"
      />

      {isClearing ? (
        <>
          <div
            aria-hidden="true"
            className="t-clear-mirror pl-9 pr-11 text-[14px] text-muted transition-all duration-200 translate-y-2 opacity-0 blur-[2px]"
          >
            {clearingText}
          </div>
          <div
            aria-hidden="true"
            className="t-clear-placeholder pl-9 pr-11 text-[14px] text-muted transition-opacity duration-200 opacity-100"
          >
            {placeholder}
          </div>
        </>
      ) : null}

      <div aria-hidden="true" className="t-clear-glow" />

      {value.length > 0 && !disabled ? (
        <button
          type="button"
          onClick={handleClear}
          aria-label="Limpar busca"
          className="t-clear-btn absolute right-1 inline-flex h-9 w-9 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-surface hover:text-ink active:scale-95"
        >
          <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
        </button>
      ) : null}
    </div>
  );
}
