import {
  HelpCircle,
  Minus,
  Plus,
  Sparkles,
  TrendingDown,
  TrendingUp,
} from 'lucide-react';
import type { DeepChartAnalysisResponse, PredominantTrend } from '@/shared/api/types';
import { DEFAULT_NON_ADVISORY_NOTICE, NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { cn } from '@/shared/utils/cn';
import { formatExactDecimal, formatTimestampBrt } from '@/shared/utils/decimalFormat';
import { PartialScaleNotice } from './PartialScaleNotice';

const TREND_META: Record<
  PredominantTrend,
  { label: string; toneClass: string; Icon: typeof TrendingUp }
> = {
  BULLISH: {
    label: 'Tendência de alta observada',
    toneClass: 'border-up/35 bg-action-tint text-up',
    Icon: TrendingUp,
  },
  BEARISH: {
    label: 'Tendência de baixa observada',
    toneClass: 'border-down/40 bg-surface text-down-text',
    Icon: TrendingDown,
  },
  SIDEWAYS: {
    label: 'Consolidação lateral observada',
    toneClass: 'border-line-strong bg-elevated text-ink',
    Icon: Minus,
  },
  INCONCLUSIVE: {
    label: 'Estrutura inconclusiva',
    toneClass: 'border-warn/40 bg-surface text-warn',
    Icon: HelpCircle,
  },
};

const CONFIDENCE_LABEL: Record<'ALTA' | 'MEDIA' | 'BAIXA', string> = {
  ALTA: 'Confiança alta',
  MEDIA: 'Confiança média',
  BAIXA: 'Confiança baixa',
};

export interface AnalysisResultPanelProps {
  analysis: DeepChartAnalysisResponse | null;
  isProcessing: boolean;
  timezone?: string;
  onNewAnalysis: () => void;
}

export function AnalysisResultPanel({
  analysis,
  isProcessing,
  timezone = 'America/Sao_Paulo',
  onNewAnalysis,
}: AnalysisResultPanelProps) {
  if (isProcessing) {
    return (
      <section
        aria-label="Processando leitura técnica"
        aria-busy="true"
        className="panel-surface space-y-5 p-6"
      >
        <div className="flex flex-wrap items-center justify-between gap-3">
          <span className="inline-flex items-center gap-2 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-3 py-1 text-[13px] font-medium text-info-text">
            <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
            <span>Leitura IA</span>
          </span>
          <div className="t-think inline-flex items-center gap-2 text-[14px] text-info-text">
            <span className="t-think-text">
              Validando captura, removendo metadados e interpretando estruturas gráficas...
            </span>
          </div>
        </div>

        <div className="t-skel space-y-3">
          <div className="t-skel-skeleton h-8 w-56 rounded-[var(--radius-control)] bg-elevated" />
          <div className="t-skel-skeleton h-20 w-full rounded-[var(--radius-panel)] bg-elevated" />
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="t-skel-skeleton h-28 w-full rounded-[var(--radius-panel)] bg-elevated" />
            <div className="t-skel-skeleton h-28 w-full rounded-[var(--radius-panel)] bg-elevated" />
          </div>
        </div>

        <NonAdvisoryNotice variant="banner" />
      </section>
    );
  }

  if (!analysis) {
    return null;
  }

  const trendMeta = analysis.predominantTrend
    ? TREND_META[analysis.predominantTrend]
    : TREND_META.INCONCLUSIVE;
  const TrendIcon = trendMeta.Icon;
  const isPartialNoScale =
    analysis.status === 'COMPLETED_PARTIAL_NO_SCALE' || !analysis.priceScaleDetected;
  const createdTimestamp = formatTimestampBrt(analysis.createdAt, timezone);

  return (
    <section
      aria-labelledby="deep-chart-result-heading"
      className="panel-surface space-y-6 p-6"
    >
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-line pb-4">
        <div className="space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2.5 py-1 text-[13px] font-medium text-info-text">
              <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              <span>Leitura IA</span>
            </span>

            {analysis.detectedSymbol ? (
              <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 py-1 text-[13px] font-semibold text-ink">
                {analysis.detectedSymbol}
              </span>
            ) : null}

            {analysis.detectedTimeframe ? (
              <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-line bg-surface px-2.5 py-1 text-[13px] text-muted">
                {analysis.detectedTimeframe}
              </span>
            ) : null}
          </div>

          <h2
            id="deep-chart-result-heading"
            className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink"
          >
            Leitura técnica estruturada
          </h2>

          <p
            className="m-0 font-mono text-[13px] text-muted"
            title={createdTimestamp.isoUtc ? `UTC: ${createdTimestamp.isoUtc}` : undefined}
          >
            Gerada em {createdTimestamp.display} · {analysis.imageWidth}×{analysis.imageHeight}px
            {analysis.aiModelUsed ? ` · ${analysis.aiModelUsed}` : ''}
          </p>
        </div>

        <button type="button" onClick={onNewAnalysis} className="btn btn--secondary">
          <Plus className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          <span>Nova análise</span>
        </button>
      </div>

      {/* Predominant trend */}
      <div className="flex flex-wrap items-center gap-3">
        <span
          className={cn(
            'inline-flex items-center gap-2 rounded-[var(--radius-control)] border px-3 py-1.5 text-[14px] font-medium',
            trendMeta.toneClass,
          )}
        >
          <TrendIcon className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
          <span>{trendMeta.label}</span>
        </span>
      </div>

      {/* Transparent partial notice when price scale is missing */}
      {isPartialNoScale ? <PartialScaleNotice notice={analysis.partialScaleNotice} /> : null}

      {/* Observed chart patterns */}
      <div className="space-y-3">
        <h3 className="m-0 text-[15px] font-semibold text-ink">
          Padrões e estruturas observáveis
        </h3>

        {analysis.observedPatterns.length === 0 ? (
          <p className="m-0 text-[14px] text-muted">
            Nenhum padrão gráfico clássico foi identificado com clareza nesta captura.
          </p>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {analysis.observedPatterns.map((pattern) => (
              <article
                key={`${pattern.name}-${pattern.confidenceLabel}`}
                className="rounded-[var(--radius-control)] border border-line bg-elevated p-4 space-y-1.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[14px] font-semibold text-ink">{pattern.name}</span>
                  <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                    {CONFIDENCE_LABEL[pattern.confidenceLabel]}
                  </span>
                </div>
                <p className="m-0 text-[13px] leading-relaxed text-muted">{pattern.description}</p>
              </article>
            ))}
          </div>
        )}
      </div>

      {/* Support & Resistance levels (exact DecimalString formatting) */}
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2.5 rounded-[var(--radius-control)] border border-line bg-elevated p-4">
          <h3 className="m-0 text-[14px] font-semibold text-up">Regiões de suporte</h3>
          {analysis.supportRegions.length === 0 ? (
            <p className="m-0 text-[13px] text-muted">
              {isPartialNoScale
                ? 'Indisponível sem escala numérica de preços.'
                : 'Nenhuma região de suporte destacada.'}
            </p>
          ) : (
            <ul className="m-0 list-none space-y-2 p-0">
              {analysis.supportRegions.map((region, idx) => (
                <li
                  key={`sup-${region.priceLow}-${region.priceHigh}-${idx}`}
                  className="flex flex-col gap-0.5 border-b border-line pb-2 last:border-b-0 last:pb-0"
                >
                  <span className="tabular-nums-mono text-right text-[14px] font-semibold text-ink">
                    {formatExactDecimal(region.priceLow)} – {formatExactDecimal(region.priceHigh)}
                  </span>
                  <span className="text-[13px] text-muted">{region.note}</span>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="space-y-2.5 rounded-[var(--radius-control)] border border-line bg-elevated p-4">
          <h3 className="m-0 text-[14px] font-semibold text-down-text">Regiões de resistência</h3>
          {analysis.resistanceRegions.length === 0 ? (
            <p className="m-0 text-[13px] text-muted">
              {isPartialNoScale
                ? 'Indisponível sem escala numérica de preços.'
                : 'Nenhuma região de resistência destacada.'}
            </p>
          ) : (
            <ul className="m-0 list-none space-y-2 p-0">
              {analysis.resistanceRegions.map((region, idx) => (
                <li
                  key={`res-${region.priceLow}-${region.priceHigh}-${idx}`}
                  className="flex flex-col gap-0.5 border-b border-line pb-2 last:border-b-0 last:pb-0"
                >
                  <span className="tabular-nums-mono text-right text-[14px] font-semibold text-ink">
                    {formatExactDecimal(region.priceLow)} – {formatExactDecimal(region.priceHigh)}
                  </span>
                  <span className="text-[13px] text-muted">{region.note}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      {/* Objective summary */}
      {analysis.technicalSummary ? (
        <div className="space-y-2">
          <h3 className="m-0 text-[15px] font-semibold text-ink">Síntese técnica objetiva</h3>
          <p className="t-stream m-0 max-w-[65ch] text-[16px] leading-[1.55] text-ink">
            <span className="t-stream-w">{analysis.technicalSummary}</span>
          </p>
        </div>
      ) : null}

      {/* Mandatory, inseparable non-advisory disclaimer (FR-017 / G8) */}
      <NonAdvisoryNotice
        variant="banner"
        message={analysis.nonAdvisoryDisclaimer || DEFAULT_NON_ADVISORY_NOTICE}
      />
    </section>
  );
}
