import { RefreshCw, RotateCcw, SearchX } from 'lucide-react';
import type { NewsCategory } from '@/shared/api/types';
import { getNewsCategoryLabel } from './newsCategories';

export interface EmptyNewsStateProps {
  hasActiveFilters: boolean;
  query: string;
  symbol: string;
  category?: NewsCategory;
  onClearFilters: () => void;
  onRefresh?: () => void;
  isRefreshing?: boolean;
}

export function EmptyNewsState({
  hasActiveFilters,
  query,
  symbol,
  category,
  onClearFilters,
  onRefresh,
  isRefreshing = false,
}: EmptyNewsStateProps) {
  const criteria: string[] = [];
  if (query.trim()) {
    criteria.push(`busca "${query.trim()}"`);
  }
  if (symbol.trim()) {
    criteria.push(`ativo ${symbol.trim().toUpperCase()}`);
  }
  if (category) {
    criteria.push(`categoria ${getNewsCategoryLabel(category)}`);
  }

  return (
    <section
      aria-label="Estado vazio de notícias"
      className="panel-surface flex flex-col items-start gap-4 p-6 sm:p-8"
    >
      <div className="flex h-11 w-11 items-center justify-center rounded-[var(--radius-control)] border border-line bg-elevated text-muted">
        <SearchX className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
      </div>

      <div className="space-y-1.5">
        <h2 className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink">
          {hasActiveFilters
            ? 'Nenhuma notícia encontrada para os filtros aplicados'
            : 'Nenhuma notícia disponível no momento'}
        </h2>
        <p className="m-0 max-w-[65ch] text-[15px] leading-[1.55] text-muted">
          {hasActiveFilters
            ? `Não localizamos publicações recentes para ${criteria.join(', ')}. Ajuste o termo pesquisado ou limpe os filtros para restaurar o feed completo de mercado.`
            : 'O feed unificado de notícias macro e cripto ainda não recebeu publicações neste ciclo. Você pode solicitar uma atualização manual agora.'}
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3 pt-1">
        {hasActiveFilters ? (
          <button type="button" onClick={onClearFilters} className="btn btn--primary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        ) : null}

        {onRefresh ? (
          <button
            type="button"
            onClick={onRefresh}
            disabled={isRefreshing}
            className={hasActiveFilters ? 'btn btn--secondary' : 'btn btn--primary'}
          >
            <RefreshCw
              className={`h-4 w-4 ${isRefreshing ? 'animate-spin' : ''}`}
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span>{isRefreshing ? 'Atualizando feed' : 'Atualizar notícias'}</span>
          </button>
        ) : null}
      </div>
    </section>
  );
}
