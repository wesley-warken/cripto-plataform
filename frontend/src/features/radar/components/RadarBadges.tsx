import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  Check,
  Copy,
  Minus,
  TrendingDown,
  TrendingUp,
} from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { CurrencyCode, DecimalString } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';
import {
  formatExactCurrency,
  formatExactDecimal,
  formatExactPercent,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import type {
  NullableDecimalString,
  OscillatorZone,
  RelativePosition,
  SignedDirection,
  SupertrendDirection,
  TrendLevel,
} from '../api/radarTypes';

const TREND_CONFIG: Record<
  TrendLevel,
  { label: string; toneClass: string; icon: 'up' | 'down' | 'flat' }
> = {
  ALTA_FORTE: {
    label: 'Alta Forte',
    toneClass: 'border-up/40 bg-action-tint text-up',
    icon: 'up',
  },
  ALTA: {
    label: 'Alta',
    toneClass: 'border-up/30 bg-surface text-up',
    icon: 'up',
  },
  NEUTRA: {
    label: 'Neutra',
    toneClass: 'border-line-strong bg-surface text-muted',
    icon: 'flat',
  },
  BAIXA: {
    label: 'Baixa',
    toneClass: 'border-down/30 bg-surface text-down-text',
    icon: 'down',
  },
  BAIXA_FORTE: {
    label: 'Baixa Forte',
    toneClass: 'border-down/45 bg-elevated text-down-text',
    icon: 'down',
  },
};

export function TrendBadge({ level }: { level: TrendLevel | null | undefined }) {
  if (!level) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const config = TREND_CONFIG[level];
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
        config.toneClass,
      )}
    >
      {config.icon === 'up' ? (
        <TrendingUp className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
      ) : config.icon === 'down' ? (
        <TrendingDown className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
      ) : (
        <Minus className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
      )}
      <span>{config.label}</span>
    </span>
  );
}

const OSCILLATOR_ZONE_CONFIG: Record<OscillatorZone, { label: string; toneClass: string }> = {
  SOBREVENDIDO: {
    label: 'Sobrevendido',
    toneClass: 'border-down/40 bg-surface text-down-text',
  },
  NEUTRO: {
    label: 'Neutro',
    toneClass: 'border-line-strong bg-surface text-muted',
  },
  SOBRECOMPRADO: {
    label: 'Sobrecomprado',
    toneClass: 'border-up/40 bg-action-tint text-up',
  },
};

/**
 * Pure string comparison of RSI value against exact boundaries 30.0000 and 70.0000
 * when zone is omitted by upstream payload.
 */
function inferRsiZoneFromExactDecimal(value: NullableDecimalString | undefined): OscillatorZone | null {
  if (!value) {
    return null;
  }
  const match = /^([+-])?(\d+)(?:\.(\d+))?$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const negative = match[1] === '-';
  if (negative) {
    return 'SOBREVENDIDO';
  }
  const intPart = Number.parseInt(match[2], 10);
  const fracPart = match[3] ?? '';
  const hasNonZeroFrac = /[1-9]/.test(fracPart);
  if (intPart < 30) {
    return 'SOBREVENDIDO';
  }
  if (intPart > 70 || (intPart === 70 && hasNonZeroFrac)) {
    return 'SOBRECOMPRADO';
  }
  return 'NEUTRO';
}

export function RsiValueBadge({
  value,
  zone,
}: {
  value: NullableDecimalString | undefined;
  zone?: OscillatorZone | null;
}) {
  if (!value) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const resolvedZone = zone ?? inferRsiZoneFromExactDecimal(value) ?? 'NEUTRO';
  const config = OSCILLATOR_ZONE_CONFIG[resolvedZone];

  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
        config.toneClass,
      )}
      title={`Zona: ${config.label}`}
    >
      <span className="tabular-nums-mono">{formatExactDecimal(value, { scale: 2 })}</span>
      <span className="text-[13px] opacity-90">{config.label}</span>
    </span>
  );
}

export function OscillatorStatusBadge({ zone }: { zone: OscillatorZone | null | undefined }) {
  if (!zone) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const config = OSCILLATOR_ZONE_CONFIG[zone];
  return (
    <span
      className={cn(
        'inline-flex items-center rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
        config.toneClass,
      )}
    >
      {config.label}
    </span>
  );
}

export function SupertrendCell({
  direction,
  flipPrice,
  currency,
  decimalPlaces,
}: {
  direction: SupertrendDirection | null | undefined;
  flipPrice: NullableDecimalString | undefined;
  currency: CurrencyCode;
  decimalPlaces: number;
}) {
  if (!direction && !flipPrice) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const isUp = direction === 'ALTA';
  return (
    <div className="flex flex-col items-end gap-0.5">
      {direction ? (
        <span
          className={cn(
            'inline-flex items-center gap-1 rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
            isUp
              ? 'border-up/40 bg-action-tint text-up'
              : 'border-down/40 bg-surface text-down-text',
          )}
        >
          {isUp ? (
            <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
          ) : (
            <ArrowDownRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
          )}
          <span>{isUp ? 'Alta' : 'Baixa'}</span>
        </span>
      ) : null}
      <span className="tabular-nums-mono text-[13px] text-muted">
        {formatExactCurrency(flipPrice, currency, { scale: decimalPlaces })}
      </span>
    </div>
  );
}

export function SignedDirectionBadge({
  direction,
}: {
  direction: SignedDirection | null | undefined;
}) {
  if (!direction) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const isPos = direction === 'POSITIVO';
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
        isPos
          ? 'border-up/40 bg-action-tint text-up'
          : 'border-down/40 bg-surface text-down-text',
      )}
    >
      {isPos ? (
        <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
      ) : (
        <ArrowDownRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
      )}
      <span>{isPos ? 'Positivo' : 'Negativo'}</span>
    </span>
  );
}

export function RelativePositionBadge({
  position,
}: {
  position: RelativePosition | null | undefined;
}) {
  if (!position) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const isAbove = position === 'ACIMA';
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium leading-tight',
        isAbove
          ? 'border-up/35 bg-action-tint text-up'
          : 'border-down/35 bg-surface text-down-text',
      )}
    >
      {isAbove ? (
        <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
      ) : (
        <ArrowDownRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
      )}
      <span>{isAbove ? 'Acima' : 'Abaixo'}</span>
    </span>
  );
}

export function SignedPercentValue({
  value,
  scale = 2,
}: {
  value: NullableDecimalString | undefined;
  scale?: number;
}) {
  if (!value) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const direction = getDecimalDirection(value);
  const formatted = formatExactPercent(value, { scale, showPlusSign: true });

  return (
    <span
      className={cn(
        'tabular-nums-mono inline-flex items-center justify-end gap-1 text-[14px] font-medium',
        direction === 'up' && 'text-up',
        direction === 'down' && 'text-down-text',
        direction === 'flat' && 'text-muted',
      )}
    >
      {direction === 'up' ? (
        <ArrowUpRight className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
      ) : direction === 'down' ? (
        <ArrowDownRight className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
      ) : null}
      <span>{formatted}</span>
    </span>
  );
}

export function AttentionRatioBadge({
  ratio,
  triggered,
}: {
  ratio: NullableDecimalString | undefined;
  triggered?: boolean;
}) {
  if (!ratio) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }
  const formatted = `${formatExactDecimal(ratio, { scale: 2 })}x`;
  if (triggered) {
    return (
      <span className="tabular-nums-mono inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-warn/45 bg-elevated px-2 py-0.5 text-[13px] font-semibold text-warn">
        <AlertTriangle className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
        <span>{formatted}</span>
      </span>
    );
  }
  return <span className="tabular-nums-mono text-[14px] text-muted">{formatted}</span>;
}

export function PivotLevelCopyCell({
  label,
  value,
  currency,
  decimalPlaces,
  tone = 'neutral',
}: {
  label: string;
  value: NullableDecimalString | undefined;
  currency: CurrencyCode;
  decimalPlaces: number;
  tone?: 'support' | 'resistance' | 'neutral';
}) {
  const [copied, setCopied] = useState(false);
  const timerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
      }
    };
  }, []);

  if (!value) {
    return <span className="tabular-nums-mono text-[13px] text-muted">—</span>;
  }

  const formatted = formatExactCurrency(value, currency, { scale: decimalPlaces });

  async function handleCopy(event: React.MouseEvent<HTMLButtonElement>) {
    event.stopPropagation();
    try {
      if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
        await navigator.clipboard.writeText(value as DecimalString);
      }
      setCopied(true);
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
      }
      timerRef.current = window.setTimeout(() => setCopied(false), 1600);
    } catch {
      // Ignore clipboard permission failure gracefully.
    }
  }

  return (
    <div className="inline-flex items-center justify-end gap-1.5">
      <span
        className={cn(
          'tabular-nums-mono text-[13px] font-medium',
          tone === 'support' && 'text-up',
          tone === 'resistance' && 'text-down-text',
          tone === 'neutral' && 'text-ink',
        )}
      >
        {formatted}
      </span>
      <button
        type="button"
        onClick={(e) => {
          void handleCopy(e);
        }}
        aria-label={`Copiar ${label} (${formatted})`}
        title={`Copiar ${label}`}
        className="inline-flex h-7 w-7 items-center justify-center rounded-[var(--radius-control)] border border-transparent text-muted transition-colors hover:border-line-strong hover:bg-surface hover:text-ink"
      >
        {copied ? (
          <Check className="h-3.5 w-3.5 text-up" strokeWidth={1.5} aria-hidden="true" />
        ) : (
          <Copy className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
        )}
      </button>
    </div>
  );
}
