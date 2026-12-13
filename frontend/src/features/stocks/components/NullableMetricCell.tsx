import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react';
import type { DecimalString } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';
import {
  formatExactCurrency,
  formatExactDecimal,
  formatExactPercent,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import { formatCompactUsd } from './stocksFormatters';

export type MetricFormatKind = 'usd' | 'compactUsd' | 'percent' | 'percentUnsigned' | 'decimal' | 'days';

export interface NullableMetricCellProps {
  value: DecimalString | number | null | undefined;
  kind?: MetricFormatKind;
  emptyTooltip?: string;
  emptyLabel?: string;
  colorBySign?: boolean;
  showDirectionIcon?: boolean;
  className?: string;
}

export function NullableMetricCell({
  value,
  kind = 'decimal',
  emptyTooltip = 'Dado não aplicável ou aguardando divulgação.',
  emptyLabel = '—',
  colorBySign = false,
  showDirectionIcon = false,
  className,
}: NullableMetricCellProps) {
  const isMissing =
    value === null ||
    value === undefined ||
    (typeof value === 'string' && value.trim() === '');

  if (isMissing) {
    return (
      <span
        className={cn('tabular-nums-mono text-muted', className)}
        title={emptyTooltip}
        aria-label={emptyTooltip}
      >
        {emptyLabel}
      </span>
    );
  }

  if (kind === 'days') {
    const daysNum = typeof value === 'number' ? value : Number.parseInt(value, 10);
    return (
      <span className={cn('tabular-nums-mono text-ink', className)}>
        {daysNum === 0 ? 'Hoje' : `${daysNum}d`}
      </span>
    );
  }

  const decimalStr = String(value);
  const direction = getDecimalDirection(decimalStr);

  let formatted: string;
  switch (kind) {
    case 'usd':
      formatted = formatExactCurrency(decimalStr, 'USD');
      break;
    case 'compactUsd':
      formatted = formatCompactUsd(decimalStr);
      break;
    case 'percent':
      formatted = formatExactPercent(decimalStr, { showPlusSign: true });
      break;
    case 'percentUnsigned':
      formatted = formatExactPercent(decimalStr, { showPlusSign: false });
      break;
    case 'decimal':
    default:
      formatted = formatExactDecimal(decimalStr, { scale: 2, locale: 'pt-BR' });
      break;
  }

  const toneClass = colorBySign
    ? direction === 'up'
      ? 'text-up'
      : direction === 'down'
        ? 'text-down-text'
        : 'text-muted'
    : 'text-ink';

  return (
    <span className={cn('tabular-nums-mono inline-flex items-center justify-end gap-1', toneClass, className)}>
      {showDirectionIcon ? (
        direction === 'up' ? (
          <ArrowUpRight className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
        ) : direction === 'down' ? (
          <ArrowDownRight className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
        ) : (
          <Minus className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
        )
      ) : null}
      <span>{formatted}</span>
    </span>
  );
}
