import StatusMark from '@/shared/components/reactbits/StatusMark';
import { cn } from '@/shared/utils/cn';

export type MarketSessionKind =
  | 'CRYPTO_24_7'
  | 'NYSE_OPEN'
  | 'NYSE_CLOSED'
  | 'NYSE_HOLIDAY'
  | 'B3_OPEN'
  | 'B3_CLOSED';

const SESSION_META: Record<
  MarketSessionKind,
  { label: string; markStatus: 'done' | 'pending'; toneClass: string }
> = {
  CRYPTO_24_7: {
    label: 'Cripto 24/7 UTC',
    markStatus: 'done',
    toneClass: 'border-up/35 text-up',
  },
  NYSE_OPEN: {
    label: 'NYSE aberta · ET',
    markStatus: 'done',
    toneClass: 'border-up/35 text-up',
  },
  NYSE_CLOSED: {
    label: 'NYSE fechada · ET',
    markStatus: 'pending',
    toneClass: 'border-line-strong text-muted',
  },
  NYSE_HOLIDAY: {
    label: 'NYSE fechada · Feriado',
    markStatus: 'pending',
    toneClass: 'border-warn/40 text-warn',
  },
  B3_OPEN: {
    label: 'B3 aberta · BRT',
    markStatus: 'done',
    toneClass: 'border-up/35 text-up',
  },
  B3_CLOSED: {
    label: 'B3 fechada · BRT',
    markStatus: 'pending',
    toneClass: 'border-line-strong text-muted',
  },
};

export interface MarketSessionBadgeProps {
  session: MarketSessionKind;
  className?: string;
}

export function MarketSessionBadge({ session, className }: MarketSessionBadgeProps) {
  const meta = SESSION_META[session];

  return (
    <span
      className={cn(
        'inline-flex items-center gap-2 rounded-[var(--radius-pill)] border bg-surface px-2.5 py-1 text-[13px] font-medium leading-none',
        meta.toneClass,
        className,
      )}
    >
      <StatusMark
        status={meta.markStatus}
        size={14}
        strokeWidth={2}
        color="currentColor"
        doneColor="var(--sem-up)"
        errorColor="var(--sem-down)"
      />
      <span>{meta.label}</span>
    </span>
  );
}
