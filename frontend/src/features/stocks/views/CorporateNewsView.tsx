import { ChevronLeft, ChevronRight, Newspaper, RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import { useStocksNewsQuery } from '../api/stocksQueries';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { SearchClearInput } from '../components/SearchClearInput';
import { buildStockDetailRoute, formatIsoTimeBrt } from '../components/stocksFormatters';

export function CorporateNewsView() {
  const { currency } = useCurrency();
  const [search, setSearch] = useState('');
  const [tickerFilter, setTickerFilter] = useState('');
  const [page, setPage] = useState(0);

  const query = useStocksNewsQuery({
    q: search.trim() || undefined,
    ticker: tickerFilter.trim().toUpperCase() || undefined,
    page,
    size: 25,
  });

  const handleClear = () => {
    setSearch('');
    setTickerFilter('');
    setPage(0);
  };

  const items = query.data?.items ?? [];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Notícias Corporativas EUA (Finnhub / SEC 8-K)"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-end gap-3 p-4">
        <div className="min-w-[240px] flex-1">
          <label htmlFor="corp-news-search" className="mb-1 block text-[13px] font-medium text-muted">
            Buscar notícia corporativa
          </label>
          <SearchClearInput
            id="corp-news-search"
            value={search}
            onChange={(val) => {
              setSearch(val);
              setPage(0);
            }}
            placeholder="Ex.: Nvidia, SEC 8-K, guidance"
            ariaLabel="Buscar notícias corporativas EUA"
          />
        </div>

        <div className="w-[180px]">
          <label htmlFor="corp-news-ticker" className="mb-1 block text-[13px] font-medium text-muted">
            Filtrar por ticker
          </label>
          <SearchClearInput
            id="corp-news-ticker"
            value={tickerFilter}
            onChange={(val) => {
              setTickerFilter(val.toUpperCase());
              setPage(0);
            }}
            placeholder="Ex.: NVDA"
            ariaLabel="Filtrar notícias por ticker"
          />
        </div>

        {search || tickerFilter ? (
          <button type="button" onClick={handleClear} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        ) : null}
      </div>

      {query.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(query.error)} />
      ) : query.isLoading ? (
        <div className="t-skel space-y-3" aria-busy="true">
          {Array.from({ length: 5 }).map((_, idx) => (
            <div key={`news-skel-${idx}`} className="panel-surface h-[108px] p-4">
              <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
            </div>
          ))}
        </div>
      ) : items.length === 0 ? (
        <div className="panel-surface flex flex-col items-center justify-center gap-3 p-10 text-center">
          <Newspaper className="h-6 w-6 text-muted" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 text-[14px] text-muted">
            Nenhuma notícia corporativa encontrada para os filtros aplicados.
          </p>
          <button type="button" onClick={handleClear} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item) => {
            const published = formatIsoTimeBrt(item.publishedAtUtc);
            return (
              <article
                key={item.id}
                className="panel-surface space-y-2.5 p-4 transition-colors hover:border-line-strong"
              >
                <div className="flex flex-wrap items-center justify-between gap-2 text-[13px] text-muted">
                  <span className="font-medium text-ink">{item.sourceName}</span>
                  <time
                    dateTime={published.isoUtc}
                    title={published.isoUtc ? `UTC: ${published.isoUtc}` : undefined}
                    className="tabular-nums-mono"
                  >
                    {published.dateTime}
                  </time>
                </div>

                <div>
                  <SafeExternalLink
                    href={item.externalUrl}
                    showExternalHint
                    externalLabel="Fonte externa"
                    className="text-[15px] font-semibold leading-snug"
                  >
                    {item.title}
                  </SafeExternalLink>
                </div>

                {item.summary ? (
                  <p className="m-0 max-w-[75ch] text-[14px] leading-relaxed text-muted">
                    {item.summary}
                  </p>
                ) : null}

                {item.relatedTickers.length > 0 ? (
                  <div className="flex flex-wrap items-center gap-2 pt-1">
                    {item.relatedTickers.map((ticker) => (
                      <Link
                        key={`${item.id}-${ticker}`}
                        to={buildStockDetailRoute(ticker, currency)}
                        className="tabular-nums-mono inline-flex min-h-[32px] items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] font-medium text-ink no-underline transition-colors hover:border-action hover:text-action-strong"
                      >
                        {ticker}
                      </Link>
                    ))}
                  </div>
                ) : null}
              </article>
            );
          })}

          {query.data && query.data.totalPages > 1 ? (
            <div className="panel-surface flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-[13px] text-muted">
              <span className="tabular-nums-mono">
                Página {query.data.page + 1} de {query.data.totalPages} · {query.data.totalElements} notícias
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  disabled={query.data.page <= 0}
                  className="btn btn--secondary min-h-[36px] px-3"
                >
                  <ChevronLeft className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                  <span>Anterior</span>
                </button>
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.min((query.data?.totalPages ?? 1) - 1, p + 1))}
                  disabled={query.data.page + 1 >= query.data.totalPages}
                  className="btn btn--secondary min-h-[36px] px-3"
                >
                  <span>Próxima</span>
                  <ChevronRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                </button>
              </div>
            </div>
          ) : null}
        </div>
      )}
    </div>
  );
}
