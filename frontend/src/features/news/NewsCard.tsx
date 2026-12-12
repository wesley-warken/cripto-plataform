import { ArrowUpRight, Clock, Globe, Tag } from 'lucide-react';
import { Link } from 'react-router';
import type { CurrencyCode, NewsAssetMention, NewsItemResponse } from '@/shared/api/types';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import { resolveTargetRouteForPreference } from '@/shared/utils/quoteLink';
import { formatNewsPublishedAt, getNewsCategoryLabel } from './newsCategories';

export interface NewsCardProps {
  item: NewsItemResponse;
  preferredCurrency: CurrencyCode;
  displayTimezone: string;
}

function resolveDisplayedCurrency(
  mention: NewsAssetMention,
  preferredCurrency: CurrencyCode,
): CurrencyCode {
  if (preferredCurrency === 'USD' && mention.quoteNavigation.marketType !== 'B3_STOCK') {
    return 'USD';
  }
  return mention.quoteNavigation.resolvedCurrency;
}

export function NewsCard({ item, preferredCurrency, displayTimezone }: NewsCardProps) {
  const timestamp = formatNewsPublishedAt(item.publishedAt, displayTimezone);

  const fallbackNotices = item.citedAssets
    .map((mention) => mention.quoteNavigation)
    .filter((nav) => nav.fallbackToUsdApplied && nav.pairNoticePtBr)
    .map((nav) => nav.pairNoticePtBr as string);

  return (
    <article
      aria-labelledby={`news-title-${item.id}`}
      className="panel-elevated flex flex-col gap-3.5 p-4 transition-colors hover:border-line-strong sm:p-5"
    >
      {/* Top metadata: source, timestamp, thematic categories */}
      <header className="flex flex-wrap items-center justify-between gap-2 text-[13px] text-muted">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
          <span className="inline-flex items-center gap-1.5 font-medium text-ink">
            <Globe className="h-3.5 w-3.5 shrink-0 text-muted" strokeWidth={1.5} aria-hidden="true" />
            <span>{item.sourceName}</span>
          </span>

          <span className="tabular-nums-mono text-[13px] text-muted">{item.sourceHost}</span>

          <time
            dateTime={item.publishedAt}
            title={timestamp.isoUtc ? `UTC: ${timestamp.isoUtc}` : undefined}
            className="inline-flex items-center gap-1.5 tabular-nums-mono text-[13px] text-muted"
          >
            <Clock className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
            <span>
              {timestamp.relative ? `${timestamp.relative} · ${timestamp.absolute}` : timestamp.absolute}
            </span>
          </time>
        </div>

        {item.categories.length > 0 ? (
          <div className="flex flex-wrap items-center gap-1.5" aria-label="Categorias temáticas">
            {item.categories.map((category) => (
              <span
                key={category}
                className="inline-flex items-center rounded-[var(--radius-control)] border border-info/30 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text"
              >
                {getNewsCategoryLabel(category)}
              </span>
            ))}
          </div>
        ) : null}
      </header>

      {/* Headline and objective summary */}
      <div className="space-y-1.5">
        <h2
          id={`news-title-${item.id}`}
          className="m-0 text-[18px] font-semibold leading-snug tracking-[-0.015em] text-ink"
        >
          {item.title}
        </h2>
        <p className="m-0 max-w-[65ch] text-[15px] leading-[1.55] text-muted">{item.summary}</p>
      </div>

      {/* Cited assets preserving global currency + external source action */}
      <footer className="flex flex-col gap-3 border-t border-line pt-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-1.5">
          {item.citedAssets.length > 0 ? (
            <div className="flex flex-wrap items-center gap-2" aria-label="Ativos citados">
              <span className="inline-flex items-center gap-1 text-[13px] font-medium text-muted">
                <Tag className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                <span>Ativos citados:</span>
              </span>

              {item.citedAssets.map((mention) => {
                const targetRoute = resolveTargetRouteForPreference(
                  mention.quoteNavigation,
                  preferredCurrency,
                );
                const resolvedCurrency = resolveDisplayedCurrency(mention, preferredCurrency);
                const pairLabel = `${mention.quoteNavigation.symbol}/${resolvedCurrency}`;

                return (
                  <Link
                    key={`${item.id}-${mention.quoteNavigation.symbol}-${mention.quoteNavigation.marketType}`}
                    to={targetRoute}
                    title={mention.quoteNavigation.pairNoticePtBr ?? `Abrir gráfico em ${pairLabel}`}
                    aria-label={`Abrir gráfico de ${mention.displayLabel} em ${resolvedCurrency}`}
                    className="inline-flex min-h-[36px] items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-surface px-2.5 py-1 text-[13px] font-medium text-ink transition-colors hover:border-action hover:bg-action-tint hover:text-action-strong"
                  >
                    <span>{mention.displayLabel}</span>
                    <span className="tabular-nums-mono text-[13px] text-muted">{pairLabel}</span>
                    <ArrowUpRight
                      className="h-3.5 w-3.5 shrink-0 text-muted"
                      strokeWidth={1.5}
                      aria-hidden="true"
                    />
                  </Link>
                );
              })}
            </div>
          ) : (
            <span className="text-[13px] text-muted">Sem ativos específicos citados</span>
          )}

          {fallbackNotices.length > 0 ? (
            <p className="m-0 text-[13px] text-muted">{fallbackNotices[0]}</p>
          ) : null}
        </div>

        <div className="shrink-0">
          <SafeExternalLink
            href={item.canonicalUrl}
            showExternalHint
            externalLabel="Fonte externa"
            ariaLabel={`Ler matéria completa em ${item.sourceName} (fonte externa)`}
            className="min-h-[36px]"
          >
            Ler matéria completa
          </SafeExternalLink>
        </div>
      </footer>
    </article>
  );
}
