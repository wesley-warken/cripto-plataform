import { Calendar, FileText, Sparkles } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';
import { useDailyReportDetailQuery, useDailyReportsQuery } from '../api/stocksQueries';
import type { DailyReportEditionFilter } from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SlidingTabs } from '../components/SlidingTabs';
import {
  buildStockDetailRoute,
  formatIsoDatePtBr,
  formatIsoTimeBrt,
  formatMacroValue,
  getGenerationSourceMeta,
} from '../components/stocksFormatters';

const EDITION_TABS: ReadonlyArray<{ id: DailyReportEditionFilter; label: string }> = [
  { id: 'ALL', label: 'Todas edições' },
  { id: 'PRE_MARKET', label: 'Pré-mercado' },
  { id: 'MARKET_CLOSE', label: 'Fechamento' },
];

export function DailyReportsView() {
  const { currency } = useCurrency();
  const [editionType, setEditionType] = useState<DailyReportEditionFilter>('ALL');
  const [selectedReportId, setSelectedReportId] = useState<string | null>(null);

  const reportsQuery = useDailyReportsQuery({
    editionType,
    page: 0,
    size: 25,
  });

  const detailQuery = useDailyReportDetailQuery(selectedReportId);

  const calendarCtx = reportsQuery.data?.marketCalendarContext;
  const activeReport = selectedReportId
    ? detailQuery.data ?? null
    : (reportsQuery.data?.latestReport ?? null);

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={reportsQuery.data?.freshness}
        sourceLabel="Relatórios Diários EUA"
        onRetry={() => void reportsQuery.refetch()}
        isRetrying={reportsQuery.isFetching}
      />

      {/* Weekend / Holiday Non-Trading Day Notice */}
      {calendarCtx && (!calendarCtx.isTradingDayToday || calendarCtx.nonTradingDayNoticePtBr) ? (
        <aside
          role="note"
          aria-label="Aviso de calendário de pregão NYSE/Nasdaq"
          className="flex items-start gap-3 rounded-[var(--radius-panel)] border border-info/35 bg-surface px-4 py-3 text-[14px] text-ink"
        >
          <Calendar className="mt-0.5 h-5 w-5 shrink-0 text-info" strokeWidth={1.5} aria-hidden="true" />
          <div className="space-y-1">
            <p className="m-0 font-medium text-ink">
              {calendarCtx.nonTradingDayNoticePtBr ??
                'Mercado americano fechado hoje. Exibindo a edição mais recente do último dia útil.'}
            </p>
            <p className="m-0 font-mono text-[13px] text-muted">
              Última edição válida: {formatIsoDatePtBr(calendarCtx.latestPublishedTradingDate)} ·
              Próxima publicação prevista: {formatIsoTimeBrt(calendarCtx.nextExpectedPublicationAtUtc).dateTime}
            </p>
          </div>
        </aside>
      ) : null}

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <SlidingTabs
          items={EDITION_TABS}
          activeId={editionType}
          onChange={(next) => {
            setEditionType(next);
            setSelectedReportId(null);
          }}
          ariaLabel="Filtrar relatórios por edição"
          compact
          className="w-auto pb-0"
        />

        <span className="font-mono text-[13px] text-muted">
          Publicação em dias úteis NYSE/Nasdaq (07:50 BRT e fechamento ET)
        </span>
      </div>

      {reportsQuery.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(reportsQuery.error)} />
      ) : reportsQuery.isLoading ? (
        <div className="t-skel panel-surface h-[280px] p-5" aria-busy="true">
          <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
        </div>
      ) : (
        <div className="grid gap-5 lg:grid-cols-3">
          {/* Active / Featured Report */}
          <div className="space-y-4 lg:col-span-2">
            {detailQuery.isError ? (
              <ProblemDetailAlert problem={normalizeUnknownError(detailQuery.error)} />
            ) : detailQuery.isLoading && selectedReportId ? (
              <div className="t-skel panel-surface h-[280px] p-5" aria-busy="true">
                <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
              </div>
            ) : activeReport ? (
              <article className="panel-surface space-y-4 p-5">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-line pb-4">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2 py-0.5 text-[13px] font-medium text-ink">
                        {activeReport.summary.editionLabelPt}
                      </span>
                      <span className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                        <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        <span>
                          {getGenerationSourceMeta(activeReport.summary.generationSource).label}
                        </span>
                      </span>
                    </div>
                    <h2 className="m-0 text-[18px] font-semibold text-ink">
                      {activeReport.summary.titlePtBr}
                    </h2>
                  </div>
                  <div className="tabular-nums-mono text-right text-[13px] text-muted">
                    <div>Pregão: {formatIsoDatePtBr(activeReport.summary.tradingDate)}</div>
                    <div>
                      Gerado:{' '}
                      {
                        formatIsoTimeBrt(
                          activeReport.summary.generatedAtUtc,
                          activeReport.summary.displayTimezone,
                        ).dateTime
                      }
                    </div>
                  </div>
                </div>

                <p className="m-0 max-w-[70ch] text-[15px] leading-relaxed text-ink">
                  {activeReport.executiveSummaryPtBr}
                </p>

                {activeReport.marketIndicators.length > 0 ? (
                  <div className="space-y-2">
                    <h3 className="m-0 text-[15px] font-semibold text-ink">
                      Indicadores de referência
                    </h3>
                    <div className="grid gap-2.5 sm:grid-cols-2">
                      {activeReport.marketIndicators.map((ind) => (
                        <div
                          key={ind.indexCode}
                          className="flex items-center justify-between gap-2 rounded-[var(--radius-control)] border border-line bg-elevated px-3 py-2.5 text-[13px]"
                        >
                          <span className="font-medium text-ink">{ind.displayName}</span>
                          <div className="flex items-center gap-2">
                            <span className="tabular-nums-mono text-ink">
                              {formatMacroValue(ind.currentValue, ind.unitCurrency)}
                            </span>
                            <NullableMetricCell
                              value={ind.dailyChangePct}
                              kind="percent"
                              colorBySign
                              showDirectionIcon
                            />
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                ) : null}

                {activeReport.stockHighlights.length > 0 ? (
                  <div className="space-y-2">
                    <h3 className="m-0 text-[15px] font-semibold text-ink">
                      Destaques corporativos
                    </h3>
                    <div className="divide-y divide-line rounded-[var(--radius-control)] border border-line bg-elevated">
                      {activeReport.stockHighlights.map((hl) => (
                        <div key={hl.ticker} className="space-y-1 p-3">
                          <div className="flex items-center justify-between gap-2">
                            <Link
                              to={buildStockDetailRoute(hl.ticker, currency)}
                              className="tabular-nums-mono font-semibold text-action-strong hover:underline"
                            >
                              {hl.ticker} · {hl.companyName}
                            </Link>
                            <NullableMetricCell
                              value={hl.dailyChangePct}
                              kind="percent"
                              colorBySign
                              showDirectionIcon
                              className="text-[13px] font-semibold"
                            />
                          </div>
                          <p className="m-0 text-[13px] leading-relaxed text-muted">
                            {hl.contextPtBr}
                          </p>
                        </div>
                      ))}
                    </div>
                  </div>
                ) : null}

                <NonAdvisoryNotice variant="banner" message={activeReport.nonAdvisoryDisclaimer} />
              </article>
            ) : (
              <div className="panel-surface flex flex-col items-center justify-center gap-3 p-10 text-center">
                <FileText className="h-6 w-6 text-muted" strokeWidth={1.5} aria-hidden="true" />
                <p className="m-0 text-[14px] text-muted">
                  Nenhuma edição de relatório publicada para os filtros selecionados.
                </p>
              </div>
            )}
          </div>

          {/* Archive Sidebar */}
          <aside aria-label="Arquivo de relatórios diários" className="panel-surface overflow-hidden">
            <div className="border-b border-line px-4 py-3">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Arquivo histórico</h3>
            </div>
            {(reportsQuery.data?.items ?? []).length === 0 ? (
              <p className="m-0 p-4 text-[13px] text-muted">
                Sem edições arquivadas neste recorte.
              </p>
            ) : (
              <ul className="m-0 divide-y divide-line p-0 list-none">
                {(reportsQuery.data?.items ?? []).map((item) => {
                  const isActive =
                    (selectedReportId ?? reportsQuery.data?.latestReport?.summary.id) === item.id;
                  const meta = getGenerationSourceMeta(item.generationSource);
                  return (
                    <li key={item.id}>
                      <button
                        type="button"
                        onClick={() => setSelectedReportId(item.id)}
                        className={cn(
                          'flex w-full flex-col gap-1 px-4 py-3 text-left transition-colors hover:bg-elevated',
                          isActive && 'bg-action-tint',
                        )}
                      >
                        <div className="flex items-center justify-between gap-2 text-[13px]">
                          <span className="font-semibold text-ink">{item.editionLabelPt}</span>
                          <span className="tabular-nums-mono text-muted">
                            {formatIsoDatePtBr(item.tradingDate)}
                          </span>
                        </div>
                        <span className="text-[13px] text-muted">{item.titlePtBr}</span>
                        <span className="text-[13px] font-medium text-info-text">{meta.label}</span>
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </aside>
        </div>
      )}
    </div>
  );
}
