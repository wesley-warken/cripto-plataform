import type { DataFreshnessStatus } from '@/shared/api/types';
import StatusMark from '@/shared/components/reactbits/StatusMark';
import { cn } from '@/shared/utils/cn';
import { formatTimestampBrt } from '@/shared/utils/decimalFormat';

export interface StaleDataBadgeProps {
  status: DataFreshnessStatus;
  asOf?: string | null;
  timezone?: string;
  stale?: boolean;
  className?: string;
}

export function StaleDataBadge({
  status,
  asOf,
  timezone = 'America/Sao_Paulo',
  stale,
  className,
}: StaleDataBadgeProps) {
  const effectiveStatus: DataFreshnessStatus = stale ? 'STALE' : status;
  const formatted = formatTimestampBrt(asOf, timezone);

  let markStatus: 'done' | 'pending' | 'failed' = 'done';
  let toneClass = 'border-up/35 text-up';
  let label = `Atualizado · ${formatted.display}`;

  if (effectiveStatus === 'STALE' || effectiveStatus === 'PARTIAL') {
    markStatus = 'pending';
    toneClass = 'border-warn/40 text-warn';
    label = `Em cache · ${formatted.display}`;
  } else if (effectiveStatus === 'UNAVAILABLE') {
    markStatus = 'failed';
    toneClass = 'border-down/40 text-down-text';
    label = `Indisponível · ${formatted.display}`;
  }

  return (
    <span
      title={formatted.isoUtc ? `UTC: ${formatted.isoUtc}` : undefined}
      className={cn(
        'inline-flex items-center gap-2 rounded-[var(--radius-pill)] border bg-surface px-2.5 py-1 font-mono text-[13px] font-medium leading-none',
        toneClass,
        className,
      )}
    >
      <StatusMark
        status={markStatus}
        size={14}
        strokeWidth={2}
        color="currentColor"
        doneColor="var(--sem-up)"
        errorColor="var(--sem-down)"
      />
      <span>{label}</span>
    </span>
  );
}
