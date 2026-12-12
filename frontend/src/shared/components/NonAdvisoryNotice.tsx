import { Info } from 'lucide-react';
import { cn } from '@/shared/utils/cn';

export const DEFAULT_NON_ADVISORY_NOTICE =
  'Conteúdo estritamente informativo e de apoio à decisão autônoma. Não constitui recomendação de compra, venda ou alocação financeira.';

export type NonAdvisoryNoticeVariant = 'footer' | 'banner' | 'inline';

export interface NonAdvisoryNoticeProps {
  message?: string;
  variant?: NonAdvisoryNoticeVariant;
  className?: string;
}

export function NonAdvisoryNotice({
  message = DEFAULT_NON_ADVISORY_NOTICE,
  variant = 'banner',
  className,
}: NonAdvisoryNoticeProps) {
  if (variant === 'inline') {
    return (
      <p
        role="note"
        className={cn(
          'inline-flex items-start gap-2 rounded-[var(--radius-control)] border border-line bg-surface px-3 py-2 text-[13px] leading-relaxed text-muted',
          className,
        )}
      >
        <Info
          className="mt-0.5 h-4 w-4 shrink-0 text-info"
          strokeWidth={1.5}
          aria-hidden="true"
        />
        <span>{message}</span>
      </p>
    );
  }

  if (variant === 'footer') {
    return (
      <div
        role="note"
        className={cn(
          'flex items-start gap-2.5 text-[13px] leading-relaxed text-muted',
          className,
        )}
      >
        <Info
          className="mt-0.5 h-4 w-4 shrink-0 text-info"
          strokeWidth={1.5}
          aria-hidden="true"
        />
        <span>{message}</span>
      </div>
    );
  }

  return (
    <aside
      role="note"
      aria-label="Aviso de caráter informativo"
      className={cn(
        'flex items-start gap-3 rounded-[var(--radius-panel)] border border-line bg-surface px-4 py-3 text-[14px] leading-relaxed text-muted',
        className,
      )}
    >
      <Info
        className="mt-0.5 h-4 w-4 shrink-0 text-info"
        strokeWidth={1.5}
        aria-hidden="true"
      />
      <p className="m-0">{message}</p>
    </aside>
  );
}
