import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react';
import type { CurrencyCode, DecimalString } from '@/shared/api/types';
import CountUp from '@/shared/components/reactbits/CountUp';
import { cn } from '@/shared/utils/cn';
import {
  PRIVACY_MASK,
  formatExactCurrency,
  formatExactDecimal,
  formatExactPercent,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';

export interface KpiStatItem {
  id: string;
  label: string;
  value: DecimalString;
  valueKind?: 'currency' | 'percent' | 'decimal' | 'raw';
  currency?: CurrencyCode;
  deltaPct?: DecimalString | null;
  helperText?: string;
  animateOnMount?: boolean;
  mountTargetNumber?: number;
}

export interface KpiStatRowProps {
  items: KpiStatItem[];
  loading?: boolean;
  privacyMode?: boolean;
  className?: string;
}

export function KpiStatRow({
  items,
  loading = false,
  privacyMode = false,
  className,
}: KpiStatRowProps) {
  const skeletonCount = Math.max(items.length, 4);

  return (
    <section
      aria-label="Indicadores principais"
      className={cn(
        'panel-surface overflow-hidden',
        className,
      )}
    >
      <div
        className={cn(
          'grid divide-y divide-line sm:grid-cols-2 sm:divide-y-0 sm:divide-x lg:grid-cols-4',
          loading && 't-skel',
        )}
      >
        {loading
          ? Array.from({ length: skeletonCount }).map((_, idx) => (
              <div
                key={`kpi-skeleton-${idx}`}
                className="t-skel-skeleton flex h-[108px] flex-col justify-between p-5"
                aria-busy="true"
              >
                <div className="h-4 w-28 rounded-[var(--radius-control)] bg-elevated" />
                <div className="h-7 w-36 rounded-[var(--radius-control)] bg-elevated" />
                <div className="h-4 w-20 rounded-[var(--radius-control)] bg-elevated" />
              </div>
            ))
          : items.map((item) => {
              const direction = getDecimalDirection(item.deltaPct);
              const formattedValue = formatStatValue(item, privacyMode);
              const useCountUp =
                !privacyMode &&
                item.animateOnMount &&
                typeof item.mountTargetNumber === 'number' &&
                Number.isFinite(item.mountTargetNumber);

              return (
                <div
                  key={item.id}
                  className="t-skel-content flex min-h-[108px] flex-col justify-between gap-2 p-5"
                >
                  <span className="text-[13px] font-medium text-muted">{item.label}</span>

                  <div className="tabular-nums-mono min-w-[120px] text-right text-[24px] font-semibold tracking-[-0.02em] text-ink">
                    {useCountUp ? (
                      <CountUp
                        from={0}
                        to={item.mountTargetNumber as number}
                        duration={0.9}
                        separator="."
                        className="tabular-nums-mono"
                      />
                    ) : (
                      formattedValue
                    )}
                  </div>

                  <div className="flex items-center justify-end gap-1.5 text-[13px]">
                    {item.deltaPct !== undefined && item.deltaPct !== null ? (
                      <span
                        className={cn(
                          'tabular-nums-mono inline-flex items-center gap-1 font-medium',
                          direction === 'up' && 'text-up',
                          direction === 'down' && 'text-down-text',
                          direction === 'flat' && 'text-muted',
                        )}
                      >
                        {direction === 'up' ? (
                          <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        ) : direction === 'down' ? (
                          <ArrowDownRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        ) : (
                          <Minus className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        )}
                        <span>{formatExactPercent(item.deltaPct, { privacyMode })}</span>
                      </span>
                    ) : item.helperText ? (
                      <span className="text-muted">{item.helperText}</span>
                    ) : (
                      <span className="text-muted">&nbsp;</span>
                    )}
                  </div>
                </div>
              );
            })}
      </div>
    </section>
  );
}

function formatStatValue(item: KpiStatItem, privacyMode: boolean): string {
  if (privacyMode) {
    return PRIVACY_MASK;
  }
  switch (item.valueKind) {
    case 'currency':
      return formatExactCurrency(item.value, item.currency ?? 'USD');
    case 'percent':
      return formatExactPercent(item.value);
    case 'raw':
      return item.value;
    case 'decimal':
    default:
      return formatExactDecimal(item.value);
  }
}
