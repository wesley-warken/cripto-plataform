import {
  Filter,
  LineChart,
  Maximize2,
  Minimize2,
  RotateCcw,
  Search,
  Star,
  X,
} from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import Counter from '@/shared/components/reactbits/Counter';
import { cn } from '@/shared/utils/cn';
import {
  FILTER_OPERATOR_LABELS,
  VIEW_FILTER_FIELDS,
  type RadarFilterCondition,
  type RadarViewId,
} from '../api/radarTypes';

export interface RadarFilterToolbarProps {
  activeView: RadarViewId;
  search: string;
  onSearchChange: (nextValue: string) => void;
  favoritesOnly: boolean;
  onFavoritesOnlyChange: (nextValue: boolean) => void;
  excludeStablecoins: boolean;
  onExcludeStablecoinsChange: (nextValue: boolean) => void;
  onlyTriggered?: boolean;
  onOnlyTriggeredChange?: (nextValue: boolean) => void;
  conditions: RadarFilterCondition[];
  onOpenFilterModal: () => void;
  onRemoveCondition: (id: string) => void;
  onClearAllFilters: () => void;
  totalElements: number;
  quickSymbols: ReadonlyArray<{ symbol: string; name: string }>;
  onQuickOpenChart: (symbol: string) => void;
  isFullscreen: boolean;
  onToggleFullscreen: () => void;
  filterButtonRef?: React.RefObject<HTMLButtonElement | null>;
}

function formatConditionChip(condition: RadarFilterCondition, viewId: RadarViewId): string {
  const fields = VIEW_FILTER_FIELDS[viewId];
  const fieldMeta = fields.find((f) => f.field === condition.field);
  const fieldLabel = fieldMeta?.label ?? condition.field;
  const opLabel = FILTER_OPERATOR_LABELS[condition.operator] ?? condition.operator;

  if (Array.isArray(condition.value)) {
    const labels = condition.value.map(
      (val) => fieldMeta?.allowedValues?.find((opt) => opt.value === val)?.label ?? val,
    );
    return `${fieldLabel} ${opLabel} [${labels.join(', ')}]`;
  }

  const mappedVal =
    fieldMeta?.allowedValues?.find((opt) => opt.value === String(condition.value))?.label ??
    String(condition.value);
  return `${fieldLabel} ${opLabel} ${mappedVal}`;
}

export function RadarFilterToolbar({
  activeView,
  search,
  onSearchChange,
  favoritesOnly,
  onFavoritesOnlyChange,
  excludeStablecoins,
  onExcludeStablecoinsChange,
  onlyTriggered = true,
  onOnlyTriggeredChange,
  conditions,
  onOpenFilterModal,
  onRemoveCondition,
  onClearAllFilters,
  totalElements,
  quickSymbols,
  onQuickOpenChart,
  isFullscreen,
  onToggleFullscreen,
  filterButtonRef,
}: RadarFilterToolbarProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const clearTimerRef = useRef<number | null>(null);
  const [clearingText, setClearingText] = useState<string | null>(null);
  const [selectedQuickSymbol, setSelectedQuickSymbol] = useState<string>('');

  useEffect(() => {
    return () => {
      if (clearTimerRef.current !== null) {
        window.clearTimeout(clearTimerRef.current);
      }
    };
  }, []);

  const isClearing = clearingText !== null;
  const activeFilterCount = conditions.length;

  function handleClearSearch() {
    if (!search) {
      return;
    }
    const prefersReducedMotion =
      typeof window !== 'undefined' &&
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const previous = search;
    onSearchChange('');

    if (!prefersReducedMotion) {
      setClearingText(previous);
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
    <div className="panel-surface space-y-3 p-4">
      <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
        {/* Search with input-clear-dissolve */}
        <div className="flex flex-1 flex-wrap items-center gap-2.5">
          <div
            className={cn(
              't-clear flex min-h-[44px] w-full items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated transition-colors focus-within:border-action sm:max-w-[320px] md:min-h-[40px]',
              isClearing && 'is-clearing',
            )}
          >
            <Search
              className="pointer-events-none ml-3 h-4 w-4 shrink-0 text-muted"
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <label htmlFor="radar-asset-search" className="sr-only">
              Buscar criptoativo por ticker ou nome
            </label>
            <input
              ref={inputRef}
              id="radar-asset-search"
              type="search"
              value={search}
              onChange={(event) => {
                if (isClearing) {
                  setClearingText(null);
                }
                onSearchChange(event.target.value);
              }}
              placeholder="Buscar por ticker ou nome (ex.: BTC, SOL)"
              maxLength={40}
              autoComplete="off"
              spellCheck={false}
              className="h-full w-full bg-transparent py-2 pl-2.5 pr-11 text-[14px] text-ink placeholder:text-muted focus:outline-none"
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
                  Buscar por ticker ou nome (ex.: BTC, SOL)
                </div>
              </>
            ) : null}
            <div aria-hidden="true" className="t-clear-glow" />
            {search.length > 0 ? (
              <button
                type="button"
                onClick={handleClearSearch}
                aria-label="Limpar busca"
                className="absolute right-1 inline-flex h-9 w-9 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-surface hover:text-ink active:scale-95"
              >
                <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              </button>
            ) : null}
          </div>

          {/* Quick crypto selector -> opens QuickChartModal in 1 click */}
          <div className="flex min-h-[44px] items-center gap-2 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 md:min-h-[40px]">
            <LineChart className="h-4 w-4 shrink-0 text-muted" strokeWidth={1.5} aria-hidden="true" />
            <label htmlFor="radar-quick-crypto" className="sr-only">
              Selecione uma crypto para abrir o gráfico rápido
            </label>
            <select
              id="radar-quick-crypto"
              value={selectedQuickSymbol}
              onChange={(event) => {
                const chosen = event.target.value;
                setSelectedQuickSymbol('');
                if (chosen) {
                  onQuickOpenChart(chosen);
                }
              }}
              className="bg-transparent py-1.5 pr-2 text-[13px] font-medium text-ink focus:outline-none"
            >
              <option value="" className="bg-elevated text-ink">
                Selecione uma crypto
              </option>
              {quickSymbols.map((asset) => (
                <option key={asset.symbol} value={asset.symbol} className="bg-elevated text-ink">
                  {asset.symbol} — {asset.name}
                </option>
              ))}
            </select>
          </div>
        </div>

        {/* Toggles + Composable Filter Modal Button + Fullscreen */}
        <div className="flex flex-wrap items-center gap-2.5">
          {/* Apenas Favoritos toggle */}
          <button
            type="button"
            role="switch"
            aria-checked={favoritesOnly}
            onClick={() => onFavoritesOnlyChange(!favoritesOnly)}
            className={cn(
              'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors md:min-h-[40px]',
              favoritesOnly
                ? 'border-warn/50 bg-elevated text-warn'
                : 'border-line-strong bg-elevated text-ink hover:border-action',
            )}
          >
            <Star
              className={cn('h-4 w-4', favoritesOnly ? 'fill-warn text-warn' : 'text-muted')}
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span>Apenas Favoritos</span>
            <span
              className={cn(
                't-toggle relative inline-flex h-5 w-9 shrink-0 items-center rounded-[var(--radius-pill)] p-0.5',
                favoritesOnly ? 'bg-warn' : 'bg-surface border border-line-strong',
              )}
              data-on={favoritesOnly ? 'true' : 'false'}
              aria-hidden="true"
            >
              <span className="t-toggle-thumb h-3.5 w-3.5 rounded-[var(--radius-pill)] bg-ink" />
            </span>
          </button>

          {/* Excluir Stablecoins toggle */}
          <button
            type="button"
            role="switch"
            aria-checked={excludeStablecoins}
            onClick={() => onExcludeStablecoinsChange(!excludeStablecoins)}
            className={cn(
              'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors md:min-h-[40px]',
              excludeStablecoins
                ? 'border-action bg-action-tint text-action-strong'
                : 'border-line-strong bg-elevated text-ink hover:border-action',
            )}
          >
            <span>Excluir Stablecoins</span>
            <span
              className={cn(
                't-toggle relative inline-flex h-5 w-9 shrink-0 items-center rounded-[var(--radius-pill)] p-0.5',
                excludeStablecoins ? 'bg-action-strong' : 'bg-surface border border-line-strong',
              )}
              data-on={excludeStablecoins ? 'true' : 'false'}
              aria-hidden="true"
            >
              <span className="t-toggle-thumb h-3.5 w-3.5 rounded-[var(--radius-pill)] bg-ink" />
            </span>
          </button>

          {/* Attention Volume onlyTriggered toggle */}
          {activeView === 'attention-volume' && onOnlyTriggeredChange ? (
            <button
              type="button"
              role="switch"
              aria-checked={onlyTriggered}
              onClick={() => onOnlyTriggeredChange(!onlyTriggered)}
              className={cn(
                'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors md:min-h-[40px]',
                onlyTriggered
                  ? 'border-warn/50 bg-elevated text-warn'
                  : 'border-line-strong bg-elevated text-ink hover:border-action',
              )}
            >
              <span>Somente &gt;= 2x</span>
            </button>
          ) : null}

          {/* Composable AND Filter Modal Trigger */}
          <button
            ref={filterButtonRef}
            type="button"
            onClick={onOpenFilterModal}
            className={cn(
              'btn',
              activeFilterCount > 0 ? 'btn--primary' : 'btn--secondary',
            )}
            aria-label={
              activeFilterCount > 0
                ? `Filtro (${activeFilterCount} ativos)`
                : 'Filtro'
            }
          >
            <Filter className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
            <span>Filtro</span>
            {activeFilterCount > 0 ? (
              <span
                data-testid="active-filter-count"
                className="inline-flex min-w-[22px] items-center justify-center rounded-[var(--radius-control)] bg-canvas/25 px-1.5 py-0.5 font-mono text-[13px] font-semibold"
              >
                <Counter
                  value={activeFilterCount}
                  fontSize={13}
                  fontWeight={600}
                  intro={false}
                  motionBlur={false}
                />
              </span>
            ) : null}
          </button>

          {/* Fullscreen toggle */}
          <button
            type="button"
            onClick={onToggleFullscreen}
            className="btn btn--secondary px-3"
            aria-label={isFullscreen ? 'Sair da tela cheia' : 'Tela cheia'}
          >
            {isFullscreen ? (
              <Minimize2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            ) : (
              <Maximize2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            )}
            <span className="hidden sm:inline">{isFullscreen ? 'Sair' : 'Tela cheia'}</span>
          </button>
        </div>
      </div>

      {/* Active filter chips (flex-wrap, never clipped) + matched assets counter */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3">
        <div className="flex flex-wrap items-center gap-2" aria-label="Filtros ativos">
          {conditions.length > 0 ? (
            <>
              {conditions.map((condition, index) => (
                <div key={condition.id} className="inline-flex items-center gap-1.5">
                  {index > 0 ? (
                    <span className="font-mono text-[13px] font-semibold text-action-strong">
                      E
                    </span>
                  ) : null}
                  <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-action/40 bg-action-tint px-2.5 py-1 text-[13px] font-medium text-action-strong">
                    <span>{formatConditionChip(condition, activeView)}</span>
                    <button
                      type="button"
                      onClick={() => onRemoveCondition(condition.id)}
                      aria-label={`Remover condição ${formatConditionChip(condition, activeView)}`}
                      className="inline-flex h-5 w-5 items-center justify-center rounded-[var(--radius-control)] text-action-strong hover:bg-surface/40"
                    >
                      <X className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                    </button>
                  </span>
                </div>
              ))}
              <button
                type="button"
                onClick={onClearAllFilters}
                className="inline-flex min-h-[32px] items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 py-1 text-[13px] font-medium text-muted transition-colors hover:border-action hover:text-ink"
              >
                <RotateCcw className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                <span>Limpar filtros</span>
              </button>
            </>
          ) : (
            <span className="text-[13px] text-muted">
              Lógica combinável E (AND): clique em Filtro para empilhar condições técnicas.
            </span>
          )}
        </div>

        <div className="inline-flex items-center gap-1.5 text-[13px] text-muted">
          <span className="tabular-nums-mono font-semibold text-ink">
            <Counter
              value={totalElements}
              fontSize={13}
              fontWeight={600}
              intro={false}
              motionBlur={false}
            />
          </span>
          <span>{totalElements === 1 ? 'ativo encontrado' : 'ativos encontrados'}</span>
        </div>
      </div>
    </div>
  );
}
