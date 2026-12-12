import { Clock, Plus, Trash2, X } from 'lucide-react';
import { useEffect, useRef } from 'react';
import type { DeepChartAnalysisResponse, ProblemDetail } from '@/shared/api/types';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';
import { formatTimestampBrt } from '@/shared/utils/decimalFormat';

export interface AnalysisHistoryListProps {
  open: boolean;
  onClose: () => void;
  items: DeepChartAnalysisResponse[];
  activeId: string | null;
  loading: boolean;
  error: ProblemDetail | null;
  deletingId: string | null;
  timezone?: string;
  onSelect: (analysis: DeepChartAnalysisResponse) => void;
  onDelete: (id: string) => void;
  onNewAnalysis: () => void;
}

const STATUS_BADGE: Record<DeepChartAnalysisResponse['status'], { label: string; tone: string }> = {
  COMPLETED: { label: 'Completa', tone: 'border-up/35 text-up' },
  COMPLETED_PARTIAL_NO_SCALE: { label: 'Parcial', tone: 'border-warn/40 text-warn' },
  PROCESSING: { label: 'Processando', tone: 'border-info/35 text-info-text' },
  FAILED_AI_QUOTA: { label: 'Cota IA', tone: 'border-warn/40 text-warn' },
  FAILED_PROVIDER: { label: 'Indisponível', tone: 'border-down/40 text-down-text' },
};

export function AnalysisHistoryList({
  open,
  onClose,
  items,
  activeId,
  loading,
  error,
  deletingId,
  timezone = 'America/Sao_Paulo',
  onSelect,
  onDelete,
  onNewAnalysis,
}: AnalysisHistoryListProps) {
  const closeButtonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    closeButtonRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Histórico recente de análises Deep Chart"
      className="fixed inset-0 z-50 flex justify-end"
    >
      <div className="fixed inset-0 bg-canvas/75" aria-hidden="true" onClick={onClose} />

      <aside className="t-panel-slide relative z-10 flex h-full w-full max-w-md flex-col border-l border-line bg-surface">
        <div className="flex items-center justify-between gap-3 border-b border-line px-5 py-4">
          <div className="flex items-center gap-2">
            <Clock className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
            <h2 className="m-0 text-[18px] font-semibold text-ink">Histórico recente</h2>
          </div>

          <button
            ref={closeButtonRef}
            type="button"
            onClick={onClose}
            aria-label="Fechar histórico"
            className="inline-flex h-10 w-10 items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink hover:border-action"
          >
            <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>

        <div className="border-b border-line px-5 py-3">
          <button
            type="button"
            onClick={() => {
              onNewAnalysis();
              onClose();
            }}
            className="btn btn--primary w-full"
          >
            <Plus className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Nova análise</span>
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-4">
          {error ? <ProblemDetailAlert problem={error} className="mb-3" /> : null}

          {loading ? (
            <div className="t-skel space-y-3" aria-busy="true">
              {Array.from({ length: 4 }).map((_, idx) => (
                <div
                  key={`hist-skel-${idx}`}
                  className="t-skel-skeleton h-20 w-full rounded-[var(--radius-panel)] bg-elevated"
                />
              ))}
            </div>
          ) : items.length === 0 ? (
            <div className="rounded-[var(--radius-panel)] border border-line bg-elevated p-5 text-center text-[14px] text-muted">
              Nenhuma análise salva ainda. Envie uma captura de gráfico para iniciar seu histórico.
            </div>
          ) : (
            <ul className="m-0 flex list-none flex-col gap-2.5 p-0">
              {items.map((item) => {
                const selected = item.id === activeId;
                const badge = STATUS_BADGE[item.status];
                const ts = formatTimestampBrt(item.createdAt, timezone);
                const label = item.detectedSymbol
                  ? `${item.detectedSymbol}${item.detectedTimeframe ? ` · ${item.detectedTimeframe}` : ''}`
                  : `Captura ${item.imageWidth}×${item.imageHeight}`;

                return (
                  <li
                    key={item.id}
                    className={cn(
                      'flex items-center justify-between gap-2 rounded-[var(--radius-panel)] border p-3 transition-colors',
                      selected
                        ? 'border-action bg-action-tint/40'
                        : 'border-line bg-elevated hover:border-line-strong',
                    )}
                  >
                    <button
                      type="button"
                      onClick={() => {
                        onSelect(item);
                        onClose();
                      }}
                      className="flex min-w-0 flex-1 flex-col items-start gap-1 text-left"
                    >
                      <div className="flex w-full items-center justify-between gap-2">
                        <span className="tabular-nums-mono truncate text-[14px] font-semibold text-ink">
                          {label}
                        </span>
                        <span
                          className={cn(
                            'shrink-0 rounded-[var(--radius-control)] border bg-surface px-2 py-0.5 text-[13px] font-medium',
                            badge.tone,
                          )}
                        >
                          {badge.label}
                        </span>
                      </div>
                      <span className="tabular-nums-mono text-[13px] text-muted">{ts.display}</span>
                    </button>

                    <button
                      type="button"
                      onClick={() => onDelete(item.id)}
                      disabled={deletingId === item.id}
                      aria-label={`Excluir análise ${label}`}
                      className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-surface text-muted transition-colors hover:border-down hover:text-down-text disabled:opacity-50"
                    >
                      <Trash2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </aside>
    </div>
  );
}
