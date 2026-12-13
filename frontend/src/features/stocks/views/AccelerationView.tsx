import { Activity, ArrowRight, RotateCcw, Sparkles } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import SpotlightCard from '@/shared/components/reactbits/SpotlightCard';
import { cn } from '@/shared/utils/cn';
import { useAccelerationQuery } from '../api/stocksQueries';
import type {
  AccelerationStageColor,
  AccelerationStageFilter,
  SectorCode,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlidingTabs } from '../components/SlidingTabs';
import {
  SECTOR_OPTIONS,
  buildStockDetailRoute,
  formatIsoDatePtBr,
  getGenerationSourceMeta,
} from '../components/stocksFormatters';

const STAGE_TABS: ReadonlyArray<{ id: AccelerationStageFilter; label: string }> = [
  { id: 'ALL', label: 'Todos' },
  { id: 'EARLY_GREEN', label: 'Início' },
  { id: 'HEATED_YELLOW', label: 'Aquecida' },
  { id: 'BREAKOUT_ADVANCED', label: 'Rompimento' },
];

function getStageBadgeClass(color: AccelerationStageColor): string {
  switch (color) {
    case 'GREEN':
      return 'border-up/40 bg-action-tint text-up';
    case 'YELLOW':
      return 'border-warn/40 bg-elevated text-warn';
    case 'CYAN':
    default:
      return 'border-info/40 bg-info-tint text-info-text';
  }
}

export function AccelerationView() {
  const { currency } = useCurrency();
  const [stage, setStage] = useState<AccelerationStageFilter>('ALL');
  const [sector, setSector] = useState<SectorCode | ''>('');
  const [minScore, setMinScore] = useState('');
  const [search, setSearch] = useState('');

  const parsedMinScore =
    minScore.trim() !== '' && /^\d+$/.test(minScore.trim())
      ? Math.min(100, Math.max(0, Number.parseInt(minScore.trim(), 10)))
      : undefined;

  const query = useAccelerationQuery({
    stage,
    sector,
    minScore: parsedMinScore,
    q: search.trim() || undefined,
    page: 0,
    size: 50,
  });

  const handleClear = () => {
    setStage('ALL');
    setSector('');
    setMinScore('');
    setSearch('');
  };

  const cards = query.data?.items ?? [];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Motor Determinístico de Aceleração (0–100)"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <NonAdvisoryNotice
        variant="banner"
        message={
          query.data?.nonAdvisoryDisclaimer ??
          'A pontuação de aceleração (0–100) combina métricas quantitativas históricas sob postura estritamente informativa. Não constitui recomendação de compra ou venda.'
        }
      />

      <div className="panel-surface flex flex-wrap items-end gap-3 p-4">
        <SlidingTabs
          items={STAGE_TABS}
          activeId={stage}
          onChange={setStage}
          ariaLabel="Filtrar cartões de aceleração por estágio"
          compact
          className="w-auto pb-0"
        />

        <SearchClearInput
          value={search}
          onChange={setSearch}
          placeholder="Buscar ticker ou empresa"
          ariaLabel="Buscar ações em aceleração"
          className="min-w-[200px] flex-1"
        />

        <select
          aria-label="Filtrar aceleração por setor"
          value={sector}
          onChange={(event) => setSector(event.target.value as SectorCode | '')}
          className="min-h-[44px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
        >
          <option value="">Todos os setores</option>
          {SECTOR_OPTIONS.map((opt) => (
            <option key={opt.code} value={opt.code}>
              {opt.label}
            </option>
          ))}
        </select>

        <input
          type="text"
          inputMode="numeric"
          aria-label="Score mínimo"
          value={minScore}
          onChange={(event) => setMinScore(event.target.value)}
          placeholder="Score mín."
          className="tabular-nums-mono min-h-[44px] w-[110px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
        />

        {stage !== 'ALL' || sector || minScore || search ? (
          <button type="button" onClick={handleClear} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        ) : null}
      </div>

      {query.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(query.error)} />
      ) : query.isLoading ? (
        <div className="grid gap-4 lg:grid-cols-2">
          {Array.from({ length: 4 }).map((_, idx) => (
            <div key={`acc-skel-${idx}`} className="t-skel panel-surface h-[280px] p-5" aria-busy="true">
              <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
            </div>
          ))}
        </div>
      ) : cards.length === 0 ? (
        <div className="panel-surface flex flex-col items-center justify-center gap-3 p-10 text-center">
          <Activity className="h-6 w-6 text-muted" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 text-[14px] text-muted">
            Nenhum cartão de aceleração encontrado para os filtros aplicados.
          </p>
          <button type="button" onClick={handleClear} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        </div>
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {cards.map((card) => {
            const genMeta = getGenerationSourceMeta(card.generationSource);
            const factors = [
              { label: 'Momentum', pts: card.scoreBreakdown.momentumPts, max: 30 },
              { label: 'Zona RSI', pts: card.scoreBreakdown.rsiZonePts, max: 20 },
              { label: 'Proximidade máx.', pts: card.scoreBreakdown.highProximityPts, max: 20 },
              { label: 'Volume relativo', pts: card.scoreBreakdown.relativeVolumePts, max: 15 },
              { label: 'Catalisadores', pts: card.scoreBreakdown.catalystPts, max: 15 },
            ];

            return (
              <SpotlightCard
                key={card.id}
                spotlightColor="var(--action-tint)"
                intensity={0.2}
                borderGlow={0.3}
                className="!rounded-[var(--radius-panel)] !p-5"
                style={
                  {
                    '--spotlight-card-surface': 'var(--bg-surface)',
                    '--spotlight-card-border': 'var(--line)',
                    '--spotlight-card-shadow': 'var(--edge-highlight)',
                  } as React.CSSProperties
                }
              >
                <article className="flex h-full flex-col justify-between gap-4">
                  {/* Top Header */}
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <Link
                          to={buildStockDetailRoute(card.ticker, currency)}
                          className="tabular-nums-mono text-[18px] font-semibold text-ink hover:text-action-strong"
                        >
                          {card.ticker}
                        </Link>
                        <span
                          className={cn(
                            'rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
                            getStageBadgeClass(card.stageColor),
                          )}
                        >
                          {card.stageLabelPt}
                        </span>
                      </div>
                      <p className="m-0 truncate text-[13px] text-muted">
                        {card.companyName} · {card.sectorNamePt}
                      </p>
                    </div>

                    {/* Neutral 0-100 Score Meter */}
                    <div className="rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 py-2 text-right">
                      <div className="text-[13px] text-muted">Score</div>
                      <div className="tabular-nums-mono text-[22px] font-semibold leading-tight text-ink">
                        {card.score}
                        <span className="text-[13px] font-normal text-muted">/100</span>
                      </div>
                    </div>
                  </div>

                  {/* Key Metrics Strip */}
                  <div className="grid grid-cols-2 gap-2 rounded-[var(--radius-control)] border border-line bg-elevated p-3 text-[13px] sm:grid-cols-4">
                    <div>
                      <div className="text-muted">Preço</div>
                      <NullableMetricCell
                        value={card.keyMetrics.priceUsd}
                        kind="usd"
                        className="font-semibold"
                      />
                    </div>
                    <div>
                      <div className="text-muted">Var. dia</div>
                      <NullableMetricCell
                        value={card.keyMetrics.dailyChangePct}
                        kind="percent"
                        colorBySign
                        showDirectionIcon
                      />
                    </div>
                    <div>
                      <div className="text-muted">RSI 14</div>
                      <NullableMetricCell value={card.keyMetrics.rsi14} kind="decimal" />
                    </div>
                    <div>
                      <div className="text-muted">Dist. máx 52s</div>
                      <NullableMetricCell
                        value={card.keyMetrics.distanceFromHighPct}
                        kind="percent"
                        colorBySign
                      />
                    </div>
                  </div>

                  {/* 5-Factor Breakdown */}
                  <div className="space-y-2">
                    <div className="flex items-center justify-between text-[13px] text-muted">
                      <span>Composição determinística</span>
                      <span className="tabular-nums-mono">
                        Ref. {formatIsoDatePtBr(card.calculationDate)}
                      </span>
                    </div>
                    <div className="grid gap-1.5 sm:grid-cols-5">
                      {factors.map((factor) => {
                        const pct = Math.min(100, Math.max(0, Math.round((factor.pts / factor.max) * 100)));
                        return (
                          <div
                            key={factor.label}
                            className="rounded-[var(--radius-control)] border border-line bg-elevated p-2 text-[13px]"
                          >
                            <div className="truncate text-muted">{factor.label}</div>
                            <div className="tabular-nums-mono font-semibold text-ink">
                              {factor.pts}/{factor.max}
                            </div>
                            <div className="mt-1 h-1.5 w-full overflow-hidden rounded-[var(--radius-pill)] bg-surface">
                              <div
                                className="h-full rounded-[var(--radius-pill)] bg-info"
                                style={{ width: `${pct}%` }}
                              />
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  {/* Contextual Narrative (Neutral surface + Krypton Ice Cyan badge) */}
                  <div className="space-y-2 rounded-[var(--radius-control)] border border-line bg-elevated p-3.5">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                        <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        <span>{genMeta.label}</span>
                      </span>
                      <Link
                        to={buildStockDetailRoute(card.ticker, currency)}
                        className="inline-flex items-center gap-1 text-[13px] font-medium text-action-strong hover:text-action-hover"
                      >
                        <span>Ver detalhe</span>
                        <ArrowRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                      </Link>
                    </div>
                    <p className="m-0 text-[14px] leading-relaxed text-ink">
                      {card.explanationPtBr}
                    </p>
                  </div>

                  {card.recentNews.length > 0 ? (
                    <div className="space-y-1 border-t border-line pt-2.5">
                      <span className="text-[13px] font-medium text-muted">Notícias vinculadas</span>
                      <ul className="m-0 space-y-1 p-0 list-none">
                        {card.recentNews.slice(0, 2).map((news) => (
                          <li key={news.id}>
                            <SafeExternalLink href={news.externalUrl} className="text-[13px]">
                              {news.title}
                            </SafeExternalLink>
                          </li>
                        ))}
                      </ul>
                    </div>
                  ) : null}

                  <NonAdvisoryNotice variant="inline" message={card.nonAdvisoryDisclaimer} />
                </article>
              </SpotlightCard>
            );
          })}
        </div>
      )}
    </div>
  );
}
