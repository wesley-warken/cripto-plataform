import { AlertTriangle } from 'lucide-react';
import { cn } from '@/shared/utils/cn';

export interface PartialScaleNoticeProps {
  notice?: string | null;
  className?: string;
}

const DEFAULT_PARTIAL_SCALE_NOTICE =
  'A escala numérica de preços não está visível ou foi cortada nesta captura. A leitura abaixo descreve apenas tendência e estruturas gráficas observáveis, sem níveis numéricos exatos de suporte e resistência.';

export function PartialScaleNotice({ notice, className }: PartialScaleNoticeProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      className={cn(
        'flex items-start gap-3 rounded-[var(--radius-panel)] border border-warn/40 bg-surface px-4 py-3 text-[14px] text-ink',
        className,
      )}
    >
      <AlertTriangle
        className="mt-0.5 h-4 w-4 shrink-0 text-warn"
        strokeWidth={1.5}
        aria-hidden="true"
      />
      <div className="space-y-1">
        <p className="m-0 font-semibold text-ink">Leitura parcial — escala de preços ausente</p>
        <p className="m-0 text-[13px] leading-relaxed text-muted">
          {notice && notice.trim().length > 0 ? notice : DEFAULT_PARTIAL_SCALE_NOTICE}
        </p>
      </div>
    </div>
  );
}
