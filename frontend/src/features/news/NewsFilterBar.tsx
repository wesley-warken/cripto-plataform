import { Filter, Hash, RotateCcw, Search, X } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import type { NewsCategory } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';
import { NEWS_CATEGORY_OPTIONS } from './newsCategories';

export interface NewsFilterBarProps {
  query: string;
  symbol: string;
  category?: NewsCategory;
  totalElements?: number;
  hasActiveFilters: boolean;
  hideClearAction?: boolean;
  isFetching?: boolean;
  onQueryChange: (value: string) => void;
  onSymbolChange: (value: string) => void;
  onCategoryChange: (category: NewsCategory | undefined) => void;
  onClearFilters: () => void;
  onSubmitSearch?: () => void;
}

const SEARCH_PLACEHOLDER = 'Buscar por ativo ou tema (ex.: Bitcoin, Nvidia, Inflação)';

export function NewsFilterBar({
  query,
  symbol,
  category,
  totalElements,
  hasActiveFilters,
  hideClearAction = false,
  isFetching = false,
  onQueryChange,
  onSymbolChange,
  onCategoryChange,
  onClearFilters,
  onSubmitSearch,
}: NewsFilterBarProps) {
  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const clearTimerRef = useRef<number | null>(null);
  const [isClearingQuery, setIsClearingQuery] = useState(false);
  const [dissolvingText, setDissolvingText] = useState('');

  useEffect(() => {
    return () => {
      if (clearTimerRef.current !== null) {
        window.clearTimeout(clearTimerRef.current);
      }
    };
  }, []);

  const handleClearQuery = () => {
    if (!query) {
      return;
    }

    const reducedMotion =
      typeof window !== 'undefined' &&
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    if (reducedMotion) {
      onQueryChange('');
      searchInputRef.current?.focus();
      return;
    }

    setDissolvingText(query);
    setIsClearingQuery(true);
    onQueryChange('');

    if (clearTimerRef.current !== null) {
      window.clearTimeout(clearTimerRef.current);
    }

    clearTimerRef.current = window.setTimeout(() => {
      setIsClearingQuery(false);
      setDissolvingText('');
      clearTimerRef.current = null;
    }, 320);

    searchInputRef.current?.focus();
  };

  const handleFormSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    onSubmitSearch?.();
  };

  const hasQueryValue = query.length > 0;
  const mirrorText = (isClearingQuery ? dissolvingText : query).replace(/ /g, '\u00a0');

  return (
    <form
      onSubmit={handleFormSubmit}
      aria-label="Filtros da central de notícias"
      className="panel-surface space-y-4 p-4 sm:p-5"
    >
      <div className="grid grid-cols-1 gap-3 lg:grid-cols-[minmax(0,1fr)_220px_auto]">
        {/* Search input using curated transitions.dev input-clear-dissolve recipe */}
        <div className="space-y-1.5">
          <label
            htmlFor="news-search-input"
            className="block text-[13px] font-medium text-muted"
          >
            Pesquisar notícias
          </label>
          <div
            className={cn(
              't-clear flex h-11 items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated transition-colors focus-within:border-action md:h-10',
              hasQueryValue && 'has-value',
              isClearingQuery && 'is-clearing',
            )}
          >
            <Search
              className="pointer-events-none absolute left-3 z-[4] h-4 w-4 text-muted"
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <input
              ref={searchInputRef}
              id="news-search-input"
              type="text"
              value={query}
              maxLength={80}
              autoComplete="off"
              onChange={(event) => {
                if (isClearingQuery) {
                  setIsClearingQuery(false);
                  setDissolvingText('');
                }
                onQueryChange(event.target.value);
              }}
              placeholder=""
              aria-label="Pesquisar notícias por ativo ou tema"
              className="h-full w-full bg-transparent pr-10 pl-9 text-[14px] text-ink outline-none"
            />
            <div
              className={cn(
                't-clear-mirror pr-10 pl-9 text-[14px] text-ink transition-all duration-300',
                isClearingQuery && 'translate-y-2 opacity-0 blur-[2px]',
              )}
              aria-hidden="true"
            >
              {mirrorText}
            </div>
            <div
              className="t-clear-placeholder pr-10 pl-9 text-[14px] text-muted"
              aria-hidden="true"
            >
              {SEARCH_PLACEHOLDER}
            </div>
            <div className="t-clear-glow" aria-hidden="true" />
            {hasQueryValue ? (
              <button
                type="button"
                onClick={handleClearQuery}
                aria-label="Limpar busca de notícias"
                className="t-clear-btn absolute right-1.5 z-[4] inline-flex h-8 w-8 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-surface hover:text-ink"
              >
                <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              </button>
            ) : null}
          </div>
        </div>

        {/* Exact ticker filter matching OpenAPI symbol query parameter */}
        <div className="space-y-1.5">
          <label
            htmlFor="news-symbol-input"
            className="block text-[13px] font-medium text-muted"
          >
            Ticker citado
          </label>
          <div className="relative flex h-11 items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated transition-colors focus-within:border-action md:h-10">
            <Hash
              className="pointer-events-none absolute left-3 h-4 w-4 text-muted"
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <input
              id="news-symbol-input"
              type="text"
              value={symbol}
              maxLength={24}
              autoComplete="off"
              onChange={(event) => onSymbolChange(event.target.value.toUpperCase())}
              placeholder="BTC, NVDA, PETR4"
              aria-label="Filtrar por ticker citado"
              className="h-full w-full bg-transparent pr-9 pl-9 font-mono text-[14px] text-ink placeholder:font-sans placeholder:text-muted outline-none"
            />
            {symbol.length > 0 ? (
              <button
                type="button"
                onClick={() => onSymbolChange('')}
                aria-label="Limpar filtro de ticker"
                className="absolute right-1.5 inline-flex h-8 w-8 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-surface hover:text-ink"
              >
                <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              </button>
            ) : null}
          </div>
        </div>

        {/* Clear filters action */}
        {!hideClearAction ? (
          <div className="flex items-end">
            <button
              type="button"
              onClick={onClearFilters}
              disabled={!hasActiveFilters}
              className="btn btn--secondary w-full lg:w-auto"
            >
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          </div>
        ) : null}
      </div>

      {/* Category chips using flex-wrap (never overflow: hidden) */}
      <div className="flex flex-col gap-3 border-t border-line pt-3 sm:flex-row sm:items-center sm:justify-between">
        <div
          role="group"
          aria-label="Filtrar por categoria temática"
          className="flex flex-wrap items-center gap-2"
        >
          <span className="inline-flex items-center gap-1.5 pr-1 text-[13px] font-medium text-muted">
            <Filter className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
            <span>Tema</span>
          </span>

          <button
            type="button"
            aria-pressed={category === undefined}
            onClick={() => onCategoryChange(undefined)}
            className={cn(
              'inline-flex min-h-[40px] items-center rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors md:min-h-[34px]',
              category === undefined
                ? 'border-action bg-action-tint text-action-strong'
                : 'border-line bg-elevated text-muted hover:border-line-strong hover:text-ink',
            )}
          >
            Todas
          </button>

          {NEWS_CATEGORY_OPTIONS.map((option) => {
            const active = category === option.value;
            return (
              <button
                key={option.value}
                type="button"
                aria-pressed={active}
                onClick={() => onCategoryChange(active ? undefined : option.value)}
                className={cn(
                  'inline-flex min-h-[40px] items-center rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors md:min-h-[34px]',
                  active
                    ? 'border-action bg-action-tint text-action-strong'
                    : 'border-line bg-elevated text-muted hover:border-line-strong hover:text-ink',
                )}
              >
                {option.label}
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2 text-[13px] text-muted">
          {typeof totalElements === 'number' ? (
            <span className="tabular-nums-mono">
              {totalElements} {totalElements === 1 ? 'publicação' : 'publicações'}
            </span>
          ) : null}
          {isFetching ? <span aria-live="polite">· Atualizando</span> : null}
        </div>
      </div>
    </form>
  );
}
