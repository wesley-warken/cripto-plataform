import { Calendar, Clock, RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';
import { useEconomicCalendarQuery } from '../api/stocksQueries';
import type { EconomicImportanceLevel } from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { formatIsoDatePtBr, formatIsoTimeBrt } from '../components/stocksFormatters';

const IMPORTANCE_META: Record<
  EconomicImportanceLevel,
  { label: string; toneClass: string }
> = {
  1: { label: 'Baixo', toneClass: 'text-muted' },
  2: { label: 'Médio', toneClass: 'text-warn' },
  3: { label: 'Alto', toneClass: 'text-down-text' },
};

function ImportanceDots({ level }: { level: EconomicImportanceLevel }) {
  const meta = IMPORTANCE_META[level];
  return (
    <span
      className="inline-flex items-center gap-1.5"
      aria-label={`Impacto ${meta.label} (${level} de 3)`}
      title={`Impacto ${meta.label} (${level}/3)`}
    >
      <span className="inline-flex items-center gap-1" aria-hidden="true">
        {[1, 2, 3].map((dot) => {
          const active = dot <= level;
          return (
            <span
              key={dot}
              className={cn(
                'h-2.5 w-2.5 rounded-[var(--radius-pill)] border',
                active && level === 3 && 'border-down bg-down',
                active && level === 2 && 'border-warn bg-warn',
                active && level === 1 && 'border-info bg-info',
                !active && 'border-line-strong bg-transparent',
              )}
            />
          );
        })}
      </span>
      <span className={cn('text-[13px] font-medium', meta.toneClass)}>{meta.label}</span>
    </span>
  );
}

export function EconomicCalendarView() {
  const [selectedDate, setSelectedDate] = useState('');
  const [selectedImportance, setSelectedImportance] = useState<EconomicImportanceLevel[]>([]);

  const query = useEconomicCalendarQuery({
    date: selectedDate || undefined,
    importance: selectedImportance.length > 0 ? selectedImportance : undefined,
  });

  const toggleImportance = (level: EconomicImportanceLevel) => {
    setSelectedImportance((prev) =>
      prev.includes(level) ? prev.filter((item) => item !== level) : [...prev, level].sort(),
    );
  };

  const handleClear = () => {
    setSelectedDate('');
    setSelectedImportance([]);
  };

  const events = query.data?.items ?? [];
  const timezone = query.data?.displayTimezone ?? 'America/Sao_Paulo';

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Calendário Econômico EUA"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-end justify-between gap-4 p-4">
        <div className="flex flex-wrap items-end gap-4">
          <div>
            <label
              htmlFor="econ-date-filter"
              className="mb-1 block text-[13px] font-medium text-muted"
            >
              Data da agenda
            </label>
            <input
              id="econ-date-filter"
              type="date"
              value={selectedDate}
              onChange={(event) => setSelectedDate(event.target.value)}
              className="tabular-nums-mono min-h-[44px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
            />
          </div>

          <div className="space-y-1">
            <span className="block text-[13px] font-medium text-muted">
              Importância macro (CPI / FOMC / NFP)
            </span>
            <div className="flex flex-wrap items-center gap-2">
              {([3, 2, 1] as const).map((level) => {
                const active = selectedImportance.includes(level);
                return (
                  <button
                    key={level}
                    type="button"
                    aria-pressed={active}
                    onClick={() => toggleImportance(level)}
                    className={cn(
                      'inline-flex min-h-[40px] items-center gap-2 rounded-[var(--radius-control)] border px-3 text-[13px] font-medium transition-colors',
                      active
                        ? 'border-action bg-action-tint text-action-strong'
                        : 'border-line-strong bg-elevated text-ink hover:border-action',
                    )}
                  >
                    <span>{IMPORTANCE_META[level].label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-line bg-elevated px-3 py-2 font-mono text-[13px] text-muted">
            <Clock className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
            <span>Fuso: {timezone === 'America/Sao_Paulo' ? 'BRT · America/Sao_Paulo' : timezone}</span>
          </span>

          {selectedDate || selectedImportance.length > 0 ? (
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          ) : null}
        </div>
      </div>

      {query.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(query.error)} />
      ) : query.isLoading ? (
        <div className="t-skel panel-surface space-y-2 p-4" aria-busy="true">
          {Array.from({ length: 5 }).map((_, idx) => (
            <div
              key={`econ-skel-${idx}`}
              className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
            />
          ))}
        </div>
      ) : events.length === 0 ? (
        <div className="panel-surface flex flex-col items-center justify-center gap-3 p-10 text-center">
          <Calendar className="h-6 w-6 text-muted" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 max-w-[60ch] text-[14px] text-muted">
            {query.data?.emptyPeriodMessagePtBr ??
              'Nenhum evento macroeconômico dos EUA programado para o período selecionado.'}
          </p>
          {selectedDate || selectedImportance.length > 0 ? (
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          ) : null}
        </div>
      ) : (
        <div className="panel-surface overflow-hidden">
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse text-left text-[14px]">
              <caption className="sr-only">
                Calendário econômico dos Estados Unidos com horários em BRT
              </caption>
              <thead className="border-b border-line bg-surface text-[13px] font-medium text-muted">
                <tr>
                  <th scope="col" className="px-4 py-3">
                    Horário
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Impacto
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Evento
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Status
                  </th>
                  <th scope="col" className="px-4 py-3 text-right">
                    Atual
                  </th>
                  <th scope="col" className="px-4 py-3 text-right">
                    Projeção
                  </th>
                  <th scope="col" className="px-4 py-3 text-right">
                    Anterior
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {events.map((ev) => {
                  const formattedTime = formatIsoTimeBrt(
                    ev.scheduledAtUtc,
                    ev.displayTimezone || timezone,
                  );
                  return (
                    <tr key={ev.id} className="h-[48px] bg-surface hover:bg-elevated">
                      <td
                        className="tabular-nums-mono whitespace-nowrap px-4 py-2.5 text-[13px] text-ink"
                        title={formattedTime.isoUtc ? `UTC: ${formattedTime.isoUtc}` : undefined}
                      >
                        <div>{formatIsoDatePtBr(ev.eventDate)}</div>
                        <div className="text-muted">{formattedTime.time}</div>
                      </td>
                      <td className="whitespace-nowrap px-4 py-2.5">
                        <ImportanceDots level={ev.importanceLevel} />
                      </td>
                      <td className="px-4 py-2.5">
                        <div className="font-medium text-ink">{ev.eventName}</div>
                        <div className="text-[13px] text-muted">{ev.category}</div>
                      </td>
                      <td className="whitespace-nowrap px-4 py-2.5">
                        <span
                          className={cn(
                            'inline-flex rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
                            ev.status === 'RELEASED'
                              ? 'border-up/35 bg-action-tint text-action-strong'
                              : 'border-line-strong bg-elevated text-muted',
                          )}
                        >
                          {ev.status === 'RELEASED' ? 'Divulgado' : 'Aguardando'}
                        </span>
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-4 py-2.5 text-right font-semibold text-ink">
                        {ev.status === 'SCHEDULED' || !ev.actualDisplay ? (
                          <span className="font-normal text-muted">—</span>
                        ) : (
                          ev.actualDisplay
                        )}
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-4 py-2.5 text-right text-muted">
                        {ev.forecastDisplay ?? '—'}
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-4 py-2.5 text-right text-muted">
                        {ev.previousDisplay ?? '—'}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
