import { Building2, Clock, FolderOpen, RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';
import { formatExactDecimal } from '@/shared/utils/decimalFormat';
import { useFundHoldingsQuery, useFunds13fQuery } from '../api/stocksQueries';
import type {
  FundHoldingChangeFilter,
  FundHoldingChangeType,
  InstitutionalFundSummaryDto,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlideOverDrawer } from '../components/SlideOverDrawer';
import { SlidingTabs } from '../components/SlidingTabs';
import {
  buildStockDetailRoute,
  formatCompactUsd,
  formatIsoDatePtBr,
} from '../components/stocksFormatters';

const DEFAULT_13F_LAG_NOTICE =
  'Dados institucionais baseados no Formulário 13F-HR da SEC com defasagem regulatória trimestral de até 45 dias após o encerramento do trimestre.';

const CHANGE_FILTER_TABS: ReadonlyArray<{ id: FundHoldingChangeFilter; label: string }> = [
  { id: 'ALL', label: 'Todas' },
  { id: 'NEW', label: 'Novas' },
  { id: 'INCREASED', label: 'Aumentos' },
  { id: 'REDUCED', label: 'Reduções' },
  { id: 'EXITED', label: 'Saídas' },
];

const CHANGE_BADGE: Record<FundHoldingChangeType, { label: string; className: string }> = {
  NEW: { label: 'Nova', className: 'border-up/35 bg-action-tint text-up' },
  INCREASED: { label: 'Aumento', className: 'border-info/35 bg-info-tint text-info-text' },
  REDUCED: { label: 'Redução', className: 'border-warn/35 bg-elevated text-warn' },
  UNCHANGED: { label: 'Mantida', className: 'border-line-strong bg-elevated text-muted' },
  EXITED: { label: 'Saída', className: 'border-down/35 bg-elevated text-down-text' },
};

export function Funds13fView() {
  const { currency } = useCurrency();
  const [search, setSearch] = useState('');
  const [selectedFund, setSelectedFund] = useState<InstitutionalFundSummaryDto | null>(null);
  const [changeFilter, setChangeFilter] = useState<FundHoldingChangeFilter>('ALL');
  const [holdingSearch, setHoldingSearch] = useState('');

  const fundsQuery = useFunds13fQuery({
    q: search.trim() || undefined,
    page: 0,
    size: 50,
  });

  const holdingsQuery = useFundHoldingsQuery(selectedFund?.id ?? null, {
    changeType: changeFilter,
    q: holdingSearch.trim() || undefined,
    page: 0,
    size: 50,
  });

  const lagDisclosure = fundsQuery.data?.global13fLagDisclosurePtBr ?? DEFAULT_13F_LAG_NOTICE;
  const funds = fundsQuery.data?.items ?? [];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={fundsQuery.data?.freshness}
        sourceLabel="Fundos Institucionais (SEC 13F-HR)"
        onRetry={() => void fundsQuery.refetch()}
        isRetrying={fundsQuery.isFetching}
      />

      {/* Permanent 45-day SEC 13F Lag Disclosure */}
      <aside
        role="note"
        aria-label="Aviso permanente de defasagem trimestral SEC 13F"
        className="flex items-start gap-3 rounded-[var(--radius-panel)] border border-warn/40 bg-surface px-4 py-3.5 text-[14px] text-ink"
      >
        <Clock className="mt-0.5 h-5 w-5 shrink-0 text-warn" strokeWidth={1.5} aria-hidden="true" />
        <div className="space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-semibold text-ink">Defasagem regulatória SEC 13F (até 45 dias)</span>
            <span className="rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-2 py-0.5 font-mono text-[13px] font-medium text-warn">
              Form 13F-HR trimestral
            </span>
          </div>
          <p className="m-0 text-[13px] leading-relaxed text-muted">{lagDisclosure}</p>
        </div>
      </aside>

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <SearchClearInput
          value={search}
          onChange={setSearch}
          placeholder="Buscar gestor ou fundo institucional"
          ariaLabel="Buscar fundos 13F"
          className="min-w-[260px] flex-1 max-w-md"
        />

        {search ? (
          <button type="button" onClick={() => setSearch('')} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar busca</span>
          </button>
        ) : null}
      </div>

      {fundsQuery.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(fundsQuery.error)} />
      ) : fundsQuery.isLoading ? (
        <div className="grid gap-4 md:grid-cols-2">
          {Array.from({ length: 4 }).map((_, idx) => (
            <div key={`fund-skel-${idx}`} className="t-skel panel-surface h-[176px] p-5" aria-busy="true">
              <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
            </div>
          ))}
        </div>
      ) : funds.length === 0 ? (
        <div className="panel-surface flex flex-col items-center justify-center gap-3 p-10 text-center">
          <Building2 className="h-6 w-6 text-muted" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 text-[14px] text-muted">
            Nenhum fundo institucional encontrado para a busca informada.
          </p>
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {funds.map((fund) => (
            <article
              key={fund.id}
              className="panel-surface flex flex-col justify-between gap-4 p-5 transition-colors hover:border-line-strong"
            >
              <div className="space-y-2">
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <h3 className="m-0 truncate text-[16px] font-semibold text-ink">
                      {fund.fundName}
                    </h3>
                    {fund.managerName ? (
                      <p className="m-0 truncate text-[13px] text-muted">{fund.managerName}</p>
                    ) : null}
                  </div>
                  <span className="tabular-nums-mono shrink-0 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                    {fund.reportQuarter}
                  </span>
                </div>

                <div className="grid grid-cols-3 gap-2 rounded-[var(--radius-control)] border border-line bg-elevated p-3 text-[13px]">
                  <div>
                    <div className="text-muted">Patrimônio 13F</div>
                    <div className="tabular-nums-mono font-semibold text-ink">
                      {formatCompactUsd(fund.totalEquityValueUsd)}
                    </div>
                  </div>
                  <div>
                    <div className="text-muted">Retorno trim.</div>
                    <div>
                      <NullableMetricCell
                        value={fund.quarterlyReturnPct}
                        kind="percent"
                        colorBySign
                        className="font-semibold"
                      />
                    </div>
                  </div>
                  <div>
                    <div className="text-muted">Posições</div>
                    <div className="tabular-nums-mono font-semibold text-ink">
                      {fund.totalPositionsCount}
                    </div>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-2 text-[13px]">
                  <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-up/30 px-2 py-0.5 text-up">
                    +{fund.newEntriesCount} novas
                  </span>
                  <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-info/30 px-2 py-0.5 text-info-text">
                    {fund.increasedCount} aumentos
                  </span>
                  <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-warn/30 px-2 py-0.5 text-warn">
                    {fund.reducedOrExitedCount} reduções/saídas
                  </span>
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3 text-[13px] text-muted">
                <span className="tabular-nums-mono">
                  Data-base: {formatIsoDatePtBr(fund.quarterEndDate)} · Protocolo:{' '}
                  {formatIsoDatePtBr(fund.filingDate)}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setSelectedFund(fund);
                    setChangeFilter('ALL');
                    setHoldingSearch('');
                  }}
                  className="btn btn--secondary min-h-[36px] px-3"
                >
                  <FolderOpen className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                  <span>Ver carteira</span>
                </button>
              </div>
            </article>
          ))}
        </div>
      )}

      <NonAdvisoryNotice variant="inline" />

      <SlideOverDrawer
        open={selectedFund !== null}
        title={selectedFund?.fundName ?? 'Carteira 13F'}
        subtitle={
          selectedFund
            ? `Trimestre ${selectedFund.reportQuarter} · Data-base ${formatIsoDatePtBr(selectedFund.quarterEndDate)} · Protocolo SEC ${formatIsoDatePtBr(selectedFund.filingDate)}`
            : undefined
        }
        onClose={() => setSelectedFund(null)}
      >
        {selectedFund ? (
          <div className="space-y-4">
            <div className="rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-3.5 py-2.5 text-[13px] text-warn">
              {holdingsQuery.data?.fund.lagDisclosureNotice ?? selectedFund.lagDisclosureNotice}
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3">
              <SlidingTabs
                items={CHANGE_FILTER_TABS}
                activeId={changeFilter}
                onChange={setChangeFilter}
                ariaLabel="Filtrar posições da carteira 13F"
                compact
                className="w-auto pb-0"
              />
              <SearchClearInput
                value={holdingSearch}
                onChange={setHoldingSearch}
                placeholder="Filtrar ativo"
                ariaLabel="Buscar posição na carteira 13F"
                className="min-w-[190px]"
              />
            </div>

            {holdingsQuery.isError ? (
              <ProblemDetailAlert problem={normalizeUnknownError(holdingsQuery.error)} />
            ) : holdingsQuery.isLoading ? (
              <div className="t-skel space-y-2" aria-busy="true">
                {Array.from({ length: 6 }).map((_, idx) => (
                  <div
                    key={`hold-skel-${idx}`}
                    className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
                  />
                ))}
              </div>
            ) : (holdingsQuery.data?.items ?? []).length === 0 ? (
              <p className="m-0 py-6 text-center text-[14px] text-muted">
                Nenhuma posição encontrada para este filtro na carteira 13F.
              </p>
            ) : (
              <div className="overflow-x-auto rounded-[var(--radius-panel)] border border-line bg-elevated">
                <table className="w-full border-collapse text-left text-[13px]">
                  <thead className="border-b border-line bg-surface text-muted">
                    <tr>
                      <th scope="col" className="px-3 py-2.5 font-medium">
                        Ativo
                      </th>
                      <th scope="col" className="px-3 py-2.5 font-medium">
                        Movimento
                      </th>
                      <th scope="col" className="px-3 py-2.5 text-right font-medium">
                        Peso %
                      </th>
                      <th scope="col" className="px-3 py-2.5 text-right font-medium">
                        Valor USD
                      </th>
                      <th scope="col" className="px-3 py-2.5 text-right font-medium">
                        Ações
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {(holdingsQuery.data?.items ?? []).map((holding) => {
                      const badge = CHANGE_BADGE[holding.changeType];
                      return (
                        <tr key={`${holding.cusip}-${holding.changeType}`} className="hover:bg-surface">
                          <td className="px-3 py-2.5">
                            {holding.ticker ? (
                              <Link
                                to={buildStockDetailRoute(holding.ticker, currency)}
                                onClick={() => setSelectedFund(null)}
                                className="tabular-nums-mono font-semibold text-action-strong hover:underline"
                              >
                                {holding.ticker}
                              </Link>
                            ) : (
                              <span className="tabular-nums-mono text-muted">{holding.cusip}</span>
                            )}
                            <div className="max-w-[180px] truncate text-muted">
                              {holding.issuerName}
                            </div>
                          </td>
                          <td className="whitespace-nowrap px-3 py-2.5">
                            <span
                              className={cn(
                                'inline-flex rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
                                badge.className,
                              )}
                            >
                              {badge.label}
                            </span>
                          </td>
                          <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right font-semibold text-ink">
                            <NullableMetricCell
                              value={holding.portfolioWeightPct}
                              kind="percentUnsigned"
                            />
                          </td>
                          <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right text-ink">
                            {formatCompactUsd(holding.positionValueUsd)}
                          </td>
                          <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right text-muted">
                            {formatExactDecimal(holding.sharesHeld, { scale: 0, locale: 'pt-BR' })}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            <NonAdvisoryNotice variant="inline" />
          </div>
        ) : null}
      </SlideOverDrawer>
    </div>
  );
}
